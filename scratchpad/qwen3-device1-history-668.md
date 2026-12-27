
---

## §668 - Qwen3 device round 1, finding 1: the runtime works but the answers land seconds late - the rollout budget returns to the finding-9 number, the prime stops syncing the discarded shape (hotfix)

The user installed 706 and imported the Q4_K_M GGUF. The log proves the runtime itself works:
`tier3NextWord: answer candidates=N raw=...` lines arrive (no crash, no provider rebuild, no
crash-guard trip), the raw continuations are real base-model German ("Wir treffen uns am " ->
"15.03.2019 um 19:00 Uhr", "Ich habe den " -> "1. Tag der Gesundheitskampagne") - but they land
**7-19 seconds after the word-end moment**, when the bar has moved on and been re-rendered by the
next keystrokes; the prepared candidates never became visible chips. The user's report: "Ich sehe
aber nichts von seiner Arbeit."

Three causes, all fixable in the runtime's own parameters and the M3 prime:

1. **The rollout budget**: the JNI's 64-token budget let a word-end request run 15-30 fresh token
   decodes (the 10-word early stop bound far later than the old ONNX path's 12-token budget). The
   budget returns to 12 - the D-641 finding-9 number the plan's own device round calibrated for
   exactly this reason ("draining the whole token budget was the reported ~2 s pop-in").
2. **The M3 prime's shape mismatch**: while a composing token was live, the prime synced the refine
   task's window shape - which the next word-end request then discarded wholesale (LCP=0 against
   the refine-shaped cache), GUARANTEEING a full context re-prefill at every word end. The prime
   now runs only in the composing-empty (word-end) shape - the shape the next request actually
   uses, so the request hits the cache; the refine requests' own syncs are cheap appends by
   construction and need no prime of their own.
3. **The pinned flash attention**: the plan's flash_attn=ENABLED could force the CPU backend onto a
   slower path - the one backend where forced FA is not obviously a win. AUTO keeps the intent (FA
   wherever the backend serves it well) and lets llama.cpp decide.

Honest separation: the model's answer quality is a SEPARATE question from the latency - the log's
raw continuations are grammatically plausible base-model text, but dull/hallucinated for the casus
task (the D-641-era SmolLM2 "Tors." was sharper); the fast loop is the precondition for judging
that fairly, and the next device round reads it off the same ms=/raw= lines.

Hotfix: adaptkey-llm.cpp (budget 12, FA AUTO), AdaptKeyService.primeTier3Cache (the composing-active
case deliberately does not prime; the unused Tier3Prompt/Tier3Request imports left with the shape
branch). Push rides the user's own git push.
