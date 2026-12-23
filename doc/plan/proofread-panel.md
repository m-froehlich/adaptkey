# AdaptKey — Plan: the Proofread Panel — whole-field offline correction over the mini-LLM (D-673)

**Status: OPEN — plan created 2026-12-22 (D-673) out of the planning chat of 2026-12-21/22;
no code yet. Phase 0 (the panel look) is deliberately undecided and lands as the first device
round. Hard precondition M0: the first Qwen3 release with a live LLM (D-654 device-accepted AND
the History §690 HARD-OFF lifted) — this plan is NOT a lever to re-open the LLM line. The
model/runtime questions are owned jointly with the LLM line (`llm-casus-engine.md`).**

Origin: the 2026-12-21 gap-analysis row "Rewrite/proofread selected text via the mini-LLM"
(`doc/analysis/feature-gap-vs-mainstream-keyboards.md`, effort M post-D-654), evolved over two
planning chat rounds. The bar-level micro-rewrite (selection popup, action chips, register
variants) was dropped on the user's call — the real use case is a whole text (an email, a
letter), and the right vessel is a full-surface review panel, not the suggestion bar:
"Das Feature wird man vermutlich nicht nutzen, um eine kurze Chat-Nachricht probelesen zu
lassen, sondern eher einen ganzen Text." The reference set the users know (Gboard's Pixel
Proofread, Grammarly, Samsung Writing Assistant) matches the panel shape — highlight, review,
apply — while this stays offline and FOSS, where the field is empty.

---

## 0. Summary

- **One button, one panel.** An Extra-Row button (an icon, no string) opens a full-surface
  review panel — the layout references the onboarding full-screen pattern; the editor field
  is no longer visible or reachable while the panel stands.
- **Whole field in, sentence by sentence corrected.** The panel reads the ENTIRE field text,
  then corrects it sentence by sentence with cascading context: the already-corrected text
  enters every next sentence's prompt as context, the decode output stays one sentence.
  Pure corrections only — no register, no reformulation.
- **Progress is a bar, not the amber words.** A determinate bar (sentence n of N + cancel)
  grows between the text block and the keyboard while the pipeline runs; a clean text must
  not feel dead. Corrected words still appear amber as they land.
- **The review is a bar pair.** Every corrected word defaults ACCEPTED (amber at word level
  in the panel text). Focusing a word drives the suggestion bar: ORIGINAL (black) →
  CORRECTION (amber); the original tap reverts the word, the correction tap re-accepts it.
  "Next correction" navigates and selects the whole word — the editor caret never moves.
- **The apply is diff-based.** Only the changed stretches return to the field, each as ONE
  editor operation (`setSelection` over the stretch + `commitText`), batched — unchanged
  text is never touched (the D-383 discipline), the original caret position is restored,
  and nothing is learned from panel content. Behind a stale-snapshot guard and a one-shot
  undo chip.
- **Nothing proactively consumes the model.** The pipeline runs only when the user opens
  the panel; the existing global gate set answers first.

## 1. The decision record (the user's calls, 2026-12-21/22)

1. **The panel, not the bar.** "Ich halte das für zu groß, um in eine Chipleiste gepresst zu
   werden." A full-surface panel "wie im Onboarding", activated by an Extra-Row button. The
   exact look is decided at Phase 0 ("so dass es schön aussieht") and stands undecided in
   this plan on purpose.
2. **Whole texts, not chat lines.** The panel takes the whole field content.
3. **Pure corrections only (F6).** "Ein Mini-LLM ist vermutlich vollkommen überfordert von
   einer Umformulierung. Wir müssen uns auch reine Korrekturen beschränken." — no
   "Formeller"/"Kürzer", no register variants; they stay dropped until the model line
   proves otherwise.
4. **The progress bar (the 2026-12-22 call).** The purlling amber words are not a progress
   indicator: "Wenn nichts korrigiert werden muss, und es trotzdem 10 Sekunden dauert,
   wirkt es tot. Ein Balken sollte zwischen Textblock und Tastatur wachsen."
5. **Review-bar pair only (N10).** No dictionary-neighbour chips in V1: the hope is that
   "das LLM diese Korrektur durch den guten und vollständigen Kontext und das vertippte
   Wort selbst besser bewältigen kann als das Wörterbuch". (b)/(c) stay on file (§8).
6. **Diff-based apply (N2).** Only changed stretches, one-op batches.
7. **Read-only panel V1 (N3).**
8. **Cancel semantics (N4).** Already-corrected sentences stay; the apply covers those only.
9. **Active keyboard language V1 (N5).** Mixed-language texts are later.
10. **The panel owns the screen (N6).** The user did not picture the original field visible
    during the run — so there is no "text changed meanwhile" UX path; the stale check
    survives only as a cheap technical guard.
