# AdaptKey — Plan: the LLM Casus Engine — the next-word drop, the casus inflection of the delivered chips, the amber diff

**Status: DONE — closed 2026-12-26 on the user's instruction. The open rest of this plan was replaced by
`llm-integration.md` (D-694), which also lifted the HARD-OFF described below. What follows is the state of
2026-12-17.**

**Plan created 2026-12-14 (D-654). M1 MEASURED (the reliability table lives in §4/M1;
the mechanic parameters decided: the head rule, the 3-letter head cap). The user's go for M3
arrived on the reach data ("Ja, M3 bauen"). M2 (the next-word drop + the sentence-start output
suppression) and M3+M4 (the inflection engine + the amber diff) IMPLEMENTED the same day
(History §680/§681; 2519 tests, 0 failures) — M2 pending its device cycle on 1.5.32/716, M3+M4
pending theirs on 1.5.33/717. M5 (the gate refinement with the prefix clause) is also IMPLEMENTED
(the user's call to build it now). The predecessor plan `llm-casus-next-word.md` is REMOVED
(ersatzlos, the user's call - the pivot made it pointless). The DEVICE ROUNDS 2+3 refuted the
round-2 displacement shape (the no-op head carries no casus verdict - the round-3 History §683):
the word end reverts to fires-only promotion through the merge, and the COMPOSE-MODE casus walk
lands (the plan §3.2 pulled in - the user's open call 3, their "des Teu" report: the casus-correct
completions must lead the TYPING bar). Current shipped state: 1.5.31/715 → 1.5.32/716 (M2) →
1.5.33/717 (M3+M4) → 1.5.34/718 (M5) → 1.5.35/719 (the device round 2) → 1.5.36/720 (the device
round 3). THE RELEASE DECISION (2026-12-17, History §690): the topic is POSTPONED to a more
powerful AI - the coming release ships the LLM usage HARD-OFF (the one-constant gate
LLM_USAGE_HARD_OFF in the service: the provider never builds, every consumer inert on its null
gate; the Qwen code, the model screens and the SmolLM sweep stay) with every LLM setting grayed
out (stored values untouched, no migration coding). The deterministic tier-1 genitive-pair
collapse (§689) stays wired; its case keys are per-language LanguageRules data since round 9
(the user's objection answered - no language is the only one by construction). Nothing of
rounds 7-10 is released: 1.5.42/727 is the concluding slot. The reading list for the fresh chat:
History §670-§690, the anchor
`scratchpad/qwen3-fortsetzung-handoff.md`, and this plan.**

Origin: the user's round-8 evaluation ("Wir treten auf der Stelle") and the clarified design (2026-12-14).
Five device rounds of data (History §670-§676) established: the free next-word alternatives were
grammatically correct (casus!) but semantically random — "fast nie ist es genau das Wort, das man schreiben
wollte. Und einfach random Wörter im korrekten Kasus eingestreut zu bekommen, bringt niemandem etwas."
Meanwhile the refinement completions (the casus-aware completion of the typed fragment) were the wins the
user rated "viel besser". THE PIVOT: the LLM stops being a free next-word predictor and becomes the CASUS
ENGINE — it corrects the FORM of the delivered tier-1 chips and completes the typed fragment
casus-aware. "Das LLM soll fast ausschließlich Wörter vervollständigen oder sie in den korrekten Kasus
bringen, was immer bedeutet, dass sie in einem starken Zusammenhang zur Eingabe stehen."

---

## 0. Kurzfassung

- **The word-end moment goes LLM-free.** The tier-1 bar (learned bigrams/trigrams + dictionary) stands
  instantly (~20 ms); no LLM decode fires at the word end at all. The free next-word alternatives are
  DROPPED (the user's explicit call).
- **The LLM's new word-end job: the CASUS INFLECTION of the delivered chips.** The LLM receives exactly the
  delivered candidates (closed world — it invents nothing) and returns them in the sentence's casus:
  "Das ist das Werk des " + the candidates [Teufel, Jahres] → [Teufel**s**, Jahres(no-op)]. The chips
  adjust progressively AFTERWARDS ("mit etwas Latenz und passt die Chips nachträglich an" — the user's
  pattern: the base chips stand, "hält man kurz inne, sieht man die korrigierten Chips").
- **The compose moment stays as shipped** (the refine: the completion + the completion gate + the casus
  displacement — all green since 1.5.31).
- **The amber diff**: when the LLM corrected a form, the DIFFERENCE PORTION of the chip renders amber
  ("Teufel" -> "Teufel**s**": the "s" amber; no diff -> nothing; a full replacement -> all). The user's
  compromise — they want to SEE the correction.
- **The sentence-start bigram suppression**: the first word of a sentence is never suggested — the
  cross-sentence learned bigram rows (the D-651 legacy: "already-learned rows are unidentifiable
  retroactively and stay") must never be OUTPUT at sentence starts.
- **The §3.8 parking of `qwen3-model-transfer.md` is officially DISSOLVED** (the user: "Das ist absoluter
  Kernbestandteil dieses Releases und muss mit rein") — the casus feature is core to the next release.

## 1. The decision record (the user's calls, 2026-12-14)

1. **The free next-word LLM chips: DROPPED completely.** "sie bisher noch nie ein brauchbares Wort
   generiert haben... Wenn die LLM next words nur Füllmaterial sind und noch dazu eine Sekunde zu spät
   rein kommen und den Akku belasten, sind sie die Sache nicht wert. Lassen wir sie also komplett weg und
   belassen es bei der Vervollständigung auf Basis des Wörterbuches/Bigramme im korrekten Kasus."
2. **The casus correction of the delivered chips: core to this release.** The LLM receives exactly the
   delivered bigram words ("Es gibt genau die gelieferten Bigramme rein") and returns them in the correct
   casus ("Alles, was im Bigramm 'falsch' war, wird angepasst"). The chips adjust progressively after the
   word end.
3. **The sentence-start suppression: decided.** The first word of a sentence is practically never
   suggestible (no casus context) — the cross-sentence bigram rows (a past bug's legacy) must never be
   output.
4. **The amber diff: decided** (the user's compromise): the DIFFERENCE PORTION of the word renders amber
   ("möglicherweise alles außer dem ersten Buchstaben oder mal alles") — the correction is visible, and
   the marking is honest about what the LLM actually changed.
5. **The battery honesty acknowledged by the user**: "den Akkuverbrauch sehe ich hierbei nicht sinken,
   weil das LLM doch immer im Einsatz wäre" — the inflection spends MORE decodes than the old free
   next-words, deliberately, on corrections of real candidates instead of free words.
6. **The §3.8 dissolution: decided** ("Das löse ich hiermit offiziell auf").

## 2. The current state at plan creation (what exists and stays)

Shipped 1.5.31/715 (History §670-§677):
- **The alternatives rollout** (`app/src/main/cpp/adaptkey-llm.cpp`, predictNextWords): the trie-complete
  zero-decode words, the completion cap discarding unfinished words — STAYS: the refine (topK=1) is the
  completion mechanism, and M3's inflection loop reuses the splice-decode pattern.
- **The document guard** (`Tier3ContextShape`): the current-line shape for the inflection frames — STAYS.
- **The completion gate** (the orchestrator's completionKnown -> the store's isKnownWord + the lowercase
  fallback): STAYS for the compose completion (the garbage echo died here).
- **The casus displacement** (refinementTier3Weight 1.25): STAYS (the completion leads its merge).
- **The diagnostics**: tier3Refine llm=[...]/merged=[...], tier3NextWord conf=/raw=.
- **D-651** (the sentence-boundary cut): the LEARNING side is cut since 1.5.x; the already-learned
  cross-sentence rows stay in the store (unidentifiable) — M2 handles the OUTPUT side.
- **The partsOfSpeech(word) store API**: exists (`DictionaryStore.kt`) — the gender/POS source for the
  inflection frames if needed.

Becomes inert with M2 (the paths stop firing; the removal vs. keep decision happens IN the round per the
code's actual shape): the word-end dispatch (`dispatchTier3NextWordRequest`), the next-word parser
(`Tier3NextWordResponseParser` + the echo/loop filters), the next-word merge application
(`applyTier3NextWordOutcome`), the alternatives rollout's next-word usage (the refine keeps it).

## 3. The target behavior (the clarified design, precisely)

### 3.1 The word-end moment (composing empty)
1. The tier-1 bar stands instantly: the learned bigrams/trigrams + the dictionary candidates — no LLM
   decode fires.
2. If the current sentence determines a casus (the document guard's current line carries the anchors —
   the model decides implicitly, we build no casus machine), the LLM receives EXACTLY the delivered
   candidates, one at a time, in the frame: the current line with the candidate spliced in
   ("Das ist das Werk des Teufel").
3. The model completes; the continuation's letter head is the correction ("s" -> "Teufels"); an
   EMPTY head (the continuation starts with a space/punctuation) means the candidate is already in the
   correct form -> the chip stays unchanged ("Jahres" after "des" -> no-op).
4. The corrected chips replace the standing ones progressively, in the candidates' ranking order, with
   each candidate's own latency (~200-300 ms per candidate on the phone, ~100 ms per decode measured).

### 3.2 The compose moment (composing token live)
Unchanged from 1.5.31: the LLM completion is casus-aware by construction (it completes the fragment IN
the sentence), the completion gate drops the unknown echoes, the casus displacement ranks it first, the
dictionary completions follow. (The compose-mode inflection of the dict completions is out of scope v1 —
those completions match the typed prefix; the LLM completion IS the casus-aware member. A call item, §6.)

### 3.3 The sentence start
No bigram suggestions are ever output at a sentence start (the cross-sentence learned rows are
suppressed on the OUTPUT side; the D-651 learning cut already stopped the new rows). The casus of a
sentence's first word is undeterminable -> no inflection fires -> the bar stays honest (empty or
dictionary-only).

## 4. The milestones

### M1 — the desktop inflection verification (NO CODE before this)
The §669 discipline: measure before building. llama-server /completion (greedy, the phone's exact
Q4_K_M file, 4 threads), the frame splices against the current note context:
"Das ist das Werk des Teufel" -> "s ..."? / "des Haus" -> "es ..."? / "des Jahres" -> the empty head
(the no-op)? / "des Kabels" -> the empty head? / "der Kunst" -> ? / the D-651 sentence-start shapes ->
?
The reliability table (per frame: the correction, the no-op, the miss) decides the M3 go and the
mechanic's parameters (the completion cap, the head rule). The Qwen2.5-0.5B candidate (History §677)
can ride the same table if wanted.

**MEASURED (2026-12-14, the §669 discipline honoured — the harness: `scratchpad/casus_m1_verify.py`,
the TSVs `scratchpad/casus_m1_qwen3*.tsv`; llama-server /completion, greedy, the phone's exact
Q4_K_M file, 4 threads, n_ctx 512, no trailing space (the Ġ rule); 56 frames over four passes).**
The frame: the current line + " " + the candidate, the greedy continuation's leading letter run is
the head (empty head = the no-op).

**The reliability table (the verdict rows):**
- **The no-op class: 24/24 CLEAN.** Every already-correct form read as the empty head — "des
  Jahres/Kabels/Professors/Teufels/Hauses/Geldes/Buches/Autos/Klavieres/Staats/Wortes/Kabels",
  "der Kunst/der Leute/der Sonne/der Kühe", "den Teufel", "dem Teufel", "dem Mann", "mit den
  Kindern", "am Dienstag", "das Buch". ZERO false fires: the mechanic never touches a correct
  chip. This is the mechanic's safety property.
- **The correction class: 8/31 real casus (26%).** The fired heads are exactly the plan's shape —
  Kind->es, Tod->es, Kabel->s, Geld->es, Buch->es, Land->es, Wort->es, Mond->es: the monosyllabic
  -es/-s genitive class fires reliably, each with its control no-op twin reading clean.
- **The compound-completion class: 10/31 (32%).** Given a bare noun after "des", the model often
  completes a COMPOUND instead of appending the casus ending: Reißverschluss->"brett",
  Tag->"esschirms", Vater->"lands", Staat->"ssystems", Erfolg->"swerts", Garten->"baus",
  Kaffee->"bieres", Bürger->"lichen", Wein->"bieres", Lehrer->"lehrers". Every such head is >= 4
  letters.
- **The no-fire class: 13/31 (42%).** The model ACCEPTS the candidate: the zero-s-genitive
  masculines ("des Teufel" x3 carriers, "des Haus" x2, "des Auto", "des Klavier", "des Drucker",
  "des Nachbar", "des Junge"), the dative plural ("mit den Kinder" — no "n"), "des Leben",
  "des Wissen". The user's HEADLINE example ("des Teufel" -> "Teufels") belongs to this class:
  the model continues with a relative clause (", der sich in der Nacht...") instead of the -s.
  The chip stays as delivered — honest no-change, never a break.
- **The over-inflected probe** ("dem Mannes"): the model went compound ("Manneshaus") — dies by
  the head cap -> the chip stays. The head rule is append-only: a wrongly-overinflected candidate
  is not correctable in v1. Documented limitation.
- **The D-651 sentence-start shapes**: arbitrary continuations ("Teufel" -> "! Ich hatte so viel
  zu tun..." / the bare "Teufel" -> an ENGLISH "'s disease is caused by...") — the model does
  something arbitrary at a sentence start. The §3.3 no-inflection gate is confirmed necessary.
- **Timing**: ~140-170 ms per frame on the desktop (prefill + 1-2 decode tokens); the phone
  projection stays the plan's ~200-300 ms per candidate (1 decode + the head).

**The mechanic parameters DECIDED by the table:**
1. **The head rule stands**: the continuation's leading letter run; an EMPTY head (space/
   punctuation) = the no-op, the chip stays.
2. **The head cap: 3 letters.** All German casus endings fit (-s, -es, -n, -en, -e, -er, -ern);
   every compound-completion head starts at 4 ("baus" is the shortest) — the cap kills the whole
   compound class (10/10) and keeps every real correction (8/8 heads are 1-2 letters).
3. **The completion cap**: 1-2 tokens in every fired frame — WORD_COMPLETION_TOKEN_CAP=4 applies
   unchanged.
4. **The corrected word's gate** rides the M3 round's open calls: whether candidate+head must pass
   the completion gate (the dict does own some declined forms — the §675 türkischen/kaufmännischen
   precedent — but the Teufels/Todes class may not be dict-known; a too-strict gate starves the
   mechanic).

**The M3 go verdict: QUALIFIED GO.** The mechanic is SAFE (24/24 no-ops clean, zero broken chips,
the compound class dies by the cap) and it corrects a real class (the -s/-es genitive, the exact
class the round-7 device log reported: Tod/Teil/Tag as base forms in genitive slots). The honest
reach: ~26% of wrong-form frames fire; the headline "Teufel->Teufels" class does NOT (the model
accepts the zero-s genitive it has read often enough). The user decides on this reach before the
M3 code lands; M2 (the drop + the suppression) is decided and proceeds regardless.

### M2 — the next-word drop + the sentence-start suppression
- `dispatchTier3NextWordRequest` short-circuits (the gates/log lines document the drop — the word-end
  bar is pure tier-1; nothing async fires).
- The sentence-start bigram OUTPUT suppression: the suggestion query at a sentence start (the D-651
  cleared chain) returns no bigram rows (the legacy cross-sentence rows never surface); the learning
  side is already cut (D-651) — verify both on the device.
- The inert machinery: remove or keep per the code's actual shape (the round decides; the diagnostics
  and the pins ride along).
- Pins: the word-end bar carries zero LLM words; the sentence start carries zero bigram rows.

### M3 — the inflection engine
- The frame loop over the delivered candidates on the EXISTING provider seam: predict with the spliced
  context (the current line + the candidate), input = the candidate word, the completion parser assembles
  the corrected word (candidate + head). No new provider method needed — the seam already speaks this.
- The progressive application: one corrected chip per round trip, the ranking order, the stale checks
  (the token/caret moved -> the correction dies), the shared decode budget (12 across the loop).
- The diag lines: inflect=[original->corrected] per candidate (or one line per batch).
- Pins: the splice correction, the no-op head, the stale death, the budget death.

### M4 — the amber diff rendering
- The inflection outcome carries the original word + the corrected word; the diff = the common-prefix
  remainder ("Teufel"->"Teufels": "s"; no diff -> not amber; no common prefix / a full replacement ->
  all amber).
- The chip rendering draws the diff span amber (the D-648 semantics extend from "LLM-only word" to
  "LLM-changed portion" — the dict-sourced chip with an LLM-corrected tail is the new class).
- Pins: the diff computation, the render shape.

### M5 — the gate refinement (the prefix clause)
- The completion gate widens: a completion survives when it is dict-known OR the FRAGMENT is a
  dictionary prefix (`unigramsByPrefix(input, 1)` non-empty) — re-opening the completions of
  real-word prefixes ("Künstl" -> "Künstlerin") while the pure-noise fragments ("dmm" — a prefix of
  nothing) stay dead.
- The OOV question (a completion of a word the dictionary does not know at all) stays PARKED with data
  — no signal distinguishes it from the noise today.
- Pins: the prefix-clause survival, the noise death.

### The releases
M2 is the smallest self-contained feature (the drop + the suppression) — its own bump (1.5.32/716).
M3+M4 are the casus engine feature — their own bump (1.5.33/717 or later). M5 rides with whichever
round ships next. Per `rules/version-bump.md`: one bump per completed feature, bump before the build.

## 5. The latency/battery honesty (the user asked explicitly)

- Per inflected candidate: splice decode + 1-2 completion decodes ≈ 200-300 ms on the phone
  (~100 ms per decode measured).
- Progressive: the #1 correction lands ~300 ms after the word end; every further one ~+200-300 ms;
  the full bar of 8 ≈ 1.6-2.4 s of decode time.
- The decode duty at word ends: ~16-24 decodes (8 candidates x 2-3) vs the old free next-words'
  7-12 — MORE decode time, deliberately spent on corrections of real candidates. The user
  acknowledged this explicitly and chose it.
- The base chips are instant and always stand; the corrections are the pauser's reward. The
  fast-typist sees the base chips only — unchanged from tier-1 behavior, and honest.
- The battery-saver pause gates the inflection (the existing framework). The C-06 threshold question
  is open (§6) — the dict-confident case needs the correction the most, so a threshold gate would
  suppress exactly the wanted corrections.

## 6. The open calls (the user decides during the round)

1. **The inflection activation**: fires whenever the sentence determines a casus (my recommendation —
   the dict-confident case needs the correction the most), or gated behind the C-06 threshold? The
   battery-saver pause gates it in both cases. — RESOLVED (2026-12-14, the device rounds 3+4): the
   recommendation STOOD and is now fully implemented - the word-end walk fires at every
   non-sentence-start word end, and the COMPOSE walk dropped its C-06 confidence gate after the
   round-5 log showed the confidence check suppressing exactly the casus-critical "des" pauses
   (17x skip; tier-1 is confident on the completions but the casus of the next word is what tier-1
   cannot answer). The C-06 DISABLED master switch, the setting, the battery-saver pause and the
   field gates bound both walks.
2. **The candidate cap**: all 8 bar candidates progressive (the full correction set), or the top 3-4
   (the latency band halves)? — RESOLVED FOR THE ROUND (M3): the top 4 in ranking order
   (Tier3Inflection.CANDIDATE_CAP) — 4 candidates at ~2-3 decodes each stay inside the plan's
   ~12-decode word-end budget while keeping the round-7 latency band; the user can re-call.
3. **The compose-mode inflection**: out of scope v1 (§3.2) — confirm or pull in. — RESOLVED
   (2026-12-14, the device round 3, the user's "des Teu" report): PULLED IN - the compose-mode
   casus walk fires on a mid-word pause (the 300 ms debounce, the refine's own C-06 gate) and the
   fired, dictionary-owned corrections promote their forms into the leading slots of the TYPING
   bar through the refine's own merge/apply path.
4. **The inert machinery**: remove the dead next-word code or keep it parked (the round decides per the
   actual shape; the unreleased status makes removal cheap — the M5 "gnadenlos" precedent). — RESOLVED
   (M2): REMOVE per the code's actual shape (History §680); the kept pieces each carry their reason
   (the prompt builder = the prime's window shape, the executor = the prime + the inflection loop, the
   confidence getter = the inflection diagnostic, the d641 setting = the inflection's own gate).
5. **`llm-casus-next-word.md`'s fate**: the pivot supersedes its next-word semantics — move to done/ or
   note-and-keep (the user's call; this plan references it as the superseded predecessor). — RESOLVED
   (2026-12-14, the user: "kann ersatzlos entfallen"): the file is REMOVED; the supersession notes
   ride the Spec §52/§53, the Topics D-648 row, and this plan's §7.
6. **The corrected word's gate** (the M1 verdict's rider): does candidate+head pass the completion gate
   (completionKnown)? — RESOLVED FOR THE ROUND (M3): NO dictionary gate on the corrected word — the
   dictionary's base form being wrong in the slot is the mechanic's whole point; the head cap + the
   head rule are the guards, the amber diff makes every correction visible, and the tap-commit is
   deliberate (a completionKnown gate would starve the mechanic: the declined Teufels/Todes class is
   largely not dict entries). The user can re-call on the device data.

## 7. The supersessions and conventions

- **D-654 (Qwen3 Casus Engine)** is assigned to this plan (the Topics row rides the plan-creation
  docs commit). D-652 (Qwen3 Model Transfer) stays the runtime/runtime-transfer topic; this plan
  supersedes D-652's next-word task scope and D-652's §3.8 after-release parking of the casus feature.
- **`llm-casus-next-word.md`** was the superseded predecessor (the casus next-word chips as free
  generations) — this plan replaced its approach with the closed-world inflection. REMOVED
  ersatzlos (the user's call, 2026-12-14: the pivot made it pointless); the supersession notes
  ride the Spec §52/§53 and the Topics D-648 row.
- **D-651** stays the sentence-boundary learning cut; this plan adds the OUTPUT suppression.
- **D-648** stays the amber topic; this plan extends the amber semantics to the diff portion.
- The History record: §670-§678 (the device rounds + this plan's creation round).
- Push fährt immer der Nutzer selber. The F-Droid release recipe is unchanged.
- The books rules apply: every milestone its own bump, docs-only commits carry no bump.

## 8. The fresh-chat reading order

1. This plan.
2. History §670-§678 (the device-round record: the echo, the gate, the redesign, the casus engine
   decisions, the Qwen2.5 measurement).
3. `scratchpad/qwen3-fortsetzung-handoff.md` (the running anchor with the round verdicts).
4. `doc/plan/qwen3-model-transfer.md` (the runtime context: the JNI layer, the persistent cache, the
   guard).
5. `app/src/main/cpp/adaptkey-llm.cpp` + `app/src/main/kotlin/de/froehlichmedia/adaptkey/prediction/`
   (the current mechanics: the alternatives rollout, the guard, the gate, the weight, the parsers).
