# AdaptKey — Plan: Multilingual Typing (D-684)

**Status: OPEN — plan created 2026-12-23 (D-684). The design is agreed with the user in the planning
chat (2026-12-21: the F1–F6 design-question overview presented; 2026-12-23: all recommendations
accepted, plus the user's own learning-toggle call). No code yet. Implementation opens in its own
round(s) — the gap analysis estimates M for the chip-only variant (full candidate fusion would be L;
this plan deliberately builds the M). Amended 2026-12-24 with the user: the feature is no longer
switched by its own picker but by the three-level setting "Fremdsprachige Wörter" (§11), which also
makes the existing cross-language protection switchable. The document changes nothing in `doc/books/AdaptKey-Spec.md`
yet: the addenda listed in §13 land only at implementation (M3).**

Origin: the gap analysis `doc/analysis/feature-gap-vs-mainstream-keyboards.md` (Tier 2, "Multilingual
simultaneous prediction (DE+EN without switching)" — Gboard "multilingual typing", SwiftKey up to 5
languages; effort M–L). AdaptKey today routes strictly ONE active lexicon: A-03
(`doc/books/AdaptKey-Spec.md`, §7) classifies the context per token and `resolveDict()` picks the
store, C-23/D-130 (English Switch + Space-Bar Animation) promotes a sustained foreign run into a real
switch, and the D-106 (Language Architecture (Installable Languages)) protection apparatus — the
cross-language veto (D-157 (due-die Protection in German), D-164 (sue-die Both Ways), the D-176
(Blacklist Seeding Gap) blacklist, the D-587 (Veto Residual: Frequency Threshold) frequency scaling)
and the D-494 (Foreign Words Not Learned) learning shield — deliberately keeps the languages apart.
That protection exists for good reasons; this plan adds multilingual typing WITHOUT touching its rules.
The only new thing it does to the apparatus is to let the user switch it off as a whole (§11, level
"Korrigieren"). WHICH foreign words deserve protection while it is on (the "bite"/"bitte" and
"day"/"das" class) is the subject of the separate plan `foreign-near-miss-words.md` (D-687 (Foreign
Near-Miss Words)); the two plans are independent and may land in either order.

## 0. Kurzfassung

- **Chip-only second language.** Exactly ONE pinned second language (from the installed packs)
  contributes suggestion-bar chips beside the A-03-routed active lexicon. It is NEVER an autocorrect
  target, never a silent correction, never a ranking merge: no cross-scale comparison of the two
  packs' frequency scales ever happens. A chip tap is a deliberate, visible, undoable acceptance.
- **The gate is the token, not the classifier.** Second-language candidates are gated by the typed
  token itself (edit cost ≤ 1, fold-equal dedupe against the visible primary candidates, the pinned
  language's own frequency floor) — deliberately NOT by the A-03 verdict, which stays German in
  exactly the mixed sentences this feature is for (§3).
- **One reserved slot, one badge.** The second-language chip sits in one reserved last-position slot
  with a neutral dimmed tint/badge (the D-657 (Time Completion Chips) bare-chip precedent; amber
  stays LLM-reserved, §52). It outranks the D-682 (Emoji Chips In The Suggestion Bar) emoji chips,
  yields to everything else (clipboard chips, takeovers, the C-03 restplatz discipline).
- **The y/z fold.** German QWERTZ muscle memory swaps y/z when typing English ("zou" for "you") —
  the second-language chip lookup folds the swapped pair at cost ~0 via a generic layout-compat pair
  table (V1 ships exactly one pair: QWERTZ↔QWERTY, y↔z). Safe by construction: chips never commit
  silently, so tolerance here is the mirror of the D-157/D-164 veto, not a hole in it (§6).
- **C-23/D-130 neutrality, layout untouched.** A second-language chip tap neither increments nor
  resets the D-130 sustained-language counter; plain typed foreign words keep counting exactly as
  today. The pin is NOT a switch: D-400 (Layout Pinned to the System Language), D-615
  (Explicit-Switch Layout Follow) and G-01 stay untouched (§7).
- **Learning is reinforcement-only, behind a new toggle (user call, 2026-12-23).** A chip accept
  reinforces within the CHIP language's own store only (frequency/recency, casing confirmation,
  same-language bigrams) — never the active store. The committed chip word is by construction
  already a store entry of its own language, so nothing is ever promoted and no D-494 waiver is even
  needed (§9). The new setting decides whether these writes happen at all; bigram next-word
  soft-follow is read-only and stays (user call: bigrams "machen nichts kaputt") (§10).
- **One three-level setting, default = today's behaviour.** "Fremdsprachige Wörter": Korrigieren (no
  foreign-word protection) / Akzeptieren (today, default) / Vorschlagen (additionally the chips of
  this plan). The second-language picker appears only at "Vorschlagen" (§11). Visibility via the
  badge + one feature tip; NO space-bar change in V1 (§4/§12).
