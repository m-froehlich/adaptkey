// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media
//
// AdaptKey's own thin llama.cpp JNI layer (the qwen3-model-transfer plan, M1).
//
// Exactly the five plan primitives plus the form comparison of D-694 (scoreForms,
// cancelScoring), no generic Llama API: loadModel, close,
// syncContext, predictNextWords, getVocabDebug - declared as natives on
// de.froehlichmedia.adaptkey.prediction.llama.LlamaJni. The heavy llama.cpp
// machinery stays out of Kotlin entirely; the Kotlin side (LlamaNwpEngine) sees
// only plain values and the raw continuation string, which feeds the existing,
// model-agnostic parsers unchanged (Befund-11-Grundsatz).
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
#include <cstring>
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

    // The word-extension index (the alternatives rollout's zero-decode completion
    // check): every vocab piece's BODY (the piece without its leading space) that
    // can be extended by a LONGER body, i.e. the token's word may continue mid-word.
    // A body with no extension is always a complete word - no vocab piece can follow
    // it without starting a new word - so its alternative chips with zero further
    // decodes. Built once at load (sorted bodies + adjacency), read-only afterwards.
    std::vector<std::string> bodies;

    int n_ctx = 0;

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
// compared needs a sequence of its own, the rollout keeps using sequence 1.
constexpr uint32_t N_BATCH = 128;
constexpr uint32_t N_SEQ_MAX = FormScorer::MAX_SEQUENCES;

// Plan §3.1: the concept's 32-48-token cap moves into the JNI layer, applied AFTER
// tokenizing: never more than 48 tokens, and when the window would start mid-
// sentence while a whole sentence fits, the window starts after the last sentence-
// boundary token instead. Conservative like the Kotlin character window: only
// unambiguous sentence enders cut (a comma never does, D-651's mechanics).
constexpr int TOKEN_CAP_MAX = 48;
constexpr int TOKEN_CAP_MIN = 32;

// The alternatives rollout's decode budget (the total across the seed decode, the
// alternative start decodes and their completions - the same number the single-
// continuation rollout carried; the alternatives spend it on INDEPENDENT words
// instead of one sentence's sequential tail, which is why the typical answer now
// needs 1-3 decodes instead of 7-12).
constexpr int ROLLOUT_TOKEN_BUDGET = 12;

// A word completion may spend at most this many continuation decodes; a start
// token whose word does not END within it is DISCARDED as an alternative - an
// unfinished word is never a chip (the "Ges" fragment class of the device rounds).
constexpr int WORD_COMPLETION_TOKEN_CAP = 4;

// The last rollout's seed word-choice confidence (the top-1 softmax probability of the FIRST
// word-start decision), or -1.0 when that rollout produced no reading (reset at every call's
// entry, set at its first word-start check). DIAGNOSTIC-ONLY since device round 5: the gate
// is gone (probability has no separative power between good-flat and garbage-flat heads - the
// measured record lives in History §670-§672), but the reading feeds the conf= diagnostic
// field and the model-decision comparison (Qwen3 vs EuroLLM). Read from Kotlin through
// getLastTop1Probability; the wrapper's single-thread executor discipline makes it race-free.
float g_last_top1 = -1.0f;

// Top-1 softmax probability of a logits row: exp(max) / sum(exp(l_i)), computed stably as
// 1 / sum(exp(l_i - max)) - one pass for the max, one for the sum, trivial next to a decode.
float top1SoftmaxProb(const float * logits, int32_t n_vocab) {
    if (logits == nullptr || n_vocab <= 0) {
        return 0.0f;
    }
    float max = logits[0];
    for (int32_t i = 1; i < n_vocab; i++) {
        if (logits[i] > max) {
            max = logits[i];
        }
    }
    double sum = 0.0;
    for (int32_t i = 0; i < n_vocab; i++) {
        sum += (double) expf(logits[i] - max);
    }
    return sum > 0.0 ? (float) (1.0 / sum) : 0.0f;
}

// Debug vocab sample size for getVocabDebug().
constexpr int VOCAB_DEBUG_COUNT = 64;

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

