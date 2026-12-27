// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media
//
// AdaptKey's own thin llama.cpp JNI layer (the qwen3-model-transfer plan, M1).
//
// Loads a model and compares existing word forms with it (D-694, LLM Integration) -
// declared as natives on de.froehlichmedia.adaptkey.prediction.llama.LlamaJni. The
// scoring itself lives in form-scorer.cpp.
//
// Threading: every call is serialized by the Kotlin wrapper's single-thread
// executor, so this file needs no locking of its own. The one exception is
// cancelScoring, which comes from another thread and only writes an atomic.
//
// Encoding note: JNI strings cross as modified UTF-8 (GetStringUTFChars). That is
// byte-identical to standard UTF-8 for everything BMP (all the languages AdaptKey
// serves); only supplementary characters (emoji) arrive as surrogate pairs. The
// tokenizer treats those as ordinary unknown text - they are word boundaries
// either way, never casus anchors, so the prediction quality is unaffected.

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <functional>
#include <string>
#include <vector>

#include "form-scorer.h"
#include "ggml-backend.h"
#include "llama.h"

#define LOG_TAG "AdaptKeyLlm"
#define ALOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define ALOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

// The one engine per process. The Kotlin wrapper (LlamaNwpEngine) serializes every
// call onto its own single-thread executor, so no locking is needed here.
struct Engine {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;

    // Sequence 0's resident tokens: the synced context. The LCP comparison reads
    // this against the freshly tokenized request; only the differing tail is
    // removed (llama_memory_seq_rm) and decoded (the persistent-cache lever).
    std::vector<llama_token> cached;

    // D-694: the fixed worker threads. Without them llama.cpp starts new threads for every
    // single computation, which costs a third of the time of a word end.
    ggml_threadpool_t threads = nullptr;
};
Engine g_engine;
FormScorer g_scorer;
bool g_backend_init = false;
// D-694: the ARM level of the loaded CPU library, for the diagnostic log.
std::string g_cpu = "built-in";

// D-694: the running form comparison. The number orders the requests, so that a cancellation
// that arrives late can never hit a newer one.
std::atomic<int> g_cancelled_up_to{0};
int g_request = 0;
bool g_scoring = false;
std::chrono::steady_clock::time_point g_deadline;

bool shouldAbort() {
    return g_scoring && (g_cancelled_up_to.load(std::memory_order_relaxed) >= g_request ||
        std::chrono::steady_clock::now() >= g_deadline);
}

// Plan M1 context parameters (§5): n_ctx=512 comes in from Kotlin, the rest are
// fixed here - n_batch=128, flash_attn on, embeddings off. D-694: every form that is
// compared needs a sequence of its own.
constexpr uint32_t N_BATCH = 128;
constexpr uint32_t N_SEQ_MAX = FormScorer::MAX_SEQUENCES;

std::string jstringToStd(JNIEnv * env, jstring value) {
    if (value == nullptr) {
        return std::string();
    }
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) {
        return std::string();
    }
    std::string out(chars);
    env->ReleaseStringUTFChars(value, chars);
    return out;
}

// Starts the clock of one question and runs it. The answer is the ScoreStatus, followed by the scores if it is OK.
jfloatArray answer(JNIEnv * env, jint budgetMs, jint request, const std::function<ScoreStatus(std::vector<float> &)> & question) {
    g_request = (int) request;
    g_deadline = std::chrono::steady_clock::now() + std::chrono::milliseconds((int) budgetMs);
    std::vector<float> scores;
    g_scoring = true;
    const ScoreStatus status = question(scores);
    g_scoring = false;
    scores.insert(scores.begin(), (float) (int) status);
    jfloatArray result = env->NewFloatArray((jsize) scores.size());
    if (result != nullptr) {
        env->SetFloatArrayRegion(result, 0, (jsize) scores.size(), scores.data());
    }
    return result;
}

std::vector<std::string> toStrings(JNIEnv * env, jobjectArray values) {
    std::vector<std::string> out;
    const jsize count = values != nullptr ? env->GetArrayLength(values) : 0;
    for (jsize i = 0; i < count; i++) {
        auto value = (jstring) env->GetObjectArrayElement(values, i);
        out.push_back(jstringToStd(env, value));
        env->DeleteLocalRef(value);
    }
    return out;
}