- Size M (2–3 device rounds). Full fusion, multi-pin, pair-symmetric chips and cross-language
  learning are documented non-goals (§15).

## 1. Verified current state (the seams this plan touches)

1. **The A-03 routing** (`AdaptKeyService.kt`, `resolveDict()` ~line 12193 / `selectActiveDictionary()`):
   returns `DictChoice(language, suppressAutocorrect)`. English (and, since D-450-followup, a
   confidently-installed Cyrillic sibling) is routed to WITH autocorrect (`suppressAutocorrect =
   false`); a foreign context the profiles cannot place keeps the active language with autocorrect
   held; English as the ACTIVE language is sticky (early return). **The chips shown under a foreign
   verdict are the ACTIVE language's own completions (D-557's narrowing) — no second-language
   candidates are surfaced anywhere today.** Verified: the feature is a genuinely new surface, not a
   formalisation of an existing one (the planning chat's earlier "the chip path exists partially"
   reading was about the suppressAutocorrect machinery, not about foreign-language chips).
2. **The C-23 counter** (`consecutiveForeignWords`/`consecutiveForeignLanguage`, `trackSustainedLanguageUsage()`
   ~line 7746): counts commits routed to a language other than the active one, promotes at the
   threshold (slider 0–8, default 5, D-398 (C-23: Language-Switch Threshold)). Both fields and the
   promotion are the exact interplay surface for §7.
3. **The D-106 veto** (`knownInOtherLanguage()` ~line 12312, `CommitPlanner.knownElsewhere`,
   `shieldedByOtherLanguageCasing()` — the D-629b casing rule): protects foreign words from being
   corrected away and shapes D-494 learning. The chip pass never consults or weakens it (§3); this
   plan only puts the §11 level in front of it (its rules are D-687's subject, not this plan's).
4. **Per-language stores, all loaded.** `providers`/`stores`/`engines` are maps keyed by `Language`
   over every INSTALLED language (`installStores()`); the pinned language's provider is already in
   memory. The chip pass costs one extra background lookup per suggestion refresh — no store loading,
   no main-thread work (the D-138 (Backspace Jerkiness: Per-Keystroke Lookups) discipline).