11. **Model/runtime questions ride with the LLM line (F3).** "Vielleicht braucht es doch
    ein anderes LLM" — the panel plan records the frame; the measurements decide.

## 2. Precondition and gates

- **M0 (hard):** the first Qwen3 release with a live LLM — D-654 device-accepted AND the
  History §690 HARD-OFF (`LLM_USAGE_HARD_OFF`) lifted. Until then nothing builds here; the
  topic is not a lever to re-open the LLM line.
- **Per-open gates, checked fresh when the button is tapped:** a model installed, C-06 not
  DISABLED, not in battery-saver mode (read fresh, never cached), never a password field
  (the D-650 field concept — the button hides there entirely), and the §690 HARD-OFF
  constant. The incognito stance follows the landed D-669 (Incognito Flag Compliance):
  flagged fields keep the active mini-LLM running inference-only, and the panel is pure
  inference on the user's own visible text — whether the WHOLE-field read fits that stance
  is confirmed at Phase 0 (§11).
- **Nothing learned:** panel content is editor foreign material, not typed input — no
  learning, no bigram reinforcement, no log entries carrying field text (the D-650
  principle, generalised beyond password fields).

## 3. Reading the field

1. Primary: `InputConnection.getExtractedText(new ExtractedTextRequest(), 0)` — the full
   text WITH offsets (`startOffset`), the foundation of the diff write-back. Editor support
   is flaky (null results are common).
2. Fallback: `getTextBeforeCursor` + `getTextAfterCursor` around the caret; offsets are
   reconstructed (caret − beforeLength); the panel then covers only the readable window.
3. Both null → the panel is simply not offered for that field; how the button behaves
   there (inert vs. hidden) is a Phase 0 look point.
4. Length cap (~10,000 chars; the concrete value is measured at M1): beyond it the panel
   proofs the first N chars and states so (one string with a placeholder).
5. The field snapshot (text + caret + offsets) is kept for the panel's whole lifetime; the
   stale guard compares against it before the apply (§6).

## 4. The sentence pipeline (processing state)

- Sentence segmentation reuses the existing sentence mechanics (the `sentenceAlignedWindow`
  lineage incl. the D-651 committed-delimiter rules) — no new boundary machine.
- For sentence i the prompt carries (a) the corrected text up to sentence i as context
  (cap ~1,000 chars — a measurement value owned with the LLM line, §7) and (b) sentence i
  as the object to correct. The model READS the full context but WRITES only sentence i —
  the context window is not the constraint, decode time is (output scales with length).
- KV-cache growth per the D-652 (Qwen3 Model Transfer) mechanics: each next sentence only
  adds its own prefill (LCP truncation over the growing shared prefix), so the cascading
  context stays cheap per sentence.
- Prompt frames: BASE-model few-shot continuation pairs, NOT instruct prompts (the
  Befund-10 lesson: base models ignore list instructions and echo). Stop strings;
  temperature ≈ 0; `max_tokens` coupled to the input sentence length. Parser discipline
  carries over from D-652: the echo filter, the loop filter, the Ġ word-boundary trims,
  whitespace-normalised output.
- The output diffs against the original sentence at word level; changed words render amber
  and default ACCEPTED. A sentence whose output fails the filters (echo/garbage/empty)
  stays untouched (safe-fail), no retry storm — the pipeline moves on.
- **The progress bar**: determinate, sentence n of N (a locale-neutral "n/N" figure is
  allowed), with a cancel control beside it. Cancel: already-corrected sentences stay, the
  pipeline stops, the review state opens on what exists. A run with zero corrections ends
  in the "no corrections found" note (one string) and the panel closes on its tap.
- The pipeline runs on the existing single-thread LLM executor (never the IME main
  thread); dispatches serialise with the casus engine (§7).

## 5. The review state

- Word state machine: ACCEPTED (default) / REVERTED. Amber marks the LLM-origin diff
  portion (the D-648 (LLM Chips Amber) semantics, generalised from the chip diff to
  word-level panel text). REVERTED words render as the original, uncoloured, and drop out
  of the apply.
- Focusing a word drives the suggestion bar as the review surface: ORIGINAL (black) →
  CORRECTION (amber); the original tap reverts, the correction tap re-accepts. The bar
  serves no other chips while the panel stands.
- "Next correction" jumps to the following correction and SELECTS the whole word (the
  selection is the visual confirmation and the action surface; a cursor-behind would invite
  typing into the panel). The editor caret never moves during the panel's lifetime. A
  "previous correction" counterpart is a Phase 0 look question.
- "Reset all" reverts every word (local, cheap).
- The panel is read-only V1 (N3): preview + per-word revert + reset all; an editable panel
  is Phase 2 material.

## 6. The apply (diff-based write-back)