// The CPU code may live in a library of its own (see CMakeLists.txt), so its functions are looked up by name.
void * cpuFunction(const char * name) {
    ggml_backend_dev_t device = ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU);
    ggml_backend_reg_t registry = device != nullptr ? ggml_backend_dev_backend_reg(device) : nullptr;
    return registry != nullptr ? ggml_backend_reg_get_proc_address(registry, name) : nullptr;
}

// Loads the fastest CPU library this phone can run. ggml_backend_load refuses one whose instructions the CPU lacks, so
// the first success, from fast to slow, is the best one. The bare name is enough: the linker finds it inside the APK.
bool initBackend() {
#ifdef GGML_BACKEND_DL
    g_cpu = "none";
    for (const char * variant : {"armv8.6_1", "armv8.2_1", "armv8.0_1"}) {
        const std::string name = std::string("libggml-cpu-android_") + variant + ".so";
        if (ggml_backend_load(name.c_str()) != nullptr) {
            g_cpu = variant;
            break;
        }
    }
#endif
    ALOGI("initBackend: cpu=%s", g_cpu.c_str());
    llama_backend_init();
    return ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU) != nullptr;
}

// Attaches one set of threads for all computations. On failure llama.cpp works as before, only slower.
void attachThreads(int count) {
    const auto create = (ggml_threadpool_t (*)(ggml_threadpool_params *)) cpuFunction("ggml_threadpool_new");
    if (create == nullptr) {
        ALOGE("attachThreads: ggml_threadpool_new missing");
        return;
    }
    ggml_threadpool_params params = ggml_threadpool_params_default(count);
    // Waiting threads sleep between two words instead of burning battery.
    params.poll = 0;
    g_engine.threads = create(&params);
    if (g_engine.threads == nullptr) {
        ALOGE("attachThreads: no thread pool");
        return;
    }
    llama_attach_threadpool(g_engine.ctx, g_engine.threads, g_engine.threads);
}