// True when the token's piece is an unambiguous sentence boundary: a lone sentence
// ender (".", "!", "?", "…"), or anything carrying a line break. Word pieces that
// merely END with a period (a tokenized "Tors.") are deliberately not boundaries -
// keeping their context never harms the casus anchors, cutting after a lone "."
// matches the Kotlin character window's own conservative cut.
bool isSentenceBoundaryPiece(const std::string & piece) {
    if (piece.find('\n') != std::string::npos) {
        return true;
    }
    size_t start = 0;
    while (start < piece.size() && (piece[start] == ' ' || piece[start] == '\t')) {
        start++;
    }
    std::string trimmed = piece.substr(start);
    return trimmed == "." || trimmed == "!" || trimmed == "?" ||
        trimmed == "\xE2\x80\xA6";  // the ellipsis character
}

// Tokenizes text into out (two-pass: the first call sizes the buffer). Never
// throws; on any failure out is left empty.
void tokenizeInto(const std::string & text, std::vector<llama_token> & out) {
    out.clear();
    const llama_vocab * vocab = g_engine.vocab;
    if (vocab == nullptr || text.empty()) {
        return;
    }
    std::vector<llama_token> buffer(g_engine.n_ctx > 0 ? g_engine.n_ctx : 512);
    int32_t n = llama_tokenize(vocab, text.data(), (int32_t) text.size(),
        buffer.data(), (int32_t) buffer.size(), false, false);
    if (n < 0) {
        // Negative: the number of tokens that WOULD have been returned.
        buffer.resize((size_t) (-n));
        n = llama_tokenize(vocab, text.data(), (int32_t) text.size(),
            buffer.data(), (int32_t) buffer.size(), false, false);
    }
    if (n > 0) {
        out.assign(buffer.begin(), buffer.begin() + n);
    }
}

// Plan §3.1: never more than TOKEN_CAP_MAX tokens; when the capped window would
// begin mid-sentence and a whole sentence still fits (>= TOKEN_CAP_MIN tokens),
// the window starts after the FIRST sentence-boundary token inside it.
void applyTokenCap(std::vector<llama_token> & toks) {
    if ((int) toks.size() <= TOKEN_CAP_MAX) {
        return;
    }
    size_t start = toks.size() - (size_t) TOKEN_CAP_MAX;
    for (size_t i = start; i < toks.size(); i++) {
        if (isSentenceBoundaryPiece(std::string(llama_vocab_get_text(g_engine.vocab, toks[i])))) {
            if ((int) (toks.size() - (i + 1)) >= TOKEN_CAP_MIN) {
                start = i + 1;
            }
            break;
        }
    }
    toks.erase(toks.begin(), toks.begin() + (long) start);
}

// Decodes tokens[begin..end) into sequence seq starting at position startPos,
// optionally requesting output logits for the final token. Chunks at n_batch.
bool decodeAppend(const std::vector<llama_token> & toks, size_t begin, size_t end,
    llama_seq_id seq, llama_pos startPos, bool outputOnLast) {
    if (g_engine.ctx == nullptr || begin >= end) {
        return begin >= end;
    }
    llama_batch_ext * batch = llama_batch_ext_init(g_engine.ctx);
    if (batch == nullptr) {
        return false;
    }
    bool ok = true;
    size_t i = begin;
    while (ok && i < end) {
        llama_batch_ext_clear(batch);
        size_t chunkEnd = std::min(end, i + (size_t) N_BATCH);
        for (; i < chunkEnd && ok; i++) {
            llama_pos pos = (llama_pos) (startPos + (llama_pos) (i - begin));
            int32_t idx = llama_batch_ext_add_token(batch, seq, toks[i]);
            if (idx < 0) {
                ALOGE("decodeAppend: add_token failed idx=%d", idx);
                ok = false;
                break;
            }
            if (!llama_batch_ext_set_pos(batch, idx, &pos)) {
                ALOGE("decodeAppend: set_pos failed");
                ok = false;
                break;
            }
            if (outputOnLast && i == end - 1 && !llama_batch_ext_set_output_logits(batch, idx, true)) {
                ALOGE("decodeAppend: set_output_logits failed");
                ok = false;
                break;
            }
        }
        if (ok) {
            int32_t rc = llama_process(g_engine.ctx, LLAMA_PROCESS_TYPE_DECODE, batch);
            if (rc != 0) {
                ALOGE("decodeAppend: llama_process rc=%d seq=%d pos=%d..%d", rc,
                    (int) seq, (int) startPos, (int) (startPos + (llama_pos) (i - begin)));
                ok = false;
            }
        }
    }
    llama_batch_ext_free(batch);
    return ok;
}