- One Apply tap. The accepted changes form word-level diffs over the original offset space
  (from the extracted text's `startOffset`); contiguous changed words merge into stretches.
- Per stretch: `setSelection(start, end)` + `commitText(corrected)` — ONE editor operation
  (the editor deletes the selection itself as part of commitText; no separate
  delete-then-reinsert pair, the D-383 lesson), all stretches inside one
  `beginBatchEdit`/`endBatchEdit`, written by a background serialiser. Unchanged text is
  never touched: the editor's own undo history, styles and markers survive as far as the
  editor keeps them; the original caret position is restored afterwards.
- **Stale guard:** the field snapshot (§3) is re-read before the apply and compared; a
  changed field refuses the apply with the "text changed — reopen the panel" note (one
  string). A field change (onStartInput/onFinishInput — also reachable via Recents/Home)
  closes the panel WITHOUT applying.
- One-shot undo chip in the bar after the apply (the original snapshot re-applied through
  the same mechanism); it expires on the next field change. The existing undo string is
  reused if the A-07 family already carries one.
- Reverted words never reach the field; a run with everything reverted applies nothing.

## 7. The model/runtime frame (owned with the LLM line)

- Same runtime, one model context, one queue: the proofread run is its own job type on its
  own KV sequence; the casus engine's keystroke cache idles while the panel stands (the
  user is reviewing, not typing) and re-syncs via LCP after the panel closes.
- The context cap (default ~1,000 chars), the per-sentence latency budget and the quality
  verdict over real whole texts are MEASUREMENT questions, settled in the M2 device round
  together with the LLM line (`llm-casus-engine.md`). The same measurements feed the
  LLM-line decision whether 0.6B suffices for proofread frames — a model change is an
  LLM-line decision, not a panel decision.
- V1 language: the active keyboard language drives the prompt frames (German first; the
  frames' language follows the active language DE/EN). Mixed-language texts are later (N5).
- Amber is the D-648 tint; the bar pair carries it (original black, correction amber).

## 8. Deliberately out of scope (kept on file)

- **Dictionary-neighbour chips** in the review bar (b): free via the autocorrect neighbour
  machinery (zero decodes) — revisited if the LLM disappoints on typo words.
- **On-demand "more suggestions"** (c): a chip on the focused word fetching 2–3 LLM
  alternatives, user-initiated so decode costs stay opt-in ("Und mit einem Button auch
  kosteneffizient, weil nur auf Wunsch ausgelöst"). Only worth it with HARD filtering —
  "Frei phantasierte Wörter helfen hier niemandem"; if the pipeline ever finds a way to
  surface context-sound word alternatives, "wäre das ein echter Mehrwert".
- Panel editability, mixed-language detection, register variants
  ("Formeller"/"Kürzer"/"Kürzer"-family), any proactive/passive auto-proofread.

## 9. Milestones

- **M0** — the precondition gate (§2); nothing builds before the first live-LLM release.
- **Phase 0** — the look round: panel skeleton (Extra-Row button slot, field read,
  read-only text view, close on field change) laid out on the device; the user decides the
  arrangement (text block / progress zone / chip zone / margins) "so dass es schön
  aussieht".
- **M1** — field read + snapshot + length cap + exclusion gates.
- **M2** — the sentence pipeline: frames, KV growth, progress bar, cancel, safe-fail; the
  measurement round (quality over real texts, per-sentence latency, context cap) together
  with the LLM line.
- **M3** — the review state: word state machine, bar pair, next-correction navigation,
  reset all.
- **M4** — diff apply, stale guard, undo chip, caret restore.
- **M5** — strings ×32, feature-catalog entry (the D-661 pattern) once the release slot is
  known.

Size: **M–L** — the panel UI is the biggest new block (~4–6 rounds incl. Phase 0 and the
measurement rounds), heavier than the gap-analysis's initial M.

## 10. Strings (32 locales)

The button is an icon (no string); the cancel control is an icon where the look allows it.
New strings: 1) the panel title ("Korrekturlesen"), 2) the length-cap note (with a
placeholder), 3) "no corrections found", 4) the stale-refusal note, 5) "undo" — reused if
the A-07 family already carries one. The feature-catalog entry joins at M5.

## 11. Open points

- Phase 0: the panel look, the bar/progress placement, whether "previous correction"
  exists, the not-offered state of the button on unreadable fields. The Extra-Row slot:
  D-669 has meanwhile occupied slot 2 (🕶 beside 🔑) — the proofread button takes its own
  slot, placement is a Phase 0 look point.
- Incognito fields (D-669 landed meanwhile): the panel follows the inference-only stance,
  but the WHOLE-field read goes one step beyond the casus engine's current-line read — the
  user confirms the scope at Phase 0 (offer the panel vs. hide it in flagged fields).
- M2 measurements: context cap, latency budget, quality verdict — together with the LLM
  line.
- Editor compatibility of the apply (which editors keep styles/undo across
  setSelection+commitText) — verified per device round; the safe-fail and the diff-based
  stretches keep the blast radius small.