void closeEngine() {
    g_scorer.detach();
    if (g_engine.ctx != nullptr) {
        llama_free(g_engine.ctx);
        g_engine.ctx = nullptr;
    }
    if (g_engine.threads != nullptr) {
        const auto release = (void (*)(ggml_threadpool_t)) cpuFunction("ggml_threadpool_free");
        if (release != nullptr) {
            release(g_engine.threads);
        }
        g_engine.threads = nullptr;
    }
    if (g_engine.model != nullptr) {
        llama_model_free(g_engine.model);
        g_engine.model = nullptr;
    }
    g_engine.vocab = nullptr;
    g_engine.cached.clear();
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_loadModel(
    JNIEnv * env, jobject, jstring pathJ, jint nCtx, jint nThreads, jboolean weightCopy) {
    const std::string path = jstringToStd(env, pathJ);
    if (path.empty() || nCtx <= 0 || nThreads <= 0) {
        ALOGE("loadModel: bad args path-empty=%d nCtx=%d nThreads=%d",
            (int) path.empty(), (int) nCtx, (int) nThreads);
        return JNI_FALSE;
    }
    if (!g_backend_init) {
        g_backend_init = initBackend();
        if (!g_backend_init) {
            ALOGE("loadModel: no CPU backend");
            return JNI_FALSE;
        }
    }
    closeEngine();
    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;  // CPU-only: the phones have no offload path compiled in
    // D-694: a second, rearranged copy of the weights makes reading faster but costs 370 MB of RAM. It saves only 40 ms per word.
    mparams.use_extra_bufts = weightCopy == JNI_TRUE;
    mparams.load_mode = LLAMA_LOAD_MODE_MMAP;
    llama_model * model = llama_model_load_from_file(path.c_str(), mparams);
    if (model == nullptr) {
        ALOGE("loadModel: load failed: %s", path.c_str());
        return JNI_FALSE;
    }
    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = (uint32_t) nCtx;
    cparams.n_batch = N_BATCH;
    cparams.n_ubatch = N_BATCH;
    cparams.n_seq_max = N_SEQ_MAX;
    cparams.n_outputs_max = FormScorer::MAX_OUTPUTS;
    cparams.kv_unified = true;  // the sequences share the context instead of splitting it
    cparams.n_threads = (int32_t) nThreads;
    cparams.n_threads_batch = (int32_t) nThreads;
    // The plan pinned flash attention ON; the Qwen3 device round 1 measured seconds-long
    // rollouts, and the CPU backend is exactly the case where a forced FA path can be the
    // slower one - AUTO keeps the intent (FA wherever the backend serves it well) and lets
    // llama.cpp decide per backend instead of pinning the CPU onto a possibly slower path.
    cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_AUTO;
    cparams.embeddings = false;
    llama_context * ctx = llama_init_from_model(model, cparams);
    if (ctx == nullptr) {
        ALOGE("loadModel: context init failed: %s", path.c_str());
        llama_model_free(model);
        return JNI_FALSE;
    }
    g_engine.model = model;
    g_engine.ctx = ctx;
    g_engine.vocab = llama_model_get_vocab(model);
    g_engine.cached.clear();
    attachThreads((int) nThreads);
    g_scorer.attach(ctx, g_engine.vocab, &g_engine.cached);
    llama_set_abort_callback(ctx, [](void *) { return shouldAbort(); }, nullptr);
    ALOGI("loadModel: ok ctx=%u batch=%u seq_max=%u vocab=%d threads=%d",
        llama_n_ctx(ctx), llama_n_batch(ctx), llama_n_seq_max(ctx),
        (int) llama_vocab_n_tokens(g_engine.vocab), (int) nThreads);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_close(
    JNIEnv *, jobject) {
    closeEngine();
}

// D-694: scores [formsJ] as the next word after [textJ]. The first element of the answer is the ScoreStatus; only with OK
// one score per form follows. The call gives up after [budgetMs] or once its request number is cancelled.
JNIEXPORT jfloatArray JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_scoreForms(
    JNIEnv * env, jobject, jstring textJ, jobjectArray formsJ, jint budgetMs, jint request) {
    const std::string text = jstringToStd(env, textJ);
    const std::vector<std::string> forms = toStrings(env, formsJ);
    return answer(env, budgetMs, request, [&](std::vector<float> & scores) {
        return g_scorer.score(text, forms, shouldAbort, scores);
    });
}

// D-673: compares the sentence [sentenceJ] after [beforeJ] with variants of itself. [placesJ] holds the start and the length in
// bytes of the word that each of [wordsJ] replaces. The answer has the form of scoreForms, with one lead per variant.
JNIEXPORT jfloatArray JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_scoreSentence(
    JNIEnv * env, jobject, jstring beforeJ, jstring sentenceJ, jintArray placesJ, jobjectArray wordsJ, jfloat hopeless, jint best,
    jint budgetMs, jint request) {
    const std::string before = jstringToStd(env, beforeJ);
    const std::string sentence = jstringToStd(env, sentenceJ);
    const std::vector<std::string> words = toStrings(env, wordsJ);
    std::vector<jint> places(words.size() * 2);
    env->GetIntArrayRegion(placesJ, 0, (jsize) places.size(), places.data());
    std::vector<SentenceVariant> variants;
    for (size_t i = 0; i < words.size(); i++) {
        variants.push_back({(size_t) places[2 * i], (size_t) places[2 * i + 1], words[i]});
    }
    return answer(env, budgetMs, request, [&](std::vector<float> & leads) {
        return g_scorer.scoreSentence(before, sentence, variants, hopeless, best, shouldAbort, leads);
    });
}

// D-694: stops the running form comparison if its request number is at most [request]. May be called from any thread.
JNIEXPORT void JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_cancelScoring(
    JNIEnv *, jobject, jint request) {
    g_cancelled_up_to.store((int) request, std::memory_order_relaxed);
}

// D-694: the ARM level of the loaded CPU library ("armv8.6_1"), "built-in" on 32-bit ARM or before the first load, "none" if
// no library fits this phone.
JNIEXPORT jstring JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_getCpuVariant(
    JNIEnv * env, jobject) {
    return env->NewStringUTF(g_cpu.c_str());
}

}  // extern "C"