llama_token argmaxToken(const float * logits, int32_t n_vocab) {
    if (logits == nullptr || n_vocab <= 0) {
        return LLAMA_TOKEN_NULL;
    }
    int32_t best = 0;
    float bestValue = logits[0];
    for (int32_t i = 1; i < n_vocab; i++) {
        if (logits[i] > bestValue) {
            bestValue = logits[i];
            best = i;
        }
    }
    return (llama_token) best;
}

// Letter-initial for the alternatives filter and the word-completion check: an ASCII letter
// or any non-ASCII byte (the UTF-8 lead byte of a multibyte letter). Digits and punctuation
// are NOT word starts (the chip rule is letters-only) and NOT mid-word continuations.
bool isLetterByte(char c) {
    unsigned char b = (unsigned char) c;
    return (b >= 'a' && b <= 'z') || (b >= 'A' && b <= 'Z') || b >= 0x80;
}

// Builds the word-extension index (the bodies vector): every vocab piece's BODY (the piece
// without its leading space - the mid-word continuation pieces carry none), sorted; a body
// "can continue" iff the tokenizer owns a LONGER body starting with it (the adjacency scan
// over the sorted bodies). Built once at load; the alternatives rollout reads it for the
// zero-decode completion check.
void buildBodyIndex() {
    g_engine.bodies.clear();
    const llama_vocab * vocab = g_engine.vocab;
    const int32_t n = llama_vocab_n_tokens(vocab);
    std::vector<char> buf(256);
    for (int32_t t = 0; t < n; t++) {
        int32_t nPiece = llama_token_to_piece(vocab, (llama_token) t,
            buf.data(), (int32_t) buf.size(), 0, false);
        if (nPiece < 0) {
            buf.resize((size_t) (-nPiece));
            nPiece = llama_token_to_piece(vocab, (llama_token) t,
                buf.data(), (int32_t) buf.size(), 0, false);
        }
        size_t start = 0;
        while (start < (size_t) nPiece && buf[start] == ' ') {
            start++;
        }
        if ((size_t) nPiece > start) {
            g_engine.bodies.emplace_back(buf.data() + start, (size_t) nPiece - start);
        }
    }
    std::sort(g_engine.bodies.begin(), g_engine.bodies.end());
}

