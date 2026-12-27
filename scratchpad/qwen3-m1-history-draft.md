FINAL - History §662 (nach grünem Build/Suite einzufügen)

## §662 - the Qwen3 transfer opens: llama.cpp v1.1.1 vendored and the own thin JNI layer builds (M1, no keyboard behaviour changed)

The implementation round for doc/plan/qwen3-model-transfer.md (D-652, Qwen3 Model Transfer)
started with M1 exactly as planned: the pinned llama.cpp release v1.1.1 (MIT) is vendored as
plain source under app/src/main/cpp/llama.cpp/ (ggml/, src/, include/, vendor/, cmake/ plus
the root CMakeLists and LICENSE - no git submodule, since F-Droid clones the repo alone, and
no binary, since the scanner and the reproducible build both require source). The examples/
tests/tools/server trees stay out; the snapshot builds with every optional piece switched off
(LLAMA_BUILD_TESTS/EXAMPLES/TOOLS/SERVER/APP/MTMD = OFF, GGML_OPENMP = OFF) - the CPU path is
all the phones need.

The own thin JNI layer (the delegated call 3) lives in app/src/main/cpp/adaptkey-llm.cpp and
exposes exactly the plan's five primitives as natives on the new LlamaJni class:
loadModel(path, nCtx, nThreads) (n_ctx=512 from Kotlin, n_batch=128, flash attention on,
n_seq_max=2, embeddings off, CPU-only), close(), syncContext(text), predictNextWords(prefix,
topK) and getVocabDebug(). Two contracts deserve the words: syncContext receives the TEXT -
the tokenizer travels in the GGUF, so the whole four-step chain lives in the JNI (tokenize,
the §3.1 32-48-token window cap applied after tokenizing, LCP truncation via
llama_memory_seq_rm from the first differing token, append-only chunked batch decode; the
cache then holds exactly the synced tokens, and the return value is the new resident count).
And predictNextWords rolls the synced context out on the scratch sequence 1 - a full
llama_memory_seq_cp copy of sequence 0 that is ALWAYS discarded afterwards, sequence 0's
state never disturbed; the empty-prefix case re-runs the last cached token on the copy alone
instead of trusting a stale logits buffer (llama.cpp cannot serve next-token logits for a
position without decoding a token there). The RAW continuation string comes back and feeds
the existing model-agnostic parsers unchanged (Befund-11-Grundsatz); getVocabDebug() is the
device-side tokenizer inspection hook.

Gradle wiring: externalNativeBuild CMake in app/build.gradle.kts (path
app/src/main/cpp/CMakeLists.txt, version 3.22.1), ndkVersion pinned to 28.2.13676358 (r28c)
so the F-Droid recipe reproduces the exact toolchain, the 16-KB-page linker flag
(-Wl,-z,max-page-size=16384) set explicitly, abiFilters unchanged (arm64-v8a, armeabi-v7a),
and the STL chip (the plan's open decision) decided: c++_static - adaptkey_llm is the app's
single native library, so the static STL keeps libc++_shared.so out of the APK entirely and
cannot clash with any other .so. One armv7-specific gate closed the first red build: the
llamafile small-matrix GEMM (sgemm.cpp) uses fp16 NEON intrinsics (vld1q_f16) the armv7
toolchain does not declare, so GGML_LLAMAFILE is switched off for armeabi-v7a only - arm64
keeps the optimization.

The Kotlin side: prediction/llama/LlamaJni.kt (the bridge, the shared library loads lazily on
first use) and prediction/llama/LlamaNwpEngine.kt - the wrapper owning the single daemon-
thread executor (the concept's one-thread-owns-the-model principle), the availability state
machine (a successful load is the whole story; queries short-circuit without touching the
native side while unavailable or closed), the throwing-load-is-a-failed-load contract, the
idempotent close and the single-slot re-load (a re-load closes the previous model first,
mirroring the import flow). Tests: 14 JVM pins (LlamaNwpEngineTest) over a fake native -
availability, the unavailable short-circuits, verbatim delegation, the -1 and empty-answer
propagation, getVocabDebug delegation, close idempotence, post-close short-circuits, re-load
order, one-daemon-thread serialization and the default executor being a daemon.

No keyboard behaviour is wired yet (M1's own scope): the APK carries the dormant
libadaptkey_llm.so (stripped 6.3 MB arm64 / 4.6 MB armv7, APK 43 -> 46.7 MB); the engine
already logs its load line (loadModel: ok ctx=... batch=... seq_max=... vocab=... threads=...)
for the device glance, which lands with M2's provider wiring. assembleRelease green with the
native build for both ABIs; full suite green (debug variant). Push rides the user's own git
push.
