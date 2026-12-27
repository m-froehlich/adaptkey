
---

## §667 - the ONNX era ends: the SmolLM2 stack flies completely and the startup reconcile sweeps the legacy slot (M5, the user's immediate call)

The model-transfer round's removal milestone (doc/plan/qwen3-model-transfer.md, D-652, M5) landed
immediately on the user's explicit call - the device-acceptance gate was answered with "Entferne
SmolLM2/ONNX komplett schon jetzt. Es funktionierte so schlecht, das ist nicht erhaltenswert", the
merciless-cleanup licence made real: the mini-LLM never worked in any released build, so there was
nothing to bridge and no reason to keep a stack the new runtime replaces.

Deleted, verified per import-grep before the cut (the ONNX Runtime was tier-3's alone, and the M2
provider swap had already cut every external reference): OnnxCausalLmSession, OnnxTier3Provider,
BpeTokenizer, Tier3TokenizerLoader, Tier3TokenizerParser, VocabJson, ByteLevel, Fp16 - their tests
(OnnxCausalLmSessionTest, BpeTokenizerTest, BpeTokenizerParityTest, Tier3TokenizerLoaderRoboTest,
Tier3TokenizerParserTest, plus the byte-level/fp16/vocab pins of the same dying classes), the
test-only tokenizer golden resources, the bundled assets tier3/vocab.json + merges.txt (the GGUF
carries the tokenizer), and the ORT dependency itself with its catalog entry. Kept deliberately
untouched (the format-agnostic infrastructure): Tier3ModelInstaller, Tier3ModelStorage,
Tier3RuntimeState and their tests, still in the prediction/onnx package (the plan's optional
cosmetic rename skipped - no churn without a reason). R8: both keep rules died with their subjects
(ai.onnxruntime.** and the Befund-2 prediction.onnx.** rule - the shrink-fragility died with the
pipeline; the survivors are normally reachable and need no rule of their own). Tier3ModelFiles lost
its ONNX-era asset constants. The APK loses the ORT native libs (~20 MB class).

The startup reconcile is the cleanup's completion (the plan's user requirement): the service's
first start sweeps the slot directory per MAGIC, not just by name - model.gguf and any file
carrying the GGUF signature stay (never delete weights), every other file (the legacy ONNX graph, a
stale .part of its own) is deleted with the freed bytes in the diagnostic line, and a stale
Tier3RuntimeState record is cleared so the screens read the honest file state. For the install
that never re-imports: the ~280 MiB / ~1.1 GiB legacy files die at the first start of this build,
the provider build finds nothing, and the model screen reads the honest "not set up" - no
half-alive legacy state anywhere, and the first Qwen3 F-Droid release ships with no ONNX trace.

Full suite green (debug variant, 0 failures); assembleRelease green. Push rides the user's own git
push.