// True when the tokenizer owns a LONGER word starting with [body]: the token's word may
// continue mid-word, so its alternative needs a completion decode instead of the trie's
// zero-decode chip. A body with no longer extension can never be continued mid-word - any
// following token would start a NEW word (its body does not extend this one).
bool bodyCanContinue(const std::string & body) {
    auto it = std::lower_bound(g_engine.bodies.begin(), g_engine.bodies.end(), body);
    if (it == g_engine.bodies.end() || *it != body) {
        return false;
    }
    for (++it; it != g_engine.bodies.end() && it->rfind(body, 0) == 0; ++it) {
        if (*it != body) {
            return true;
        }
    }
    return false;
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
    g_engine.bodies.clear();
    g_engine.bodies.shrink_to_fit();
    g_engine.n_ctx = 0;
    g_last_top1 = -1.0f;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_loadModel(
    JNIEnv * env, jobject, jstring pathJ, jint nCtx, jint nThreads) {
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
    // D-694: no second, rearranged copy of the weights. It saves 40 ms per word but costs 370 MB of RAM.
    mparams.use_extra_bufts = false;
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
    buildBodyIndex();
    g_engine.cached.clear();
    attachThreads((int) nThreads);
    g_scorer.attach(ctx, g_engine.vocab, &g_engine.cached);
    llama_set_abort_callback(ctx, [](void *) { return shouldAbort(); }, nullptr);
    g_engine.n_ctx = (int) llama_n_ctx(ctx);
    ALOGI("loadModel: ok ctx=%u batch=%u seq_max=%u vocab=%d bodies=%zu threads=%d",
        llama_n_ctx(ctx), llama_n_batch(ctx), llama_n_seq_max(ctx),
        (int) llama_vocab_n_tokens(g_engine.vocab), g_engine.bodies.size(), (int) nThreads);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_close(
    JNIEnv *, jobject) {
    closeEngine();
}

// Syncs the persistent context of sequence 0 to [text]: tokenize, apply the 32-48
// token window cap, LCP-truncate the resident cache (llama_memory_seq_rm from the
// first differing position) and decode-decode only the appended tail. Returns the
// new resident token count, or -1 on any failure (the cache then holds the intact
// common prefix; the next sync re-appends cleanly).
JNIEXPORT jint JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_syncContext(
    JNIEnv * env, jobject, jstring textJ) {
    if (g_engine.ctx == nullptr) {
        return -1;
    }
    const std::string text = jstringToStd(env, textJ);
    std::vector<llama_token> toks;
    if (text.empty()) {
        // No context at all: the honest state is an empty sequence.
        llama_memory_seq_rm(llama_get_memory(g_engine.ctx), 0, -1, -1);
        g_engine.cached.clear();
        return 0;
    }
    tokenizeInto(text, toks);
    applyTokenCap(toks);
    if (toks.empty()) {
        return -1;
    }
    llama_memory_t mem = llama_get_memory(g_engine.ctx);
    size_t common = 0;
    while (common < g_engine.cached.size() && common < toks.size() &&
        g_engine.cached[common] == toks[common]) {
        common++;
    }
    if (g_engine.cached.size() > common) {
        if (!llama_memory_seq_rm(mem, 0, (llama_pos) common, -1)) {
            ALOGE("syncContext: seq_rm failed common=%zu", common);
            return -1;
        }
    }
    if (toks.size() > common) {
        if (!decodeAppend(toks, common, toks.size(), 0, (llama_pos) common, false)) {
            // The cache keeps only the intact common prefix; a later sync with the
            // same text re-appends the tail from scratch.
            llama_memory_seq_rm(mem, 0, (llama_pos) common, -1);
            g_engine.cached.resize(common);
            return -1;
        }
    }
    g_engine.cached = toks;
    return (jint) g_engine.cached.size();
}

// Rolls the synced context out into up to topK next-word ALTERNATIVES and returns them
// space-joined as the raw text (no prefix echo, no framing) - the model-agnostic parser
// takes the words as the ranked candidates. The Qwen3 device round 6 redesign: the former
// single greedy continuation's first K words are one sentence's SEQUENTIAL words, not
// independent predictions (the measured chips "Jahrhunderts, der, sich, mit" after
// "Das ist das Werk des"), and the continuation length made every answer a ~750 ms one.
//
// The alternatives come from the SEED distribution: the best letter-initial start tokens
// (digits and punctuation cannot chip), each completed to its word end. A start token the
// vocabulary cannot extend mid-word is a COMPLETE word - it chips with zero further decodes
// (the word-extension index, built once at load); one that can extend costs a completion
// decode, and a word that does not END within the completion cap is DISCARDED - an
// unfinished word is never a chip. The typical answer is 1-3 decodes (seed + completions)
// instead of 7-12, because the words are independent the echo cannot manifest as a repeated
// line, and the whole rollout rides sequence 1 - a fresh copy per alternative
// (llama_memory_seq_rm + seq_cp) - with sequence 0's state never disturbed.
JNIEXPORT jstring JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_predictNextWords(
    JNIEnv * env, jobject, jstring prefixJ, jint topK) {
    if (g_engine.ctx == nullptr || g_engine.vocab == nullptr || topK <= 0) {
        return env->NewStringUTF("");
    }
    const std::string prefix = jstringToStd(env, prefixJ);
    g_last_top1 = -1.0f;
    llama_memory_t mem = llama_get_memory(g_engine.ctx);
    std::string out;
    bool ok = true;
    // The counters and the seed confidence reading (diagnostic-only): they live here
    // so the one diagnostic line after the rollout can always fire, failure paths included.
    int words = 0;
    int generated = 0;
    float seedTop1 = -1.0f;
    llama_pos seedPos = 0;
    const float * logits = nullptr;
    // Sequence 1 starts as a copy; every alternative re-copies it before its own decodes.
    llama_memory_seq_cp(mem, 0, 1, -1, -1);
    do {
        const size_t n = g_engine.cached.size();
        std::vector<llama_token> prefixToks;
        if (!prefix.empty()) {
            tokenizeInto(prefix, prefixToks);
        }
        if (prefixToks.empty()) {
            // Empty prefix: re-run the last cached token on sequence 1 alone. Its
            // KV entry was copied; removing it first keeps the re-decode from
            // duplicating it (llama.cpp cannot serve next-token logits for a
            // position without decoding a token there).
            if (n == 0) {
                ok = false;
                break;
            }
            llama_pos lastPos = (llama_pos) (n - 1);
            llama_memory_seq_rm(mem, 1, lastPos, -1);
            std::vector<llama_token> lastTok = {g_engine.cached.back()};
            if (!decodeAppend(lastTok, 0, 1, 1, lastPos, true)) {
                ok = false;
                break;
            }
            seedPos = (llama_pos) n;
        } else {
            if (n + prefixToks.size() + 1 > (size_t) g_engine.n_ctx) {
                ok = false;
                break;
            }
            if (!decodeAppend(prefixToks, 0, prefixToks.size(), 1,
                (llama_pos) n, true)) {
                ok = false;
                break;
            }
            seedPos = (llama_pos) (n + (llama_pos) prefixToks.size());
        }
        logits = llama_get_logits_ith(g_engine.ctx, 0);
        if (logits == nullptr) {
            ALOGE("predictNextWords: no logits after seed decode");
            ok = false;
            break;
        }
        const int32_t n_vocab = llama_vocab_n_tokens(g_engine.vocab);
        seedTop1 = top1SoftmaxProb(logits, n_vocab);
        g_last_top1 = seedTop1;

        // The seed distribution's best start tokens: one bounded selection pass (the
        // top SCAN_WIDTH by logit), then the piece filter - letter-initial after the
        // leading space, not EOG, a real piece - keeps the first topK as the
        // alternatives, best first (their order IS the ranking the parser ranks by).
        constexpr int SCAN_WIDTH = 64;
        std::vector<std::pair<float, llama_token>> best;
        best.reserve((size_t) SCAN_WIDTH);
        for (int32_t t = 0; t < n_vocab; t++) {
            const float l = logits[t];
            if (best.size() == (size_t) SCAN_WIDTH && l <= best.back().first) {
                continue;
            }
            auto it = std::lower_bound(best.begin(), best.end(), l,
                [](const std::pair<float, llama_token> & e, float v) { return e.first > v; });
            best.insert(it, std::make_pair(l, (llama_token) t));
            if (best.size() > (size_t) SCAN_WIDTH) {
                best.pop_back();
            }
        }
        std::vector<llama_token> starts;
        std::vector<char> pieceBuf(256);
        for (const auto & e : best) {
            if ((int) starts.size() >= topK) {
                break;
            }
            const llama_token t = e.second;
            if (llama_vocab_is_eog(g_engine.vocab, t)) {
                continue;
            }
            int32_t nPiece = llama_token_to_piece(g_engine.vocab, t,
                pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
            if (nPiece < 0) {
                pieceBuf.resize((size_t) (-nPiece));
                nPiece = llama_token_to_piece(g_engine.vocab, t,
                    pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
            }
            size_t start = 0;
            while (start < (size_t) nPiece && pieceBuf[start] == ' ') {
                start++;
            }
            if ((size_t) nPiece <= start || !isLetterByte(pieceBuf[start])) {
                continue;
            }
            starts.push_back(t);
        }

        // The alternatives: trie-complete words chip with zero further decodes; extendable
        // ones decode their start token once and greedy-complete to the word end, and a
        // word that does not end within the completion cap is discarded (an unfinished
        // word is never a chip). Every decode counts against the shared budget.
        for (llama_token startTok : starts) {
            if (words >= topK || generated >= ROLLOUT_TOKEN_BUDGET) {
                break;
            }
            int32_t nPiece = llama_token_to_piece(g_engine.vocab, startTok,
                pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
            if (nPiece < 0) {
                pieceBuf.resize((size_t) (-nPiece));
                nPiece = llama_token_to_piece(g_engine.vocab, startTok,
                    pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
            }
            size_t start = 0;
            while (start < (size_t) nPiece && pieceBuf[start] == ' ') {
                start++;
            }
            if ((size_t) nPiece <= start) {
                continue;
            }
            std::string word(pieceBuf.data() + start, (size_t) nPiece - start);
            bool complete = !bodyCanContinue(word);
            // D-654 round 2 (the device log): the returned word KEEPS its leading space when the
            // start piece carried one (the Ġ convention - a NEW word at a word boundary). The
            // alternatives rollout stripped it for the next-word parser's bare-word contract; that
            // parser is gone (the M2 drop), and the refine/inflection reader NEEDS the space: the
            // inflection's head rule reads "the continuation starts with a space/punctuation = the
            // no-op" (the model started a NEW word - the M1 desktop semantics, 24/24 clean). The
            // stripped space glued the model's next sentence word onto the candidate as a garbage
            // head ("Wir treffen uns am Ende" -> "Endedes", "besten" -> "bestenin" - the device
            // round's migrating junk). The body-index check below still reads the stripped body.
            bool spaceLed = start > 0;
            int completions = 0;
            if (!complete) {
                // The word can continue mid-word (the tokenizer owns a longer body): decode
                // the start token once - its logits decide whether the model actually
                // continues it and with which pieces. A fresh scratch copy per alternative.
                llama_memory_seq_rm(mem, 1, -1, -1);
                llama_memory_seq_cp(mem, 0, 1, -1, -1);
                std::vector<llama_token> one = {startTok};
                if (!decodeAppend(one, 0, 1, 1, seedPos, true)) {
                    ALOGE("predictNextWords: start decode failed pos=%d", (int) seedPos);
                    continue;
                }
                generated++;
            }
            while (!complete && completions < WORD_COMPLETION_TOKEN_CAP &&
                generated < ROLLOUT_TOKEN_BUDGET) {
                // The logits of the last decode decide: a mid-word continuation piece
                // carries no leading space (the Ġ convention - a NEW word carries it), so
                // a letter-initial piece extends the word and anything else has ended it.
                const float * lg = llama_get_logits_ith(g_engine.ctx, 0);
                if (lg == nullptr) {
                    break;
                }
                llama_token t2 = argmaxToken(lg, n_vocab);
                if (t2 == LLAMA_TOKEN_NULL || llama_vocab_is_eog(g_engine.vocab, t2)) {
                    complete = true;
                    break;
                }
                int32_t nP2 = llama_token_to_piece(g_engine.vocab, t2,
                    pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
                if (nP2 < 0) {
                    pieceBuf.resize((size_t) (-nP2));
                    nP2 = llama_token_to_piece(g_engine.vocab, t2,
                        pieceBuf.data(), (int32_t) pieceBuf.size(), 0, false);
                }
                if (nP2 <= 0) {
                    complete = true;
                    break;
                }
                std::string p2(pieceBuf.data(), (size_t) nP2);
                if (!isLetterByte(p2[0])) {
                    complete = true;
                    break;
                }
                word += p2;
                completions++;
                generated++;
                std::vector<llama_token> one = {t2};
                llama_pos pos = (llama_pos) (seedPos + completions);
                if (!decodeAppend(one, 0, 1, 1, pos, true)) {
                    ALOGE("predictNextWords: completion decode failed pos=%d", (int) pos);
                    break;
                }
            }
            if (!complete) {
                continue;
            }
            if (!out.empty()) {
                out += ' ';
            }
            if (spaceLed) {
                out += ' ';
            }
            out += word;
            words++;
        }
    } while (false);
    ALOGI("predictNextWords: words=%d tokens=%d seedTop1=%.3f",
        words, generated, seedTop1);
    llama_memory_seq_rm(mem, 1, -1, -1);
    if (!ok) {
        return env->NewStringUTF("");
    }
    return env->NewStringUTF(out.c_str());
}

// The last rollout's seed word-choice confidence (the top-1 softmax probability of the seed
// distribution, 0..1), or -1.0 when that rollout produced no reading (the engine closed, the
// seed decode failed). DIAGNOSTIC-ONLY since device round 5: the gate is gone, and the
// alternatives rollout (round 6) reads it straight off the seed decode. The provider attaches
// it to the next-word answer; the service's diagnostic line carries it to the device log (the
// conf= field) - the model-decision comparison's instrument (Qwen3 vs EuroLLM).
JNIEXPORT jfloat JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_getLastTop1Probability(
    JNIEnv *, jobject) {
    return g_last_top1;
}

// D-694: scores [formsJ] as the next word after [textJ]. The first element of the answer is the ScoreStatus; only with OK
// one score per form follows. The call gives up after [budgetMs] or once its request number is cancelled.
JNIEXPORT jfloatArray JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_scoreForms(
    JNIEnv * env, jobject, jstring textJ, jobjectArray formsJ, jint budgetMs, jint request) {
    std::vector<std::string> forms;
    const jsize count = formsJ != nullptr ? env->GetArrayLength(formsJ) : 0;
    for (jsize i = 0; i < count; i++) {
        auto form = (jstring) env->GetObjectArrayElement(formsJ, i);
        forms.push_back(jstringToStd(env, form));
        env->DeleteLocalRef(form);
    }
    g_request = (int) request;
    g_deadline = std::chrono::steady_clock::now() + std::chrono::milliseconds((int) budgetMs);
    std::vector<float> scores;
    g_scoring = true;
    const ScoreStatus status = g_scorer.score(jstringToStd(env, textJ), forms, shouldAbort, scores);
    g_scoring = false;
    scores.insert(scores.begin(), (float) (int) status);
    jfloatArray result = env->NewFloatArray((jsize) scores.size());
    if (result != nullptr) {
        env->SetFloatArrayRegion(result, 0, (jsize) scores.size(), scores.data());
    }
    return result;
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

// Debug hook: the first VOCAB_DEBUG_COUNT vocabulary pieces, so a device log can
// inspect the GGUF-carried tokenizer (the Ġ word-start marker, the specials)
// without any extra tooling.
JNIEXPORT jobjectArray JNICALL
Java_de_froehlichmedia_adaptkey_prediction_llama_LlamaJni_getVocabDebug(
    JNIEnv * env, jobject) {
    jclass stringClass = env->FindClass("java/lang/String");
    if (stringClass == nullptr || g_engine.vocab == nullptr) {
        return env->NewObjectArray(0, stringClass, nullptr);
    }
    const int32_t n = llama_vocab_n_tokens(g_engine.vocab);
    const int32_t count = std::min(n, (int32_t) VOCAB_DEBUG_COUNT);
    jobjectArray arr = env->NewObjectArray(count, stringClass, nullptr);
    std::vector<char> buf(256);
    for (int32_t i = 0; i < count; i++) {
        int32_t nPiece = llama_token_to_piece(g_engine.vocab, (llama_token) i,
            buf.data(), (int32_t) buf.size(), 0, true);
        if (nPiece < 0) {
            buf.resize((size_t) (-nPiece));
            nPiece = llama_token_to_piece(g_engine.vocab, (llama_token) i,
                buf.data(), (int32_t) buf.size(), 0, true);
        }
        std::string piece = nPiece > 0 ? std::string(buf.data(), (size_t) nPiece) : std::string();
        env->SetObjectArrayElement(arr, i, env->NewStringUTF(piece.c_str()));
    }
    return arr;
}

}  // extern "C"
