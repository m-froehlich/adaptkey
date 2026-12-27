FINAL - Progress D-652 bullet (Einfügen vor D-651, nach Zeile 959)

- **D-652 [Qwen3 Model Transfer] - IMPLEMENTED M1 (2026-12-12, kein Geräterunden-Wechsel - die
  Runtime reist schlafend im APK) - llama.cpp v1.1.1 (MIT) als Quelle vendored unter
  `app/src/main/cpp/llama.cpp/` (ggml/src/include/vendor/cmake + Root-CMakeLists + LICENSE; kein
  Submodule - F-Droid klont das Repo allein; keine Binary - Scanner und Reproducible-Build
  verlangen Quelle; die optionalen Bäume bleiben draußen, alles Optionale ausgeschaltet -
  CPU-Pfad genügt), die EIGENE dünne JNI-Schicht (Call 3) in `app/src/main/cpp/adaptkey-llm.cpp`
  mit exakt den fünf Plan-Primitiven als Natives auf `LlamaJni`: `loadModel` (n_ctx=512 von
  Kotlin, n_batch=128, Flash-Attention an, n_seq_max=2, embeddings aus, CPU-only), `close`,
  `syncContext` (nimmt den TEXT - der Tokenizer reist im GGUF, also lebt die ganze Vier-
  Schritten-Kette im JNI: tokenisieren, §3.1 32-48-Token-Fenster-Kappung NACH dem Tokenisieren,
  LCP-Kürzung via `llama_memory_seq_rm` ab dem ersten abweichenden Token, append-only chunked
  Batch-Decode; der Cache hält danach exakt die synchronisierten Tokens), `predictNextWords`
  (greedy Rollout auf der Scratch-Sequenz 1 - eine volle `llama_memory_seq_cp`-Kopie von
  Sequenz 0, danach IMMER verworfen, Sequenz 0 unberührt; der Empty-Prefix-Fall re-decodiert
  das letzte Cache-Token allein statt einem veralteten Logits-Puffer zu vertrauen; der ROHE
  Fortsetzungstext kommt zurück und füttert die bestehenden modellagnostischen Parser
  unverändert), `getVocabDebug` (Geräte-Inspektionshaken für den GGUF-Tokenizer). Gradle:
  `externalNativeBuild` CMake 3.22.1, `ndkVersion` gepinnt 28.2.13676358 (r28c), 16-KB-Page-
  Linker-Flag explizit, abiFilters unverändert, STL-Chip entschieden c++_static (adaptkey_llm
  ist die einzige Native-Library - kein libc++_shared.so im APK). Ein armv7-eigenes Gate:
  GGML_LLAMAFILE für armeabi-v7a aus (sgemm.cpp nutzt fp16-NEON-Intrinsics, die die armv7-
  Toolchain nicht deklariert; arm64 behält die Optimierung). Kotlin: `prediction/llama/
  LlamaJni.kt` (Brücke, Bibliothek lädt träge beim ersten Einsatz) + `prediction/llama/
  LlamaNwpEngine.kt` - der Wrapper besitzt den single Daemon-Thread-Executor (ein Thread
  besitzt das Modell), die Verfügbarkeits-Maschine (erfolgreicher Load ist die ganze Story;
  Queries kurzschließen unberührbar, während unavailable/closed), Throw-als-Fehllast,
  idempotentes Close, Single-Slot-Re-Load (schließt das vorherige Modell zuerst). Tests: 14
  JVM-Pins (`LlamaNwpEngineTest`) über ein Fake-Native. APK trägt das schlafende
  `libadaptkey_llm.so` (gestrippt 6,3 MB arm64 / 4,6 MB armv7; APK 43 -> 46,7 MB); kein
  Tastaturverhalten geändert (M1-Scope) - der Geräte-Glance (Modell lädt + Load-Diagnosezeile)
  landet mit M2s Provider-Verdrahtung. assembleRelease grün (Native-Build beide ABIs), volle
  Suite grün (Debug-Variante).
