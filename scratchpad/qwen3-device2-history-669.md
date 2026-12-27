
---

## §669 - Qwen3 device round 2: the user's Gemini hint settles the quality mystery - the trailing space was the bug (hotfix)

The second device round (707) brought the chips into the visibility range (the user: they arrive
within a second) but the QUALITY stayed a bitter disappointment ("100x10 Zoll Quadrats...", math
exercises, dates - never casus German), and one second still felt slow against the plan's
two-digit-millisecond promise. The user carried Gemini's hint into the round: **the trailing
space**. A GPT-2-style BPE tokenizer (Qwen3/EuroLLM/SmolLM2/Salamandra) carries its word-boundary
distribution on the SPACE-PREFIXED (Ġ) word pieces; a context fed WITH its trailing space consumes
the space as its own token first, and the distribution after that consumed boundary collapses into
web-text continuations.

**Desktop verification before any code** (llama.cpp's own reference tools, the same GGUF files):
- mradermacher Qwen3-0.6B-Base Q4_K_M (the phone's exact file), RAW completion (llama-server
  /completion - the JNI's exact semantics, no template): WITH " " -> "10x10 Zoll Quadrats ist 10
  Zoll hoch" (the phone's output, reproduced exactly); WITHOUT " " -> " Reißverschlusses ist ein
  Zeichen für eine gute Qualität" - **"eines grünen Reißverschlusses": kasus-perfect Genitiv
  German from the SAME file**.
- EuroLLM-1.7B Q8_0: WITH -> "10-Euro-Scheins ist seit 2002"; WITHOUT -> " Teppichs ist ein
  beliebtes Motiv in der Malerei" (Genitiv-s ✓).
- Qwen3-0.6B-Base Q8_0: WITH -> "3D-Druckbogens ist ein Beispiel..."; WITHOUT -> " Pflanzensatzes
  ist ein Beispiel für eine natürliche Verwendung" (Genitiv-s ✓).
Universal across models and quants. The fix: the provider trims the trailing space off the aligned
window before the sync (the first generated token carries the Ġ space itself; the existing parser's
letter-run extraction absorbs it), and the M3 prime syncs the same trimmed shape so the request
still hits the cache. No JNI change - the rollout already seeds from the cache's last token.

The verification also caught and corrected the round's own test-harness trap: llama-cli and
llama-completion in b12977 run CONVERSATION semantics (the GGUF's chat template over a base model
that never learned it), which had produced the same garbage shape locally and briefly mis-pointed
the diagnosis at the conversions. The clean instrument is llama-server's /completion endpoint -
raw, template-free, exactly the JNI's path. With it, the mradermacher Q4_K_M phone file reproduced
the phone's output exactly, and the reference comparison across runtimes (transformers on the
official base safetensors: " Paris." and German continuations) confirmed the weights and the
conversion numerically correct (F16 values byte-verified against the safetensors BF16; all norm
weights exact).

Tests: LlamaTier3ProviderTest pins the trimmed sync (with-space trimmed, already-trimmed
idempotent) and the adjusted long-context cap pin; the full suite green. Push rides the user's own
git push.
