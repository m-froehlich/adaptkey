FINAL - History §663 (M2)

## §663 - the LlamaTier3Provider sits on the unchanged seam: the Qwen3 runtime answers the existing tasks (M2)

The model-transfer round's second milestone (doc/plan/qwen3-model-transfer.md, D-652) wired the
llama.cpp runtime into the keyboard at exactly the planned seam: LlamaTier3Provider implements
the unchanged Tier3Provider interface and replaces OnnxTier3Provider at the same place -
AdaptKeyService's provider build (the field is llamaProvider now), the reconcile on model
install/uninstall, the destroy path and both dispatch sites. Orchestrator, merge with the
agreement boost, amber marking (D-648), the parsers, the gates (C-06, setting, battery-saver,
password field, crash guard) and the diagnose lines stay untouched - the Befund-11-Grundsatz
holds into the new runtime. Two stale runtime comments in the service (the tier3Executor's
OrtSession line and the nextWordExecutor's ONNX-concurrency note) were updated to the llama
facts: the engine tolerates concurrent callers, its own executor serialises the native decodes.

Both production tasks run as RAW continuations over the persistent KV cache. The next-word task
(word-end moment): the sentence-aligned context window (Tier3NextWordPrompt.build - the same
D-651-aware window as before) syncs the cache, and the empty-prefix rollout continues from the
context's end; the first raw words are the candidates (Tier3NextWordResponseParser, the
Befund-10 contract) with the same one-word-per-candidate early stop the ONNX path had - the
rollout asks for exactly decoding.numCandidates words. The refine task (composing): the window
including the composing token (Tier3Prompt.build) syncs the cache, the rollout asks for exactly
ONE word (a completion is one word), and the completion-only parser (Tier3ResponseParser,
Befund 8) takes the letter head. predictFamily is deliberately NOT overridden: the interface
default returns EMPTY - the plan's §3.8 call parks family GENERATION under a BASE model while
family learning from real chips keeps harvesting; the family-reprocess channel runs inert with
this backend.

Consecutive keystrokes now append to the cache instead of re-prefilling it: the sync receives
the request's window, the JNI tokenizes, caps to the §3.1 32-48-token window, LCP-truncates and
decodes only the tail - the plan's latency lever, to be measured on the device with the
ms=/raw= lines. The provider-build diagnostic line keeps its shape with the runtime pin as the
arch value (llama.cpp/v1.1.1 n_ctx=512).

Tests: 8 JVM pins (LlamaTier3ProviderTest) driving a real LlamaNwpEngine over the scripted fake
native - the window travels verbatim into syncContext, the raw continuation flows through the
existing parsers (word candidates carry no punctuation, the refine completes the token), a
failed sync yields the empty answers WITHOUT touching the rollout, predictFamily stays inert
with zero native calls, isAvailable mirrors the engine, close closes it, and the
long-context case pins the prompt's sentence-aligned 256-char cap as the sync input. The full
suite stays green; assembleRelease with the native build for both ABIs green. Device glance:
install 702/1.5.18+ and import the Qwen3 Q4_K_M GGUF - the model loads (loadModel: ok ctx=512
...), the next-word bar answers in the two-digit-ms class (the LCP append against the measured
~1 s ONNX prefill), and the ms=/raw= lines carry the value proof. Push rides the user's own git
push.