5. **The language machinery.** `ActiveLanguageStore` (+ the D-615 explicit bit), `LanguageCycle`
   (G-01), `InstalledLanguagesStore`, `LanguagePackCatalog` (the D-598 rows), `LanguageAbbreviationsLoader`
   (per-language short labels — the badge's source), `Language` (code + endonym). Pack removal falls
   back per D-502 (Language Switch Visible); the pin must follow (§4).
6. **The bar.** `SuggestionBarView` renders TextView chips; the D-682 emoji chips established the
   "append after word chips, C-03 restplatz only, per-kind tint" pattern; D-657 established the dimmed
   per-kind tint language. The chip commit machinery (composing-span `commitText`, D-369
   (Chip Space Does Not Grow) trailing space, the A-07 (Post-Commit Autocorrect Undo)/D-348 revert
   window, D-617 (Post-Round Regression Sweep) hyphen-chain resolution, D-146 (No Double Space on
   Chip Tap)) is the ordinary word-chip path the second-language chip reuses (§5).
7. **Learning channels.** Reinforcement rides `LearnedFrequency`/`LearnedCasingConfirmation`/the
   D-411 (Learned Boost (Log + Recency)) boost within a language's own store; the learned-words
   editor has its own language selector (D-295 (Language Selector Default)), so chip-language
   reinforcements land in their own visible, editable list — the flooding concern cannot hit the
   active language's learned list by construction (§9).

## 2. Agreed decisions (planning chat 2026-12-21/23)

| # | Call | Decision |
|---|---|---|
| 1 | Architecture (F1) | **Chip-only.** No fusion, no context-gated second-language autocorrect: the active lexicon stays the only autocorrect authority. |
| 2 | Selection (F3) | **Exactly one pinned second language** from the installed packs; chips only at the level "Vorschlagen" (row 11). |
| 3 | Bar policy (F2) | **One reserved, marked slot**; gate = edit cost ≤ 1 + dedupe + own-scale frequency floor. |
| 4 | Layout compat (F2) | **y/z fold for DE↔EN in V1** via a generic per-pair table, chip lookup only. |
| 5 | C-23 (F4) | **Chips are counter-neutral** (no increment, no reset); the D-130 machinery otherwise unchanged. |
| 6 | Layout (F5) | **The pin is not a switch** — D-400/D-615/G-01 untouched. |
| 7 | Learning (F6) | Into the chip's own language store only; **new user toggle** for whether learning happens at all (2026-12-23 call; default on — the agent's call, flagged for review); never the active store. |
| 8 | Bigram (F6) | **Read-only soft-follow**, one word, bundled rows only; no cross-language learned bigrams (user call: they "machen nichts kaputt"). |
| 9 | Visibility (F3) | Badge + one feature tip; no space-bar change in V1. |
| 10 | Rollout | Strings × 32 locales; one Languages-section catalog entry; spec addenda at implementation. |
| 11 | Activation (2026-12-24) | **One three-level setting** "Fremdsprachige Wörter": Korrigieren / Akzeptieren (default, today's behaviour) / Vorschlagen. Replaces the picker's own "Aus" entry as the switch. |

## 3. The chip-only architecture (F1)

- The suggestion pipeline gains ONE parallel candidate pass: on every suggestion refresh, the pinned
  language's provider is asked for candidates against the current composing token, exactly like the
  ordinary pass — but its output never reaches the correction machinery. `finalizeAndCommit()`,
  `bestCorrectionFor()`, the veto, the shields and the A-07 revert all keep reading the ACTIVE
  language's provider only. The second language exists in exactly two places: the reserved bar slot
  and (§10) the next-word soft-follow read.
- **Why not fusion** (the L variant): each pack is register-calibrated on its own corpus (D-585
  (Register Calibration Procedure)) and carries its own quality tier (D-597 (Pack Quality Ledger),
  D-600 (Core Measure Calibration (Basis Notice))); a merged ranking needs a cross-scale
  normalisation that is a calibration project of its own, and until then the "louder" pack wins
  systematically. Worse, a fused lexicon re-opens the exact failure class the D-106 apparatus was
  built against (the D-157 "due"→"die", D-164 "sue"↔"die" history). Chip-only keeps every silent
  path single-lexicon BY CONSTRUCTION.
- **Why not context-gated** (the F1-C variant): letting the A-03 verdict decide when the second
  lexicon may autocorrect makes misclassifications the author of silent miscorrections — the precise
  damage the architecture exists to prevent — and duplicates A-03's own job.
- **Why the gate is the token, not the classifier:** in a mixed sentence ("Hast du the paper
  gelesen?") the trigram context classifies German — a verdict-gated chip pass would starve exactly
  the case the feature exists for. D-557 already established the principle: chips are display-only
  and "must be unimpressed" by the verdict. The A-03 routing itself is untouched: a confidently
  English context still routes tokens to English WITH autocorrect as today (per-token), and the
  D-130 promotion still follows sustained plain-English typing (§7). The chips fill the gap the
  classifier cannot route, nothing else.

## 4. The pinned second language (F3)

- One setting: the second language, chosen from the installed packs (the picker lists endonyms like
  the language-pack rows, D-598; the currently active language appears too — selecting it simply
  yields no chips, documented, no dynamic exclusion). The picker has no "Aus" entry: the level
  "Vorschlagen" (§11) is the switch, and every gate in §5/§11 reads the same policy object.
- The chip source is the pinned language **whenever it differs from the currently active language**.
  When the pin equals the active language (after a D-130 promotion or an explicit G-01 switch INTO
  the pinned language), the feature contributes nothing — the ordinary active-lexicon machinery
  already covers that state. The symmetric counterpart (chips from the non-pinned side while the
  pinned language is active) is a documented V2 candidate (§15).
- If the pinned language's pack is removed, the pin goes dormant (no chips, no behavior change) and
  the setting row reflects the unavailability; re-installing re-arms it. No auto-unpin — the user's
  choice survives a temporary removal, mirroring how settings survive everywhere else.
- V1 deliberately ships one pin (the M/M boundary): the reserved-slot policy, the gate and the
  settings stay trivially predictable; Gboard's any-number model is a non-goal (§15).

## 5. Bar policy: the reserved slot, the gate, the badge (F2)

- **One reserved slot**, after every ordinary chip (lowest word-chip priority): only in the C-03
  restplatz discipline of D-682 — suppressed at a full bar, never slot 1, never displacing a primary
  candidate. Precedence line: primary candidates > second-language chip > D-682 emoji chips >
  takeover chips win outright. Real word content outranks emoji; the device round A verifies the
  bar stays calm (the gate constants live in the policy class and are tunable there).
- **The gate** (all must hold; owned by a pure policy class, JVM-tested):
  - the level is "Vorschlagen" (§11);
  - the pinned language is installed and differs from the active language (§4);
  - the composing token is letter-bearing and at least 2 characters;
  - the best second-language candidate's edit cost against the typed token is ≤ 1 (the D-205
    (Correction-Fuzzy Design Talk)/D-227 (Non-Noun Cost-1 Rule) cost scale — no cost-2 reach);
  - fold-equal dedupe: a candidate the active lexicon already surfaces (the "die"-class overlap,
    cf. the D-569 (DE–EN Overlap Sweep) whitelist) is suppressed — the primary bar already shows it;
  - the candidate clears the pinned language's OWN bundled frequency floor (its own scale; the
    concrete floor value is tuned at device round A from the same measurement discipline as the
    D-587 veto bar);
  - no pending autocorrect replacement and no armed takeover (the ordinary bar states win).
- **Commit semantics — the ordinary word-chip path verbatim:** the tap replaces the composing span
  with one `commitText` (the D-682 shape), trailing space per D-369, the A-07/D-348 revert window
  arms as for any chip, D-617 chain resolution applies, D-146/D-655 machinery untouched. The ONLY
  difference to an ordinary chip tap is the language of the committed word — and the write-routing
  of §9.
- **The badge:** a neutral dimmed tint plus the language's short label from `LanguageAbbreviationsLoader`
  (the D-003 (Space Bar Shows the Language) label source) — visually the D-657 dimmed-chip family,
  deliberately NOT amber (§52 reserves amber for LLM origin). The a11y surface joins automatically
  via `talkback-keyboard-announcements.md` (D-683); coordination on the accessible suffix happens at
  implementation.

## 6. The y/z layout-compatibility fold (F2)

- On QWERTZ, typing English from German muscle memory systematically swaps y↔z ("zou" for "you",
  "whz" for "why") — and y is frequent in English, so the EN chips would be measurably starved
  without a fold (many candidates land at cost 2, outside the §5 gate).
- Mechanism: a generic **layout-compat pair table** — per layout pair, a set of key-swap folds —
  consulted ONLY by the second-language chip lookup (and §10's soft-follow candidate check): a
  swapped-letter substitution costs ~0 instead of 1. V1 ships exactly one pair, QWERTZ↔QWERTY (y↔z);
  the table is data-shaped so future pairs (AZERTY neighbors) are rows, not code — the D-144
  (Umlaut Unfold + Popup Dedup)/D-387 (Umlaut Unfold for Other Languages) variants-stack precedent
  of data-driven letter folds.
- Safety: the fold widens a CHIP search, never a correction search — a folded candidate can only
  ever become a visible, deliberate tap. The active language's own dictionary lookups never see the
  table.

## 7. C-23/D-130 neutrality (F4) and layout (F5)

- **Counter neutrality.** A second-language chip tap neither increments nor resets
  `consecutiveForeignWords` — the counter measures tokens the A-03 routing moved away from the
  active language, and a deliberately accepted pinned-language word is not that. Implementation
  seam: the chip commit path must not feed `trackSustainedLanguageUsage()` for this Kind (verified
  at implementation whether the ordinary chip path already bypasses it; if it does, the new Kind
  inherits the bypass; if not, the bypass is scoped to the new Kind).
- **Everything else stands.** Plain typed foreign words keep counting; the D-130 promotion, the
  space-bar cross-fade/animation, the C-23 slider semantics (0 = off) and the D-450-followup
  generalisation are untouched. A sustained plain-English phase still promotes exactly as today —
  and from then on the pinned language equals the active one, so the feature goes quiet (§4) rather
  than fighting the promotion.
- **Layout.** The pin is not a switch: the active layout keeps following D-400/D-615 exactly (the
  G-01 explicit swipe takes its layout along, automatic switches keep the pin). No layout change,
  no touch-model impact, no glide recalibration — the T-03 zones are fractions of the unchanged
  geometry.

## 8. Field modes and suppression cascade (§11 of the chat overview)

Second-language chips are suppressed in: password fields (D-650 (Password Field Hygiene)), the
verbatim field classes (login/URL/email and the D-293/D-303 own-package NO_SUGGESTIONS concept),
while a bar takeover is armed, and at every level other than "Vorschlagen" (§11). In D-669 (Incognito Flag
Compliance + Manual Incognito Toggle)-effective fields the chips STAY (the bundled-data stance of
D-657/D-682: generic language data, not personal content) — but every learning write is skipped
there (§9), mirroring D-682's favorites-write skip.

## 9. Learning: channels, routing, the new toggle (F6)

- **What a chip tap can and cannot do.** A chip candidate is by construction a store entry of the
  pinned language (bundled or learned) — a chip tap never promotes a NEW word anywhere. The chat's
  original "D-494 waiver for chip taps" framing dissolves under verification: the D-494 shield gates
  learned-promotion into the ACTIVE store (with the D-629b casing rule), and the chip path performs
  no promotion at all. Nothing to waive; the shield stands byte-identical for plain typing.
- **The reinforcement channels** (each routed to the CHIP language's own store, never the active
  one): frequency/recency reinforcement of a learned entry (the D-411 boost's feed), casing
  confirmation for the committed surface (the W-04 (Case-Sensitive Override of a Bundled Word's Own
  Casing)-adjacent machinery), and same-language bigram reinforcement when the previous committed
  word belongs to the same language (chip-accepted or A-03-routed).
- **The new toggle (user call, 2026-12-23).** `d684_multilingual_learning` (C-numbered at
  implementation), default ON (agent's call, flagged for review: the feature itself is opt-in, the
  writes are scoped to the chip's own language store and cannot flood the active language's learned
  list by construction — the user's flooding concern is structurally impossible; the toggle exists
  for users who want zero writes. Flipping the default to OFF is a one-line change if preferred).
  With the toggle OFF: a chip tap is a pure verbatim commit — no write of any kind.
- **Incognito:** chips stay (§8), all three reinforcement channels skipped while a D-669-effective
  field is focused (the persistent-write side of the D-669 split).
- The learned-words editor needs no change: D-295's language selector already shows each language's
  own learned list, so chip-language reinforcements are visible and unlearnable in their own view.

## 10. Bigram: the read-only soft-follow (F6)

- After a commit that belongs to the pinned language (accepted via chip or A-03-routed), the S-07
  (Next-Word Prediction) pass consults the pinned language's **bundled** `bigram.tsv` for the
  immediate next word and offers it in the same reserved slot; when no row exists, the ordinary
  active-lexicon next-word takes over unchanged.
- Read-only: bundled rows only, never a learned cross-language row, nothing written across the
  language boundary ever (user call). The D-503 (n-gram-Pinning) function-word rules and the D-643
  (Next-Word Stock Casing Repair) bundled-casing resolution apply unchanged within the pinned
  language's own rows.

## 11. Settings

- Location: the Languages section of the Einrichten shell (placement at implementation under
  `try-it-out-field.md`/`onboarding-wizard.md`'s accordion discipline).
- `d684_foreign_words`: the three-level setting **"Fremdsprachige Wörter"** (user-agreed 2026-12-24;
  the German labels are the agreed wording, the English ones are proposals: "Foreign words" -
  Correct / Accept / Suggest). Each value says what happens to a foreign word:

  | Level | Protection of typed foreign words | Automatic English routing / switch | Second-language chips |
  |---|---|---|---|
  | **Korrigieren** | off | off | off |
  | **Akzeptieren** (default) | as today | as today | off |
  | **Vorschlagen** | as today | as today | on (§3-§10) |

  - **Korrigieren** is for users who only ever type one language: no foreign dictionary blocks a
    correction any more. The D-106 veto answers "not known elsewhere", the A-03 routing stays on the
    active language with autocorrect on, and the C-23/D-130 promotion never fires. The C-23 slider
    keeps its stored value but is greyed out at this level. An explicit language change (G-01) works
    unchanged. An A-07 undo remains the way to keep a single foreign word.
  - **Learning at "Korrigieren"** (accepted by the user, 2026-12-24): the D-494 shield is off too, so a
    foreign word the user insists on is learned like any other unknown word. Otherwise it could be
    neither protected nor taught.
  - **Akzeptieren** must be byte-identical to today's behaviour; an update changes nothing for
    existing users. No migration is needed, because an unset key reads as this default.
  - **Vorschlagen** promises suggestions, not full multilingual typing, which matches the chip-only
    architecture (§3).
  - To verify at implementation: whether the D-450-followup Cyrillic sibling routing follows the
    level as well, or stays on because it chooses a script sibling rather than a foreign word.
- `d684_multilingual_second`: the second-language picker (installed languages, endonym labels),
  visible only at "Vorschlagen". Preselection (accepted by the user, 2026-12-24): English when it is
  not the active language, otherwise the first other installed language. With no other language
  installed the level stays selectable and the row points to the language packs.
- `d684_multilingual_learning`: the toggle, visible only at "Vorschlagen"; the summary
  states the honest scope (reinforces within the second language's own list; never the active
  language's).
- All three keys ride the ordinary Y-01 (Export / Import) settings export like every preference; no new
  store, no backup schema change.

## 12. Strings, tip, catalog

- ~12 new strings (the level setting's title + three values + one summary per value, picker title,
  toggle title + summary, tip chip text, the badge's accessible suffix if D-683 coordination wants one) — all × 32 locale files via
  the D-628 (Rollout Strings (32 Languages)) CRLF-preserving script; `UiLocaleConsistencyTest`
  chases them.
- One feature tip on the D-619 (Tip Clipboard-Chips) channel, armed at the FIRST second-language
  chip display (the D-622 (Tip Language Switch) precedent: the demonstration is the lesson; the
  D-642 (Tip Space Update Shortcut) display discipline — the tip lands on a later refresh, self-heals).
- One new catalog entry in the Languages section (the D-661 (Feature Overview Categories) set);
  wording at implementation.

## 13. Spec addenda (written at M3, not before)

- §7 A-03: an addendum naming the chip pass and the §11 level — what they add, that the
  routing/suppression semantics are untouched at "Akzeptieren"/"Vorschlagen" and off at "Korrigieren", and that the gate is the token, not the verdict (§3).
- One new numbered section "Multilingual Typing (D-684)" carrying the feature contract (the reserved
  slot, the gate, the fold, the C-23 neutrality, the learning toggle, the soft-follow) — the exact
  section number taken at implementation (parallel sessions add sections concurrently).
- §13/W-01: the chip-learning routing note (reinforcement-only, chip's own store, the toggle, the
  D-669 write skip).
- §20: the three new setting rows, C-numbered at implementation.

## 14. Milestones

- **M1 — policy + chip pass (code, JVM-tested):** the pure policy class (§5 gate table), the
  three-level setting with its gate in front of veto/routing/promotion (§11), the second-language
  candidate pass, reserved-slot rendering + badge, the y/z compat table, settings
  keys, C-23 counter neutrality. Tests: policy gates, gate/dedupe/floor, fold, counter neutrality,
  the level matrix of §11 ("Akzeptieren" byte-identical, "Korrigieren" corrects "bite"-class tokens as
  if no other pack existed), a Robolectric chip-render test. **Device round A:** mixed DE+EN sentences (chips appear where the
  classifier stays German, correctly absent elsewhere), no silent corrections ever (the D-157/D-164
  veto cases re-run), bar calm beside emoji/clipboard chips, glide-typed tokens produce chips too
  (the pass runs on the composing token regardless of entry mode — verify item).
- **M2 — learning + soft-follow (code):** the toggle, the three reinforcement channels routed to the
  chip store, the D-669 write skip, same-language bigram reinforcement, the S-07 soft-follow.
  **Device round B:** toggle off = zero writes, D-295's editor shows reinforcements in the right
  language, next-word follow works and stays read-only, incognito field behavior.
- **M3 — rollout + docs:** tip, catalog entry, strings × 32, the §13 spec addenda. **Device round C:
  regression sweep** — German autocorrect quality unchanged (the dictionary-quality suite), C-23
  promotion end-to-end, G-01/D-615 layout switches, pack-removal dormancy, fresh-install defaults.

## 15. Out of scope (deliberate, documented)

- **Full candidate fusion / any cross-scale ranking merge** — the L variant; re-opens the D-106
  failure class and needs per-pack scale normalisation (§3).
- **More than one pinned language** (Gboard's any-number model; SwiftKey caps at 5) — V2 candidate.
- **Pair-symmetric chips** (the non-pinned side contributing while the pinned language is active) —
  V2 candidate (§4).
- **Any second-language autocorrect**, however gated — the defining non-goal (F1-C rejected).
- **Cross-language learned bigrams / any learned write across the language boundary** (§10).
- **A space-bar indicator ("DE·EN")** — V2 candidate; the badge + tip carry visibility in V1 (§5/§12).
- **Layout-compat pairs beyond QWERTZ↔QWERTY** — the table is generic, the data ships per pair on
  demand (§6).
- **Verdict-gated chip visibility** (A-03's foreign verdict as a chip gate) — rejected, starves the
  mixed-sentence case (§3).
