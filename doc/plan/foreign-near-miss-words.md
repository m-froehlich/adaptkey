# AdaptKey — Plan: Foreign Near-Miss Words (D-687)

**Status: OPEN — plan created 2026-12-24 (D-687), direction agreed with the user in the planning chat
of the same day. No code yet. BLOCKED by a prerequisite: the "ich"/"och" fix (§2) must land first.**

Origin: the user typed "bitte", the second "t" did not register, and "bite" stayed uncorrected because it
is an English word. "day" for "das" is the same class. The user wants English words in German text to
survive in general, but not these near-misses: here a slip in the German word is far more likely than a
deliberate English word.

## 0. Kurzfassung

- A foreign word that is one slip away from a common word of the active language (a **near-miss word**)
  no longer blocks autocorrect by itself. All other foreign words stay protected as today.
- **Missing double consonant** ("bite" → "bitte"): the block is lifted, and the doubled candidate moves up
  in the correction ranking. Without the second part "bite" would still not be corrected (§1.3).
- **Neighbouring key** ("day" → "das"): the block is lifted only with evidence, because frequency alone
  cannot tell "day"/"das" from "sort"/"dort" (§1.4). Without evidence there is only a chip.
- **English context keeps the protection:** after a clearly English word ("good day") the near-miss word
  stays.
- The hand-written exceptions "due" and "sue" are removed and covered by this mechanism; "aks" stays on the
  shipped blacklist (§4).

## 1. Verified current state

1. **The veto.** `CommitPlanner.knownElsewhere()` protects a token as soon as any other installed language
   knows it with a frequency of at least `CorrectionConfidence.VETO_FOREIGN_FREQUENCY` (50, D-587 (Veto
   Residual: Frequency Threshold)). "bite" has 114, "day" 11,920. The verdict feeds
   `suppressAutocorrect`, which holds back edit-distance, raw-coordinate and split corrections alike.
2. **The hand-written waiver.** `GermanRules.BUNDLED_CONFUSABLES_BLACKLIST` contains "due", "sue", "ddr",
   "aks", "alge", "maa", "beete". It is seeded into the German store as `BlacklistCategory.BUNDLED` on
   every `installStores()`; a blacklisted token waives the veto.
3. **Lifting the veto alone does not fix "bite".** `bestCorrection()` ranks by edit cost first. A missing
   letter costs 2 (`INDEL_COST`), a neighbouring key 1, so "Bote" (i/o, frequency 62, noun) beats "Bitte"
   (15,000). "Bote" then scores about 0.54 and misses every auto-apply threshold, so nothing is corrected.
   Derived from the code and the dictionary, not yet reproduced in a test. The suggestion bar already
   handles this class through D-453 (Double-Consonant Unfold); the commit path does not.
4. **Size of the class.** Rough count over the bundled dictionaries (2026-12-24, simplified key adjacency,
   English frequency >= 50, word unknown in German, German target >= 300):

   | Class | Pairs | Examples (English / German frequency) |
   |---|---|---|
   | missing double consonant | 12 | bite 114 / Bitte 15,000; hate 501 / hatte 28,290; kan 87 / kann 30,555; program 4,561 / Programm 2,411 |
   | neighbouring key | 382 | day 11,920 / das 250,637; word 6,053 / wird 82,883; sort 721 / dort 13,499; fork 177 / Form 10,141; inline 84 / Online 1,108 |

   The frequency ratio does not separate the second class: day/das is 21, sort/dort 19, word/wird 14, but
   fork/Form 57 and junk/Juni 127. "word" is moreover the very example the D-106 veto was built for.
5. **English context is already half covered.** When A-03 classifies the context as English,
   `resolveDict()` routes the token to the English dictionary, where "bite" is simply a known word. The gap
   is the stretch before the classifier is sure.

## 2. Prerequisite: the "ich"/"och" fix

**This plan must not be implemented before the wrong correction "ich" → "och" is fixed.** §3.2 uses the tap
position as evidence, and exactly that evidence is currently unreliable:

- `resolveKey()` scores a tap with narrow per-direction offset caps. `rawCoordinateCorrection()` (D-039
  (Raw-Coordinate Per-Character Correction)) scores the same tap again through `charKeyGeometry()`, which
  does not carry these caps, so the default of 0.5 applies. The second score can therefore prefer another
  key than the one that was typed, although nothing new is known.
- With `gap >= 0` the result is returned before the known-word protection is checked.

Status 2026-12-24: cause analysed in a side session, a fix is drafted as a patch but neither applied,
compiled nor tested, and it awaits the user's go. It runs as a follow-up to D-039, not under this number.
What this plan needs from it: the evidence in §3.2 and the original key resolution must use the same
candidates and caps.

## 3. The mechanism

A pure policy class, JVM-testable, decides for a token the veto would protect. It answers one of three:
**protect** (as today), **chip only**, **correct**. It only ever weakens the veto; the ordinary correction
chain with its confidence thresholds, prefix caps and the A-07 undo still decides what happens afterwards.

A token is a near-miss word when a sufficiently frequent word of the active language (start value 300) is
exactly one missing double consonant or one neighbouring-key substitution away. This is computed from the
loaded dictionaries, not kept as a list, so it also covers installed language packs.

### 3.1 Missing double consonant

- Verdict: **correct**.
- Eligible letters: the existing `DOUBLING_ELIGIBLE_CONSONANTS`; vowels never.
- Ranking: the doubled candidate must compete at the cost of a neighbouring key instead of a plain
  insertion, so that frequency decides between "Bitte" and "Bote". This applies to near-miss tokens only;
  whether it should apply to every unknown token is a separate question and not part of this plan.
- At the cautious aggressiveness level (threshold 0.90) the changed cost also decides whether the correction
  is silent. To be settled with tests: a missing double consonant should behave like a neighbouring key.

### 3.2 Neighbouring key

- Verdict **correct** when at least one of these holds, otherwise **chip only**:
  - **Tap evidence:** the tap on the differing letter lay close to the border of the other key, measured
    with the same candidates and caps as the key resolution (§2).
  - **Extreme frequency ratio:** the target is overwhelmingly more frequent. Start value 75, because
    due/die sits at 76 and must keep working (§4). About 36 pairs reach it in the rough count; that list is
    reviewed by hand before the value is fixed. The two frequency scales are not calibrated against each
    other, so this path stays deliberately narrow.
- Without tap data (glide typing, edits after a cursor move) only the ratio path is available.
- The previous word may later serve as further evidence (bigrams); not in the first version.

### 3.3 English context keeps the protection

- If the last telling word of the same sentence is **clearly foreign**, the verdict is always **protect**.
  Clearly foreign: known in the other language with at least the veto frequency, unknown in the active
  language, and left unchanged in the text. Examples: "good day", "love bite".
- "Good" and "love" are near-miss words themselves (Gold, Live). They still count once they were left
  standing, because then nothing spoke for a slip.
- Words known in both languages say nothing and are skipped, looking back at most four words: in "have a
  nice day" the word "nice" is neutral (the German dictionary has it with 2,500), "have" decides.
- Known limit: "nice day" on its own gives no signal. A cleanly typed "day" still survives there, because
  §3.2 demands tap evidence at its ratio; "bite" would be corrected.
- Punctuation that ends a sentence, a field change or a cursor jump clears this memory.
- One such word is enough. The A-03 routing and the C-23/D-130 (English Switch + Space-Bar Animation) counter
  stay unchanged and take over in longer English passages.

### 3.4 What always protects

- A confirmed undo (A-07): the word stays as typed.
- A word the user has learned in the active language: it is a known word there, not a foreign one.
- Tokens in capitals (acronyms), as today.

### 3.5 Learning stays shielded

`knownInOtherLanguage()` serves two purposes today: it blocks corrections and it keeps foreign words out of
the learned words (D-494 (Foreign Words Not Learned)). The new verdict applies **to corrections only**.
Otherwise "day" would become a learned German word after being typed twice and would be protected for good.
The two questions therefore need two separate answers in the code.

## 4. Removing the hand-written exceptions (user request)

"due" and "sue" leave `BUNDLED_CONFUSABLES_BLACKLIST`:

| Word | English frequency | How it is covered afterwards |
|---|---|---|
| due → die | 11,775 | near-miss word, ratio 76, just above the start value |
| sue → sie | 189 | near-miss word, ratio about 435; "Sue" also exists in German (22), so the ordinary known-word override applies as well |

- **"aks" stays on the shipped blacklist (user decision, 2026-12-24).** It is a different class: not a foreign
  word that happens to collide, but the user's frequent slip for "als", which must always be corrected away.
  The veto no longer needs the entry since D-587 (English frequency 18, below 50), but the blacklist also
  keeps a repeatedly typed "aks" from being learned and thereby protected.
- **They must not get worse.** Both are corrected in German without tap evidence today. Tests pin this
  before the entries are removed.
- **"ddr", "alge", "maa", "beete" stay.** These are German words blocked for other reasons, not foreign ones.
  The English list in `EnglishRules` is also out of scope.
- **Existing installations:** the seed only ever adds rows. Removing a word from the list leaves its row in
  the database, so the two rows must be deleted once, and only where category and origin show the bundled
  seed. An entry the user made is kept.
- **Side effects to check:** the blacklist also keeps a word out of the suggestions and out of learning.
  After the removal "Sue" may appear as a suggestion again, and a previously learned "due" or "sue" could
  come back to life.

## 5. Relation to `multilingual-typing.md`

- D-684 (Multilingual Typing (DE+EN)) brings the setting "Fremdsprachige Wörter". This plan adds **no
  setting of its own**.
- At "Akzeptieren" and "Vorschlagen" the near-miss rule applies. At "Korrigieren" there is no protection
  that could be lifted, so it has no effect.
- The plans are independent. If this one lands first, it changes the default behaviour directly.

## 6. Scope of the first version

- Active language German; the other language is any installed one.
- The policy is written language-neutrally and switched on per language through `LanguageRules`, because the
  double-consonant rule and the frequency bars were only checked for German.

## 7. Diagnostics

The commit log line gets the verdict and its reason, for example
`nearMiss: typed=day target=das kind=ADJACENT verdict=CORRECT reason=TAP`. Without it a wrong decision on the
device cannot be explained afterwards.

## 8. Milestones

- **M0 — prerequisite:** the "ich"/"och" fix is applied, tested and device-confirmed (§2).
- **M1 — measure:** regenerate the pair lists with the real key adjacency and cost functions, review the
  ratio list by hand, fix the start values.
- **M2 — double consonants and context:** §3.1, §3.3, §3.4, §3.5, §7. Device round A: "bite", "hate", "kan" in
  German; the same words after an English word; undo.
- **M3 — neighbouring keys:** §3.2 and §4 including the one-time row removal. Device round B: "day"/"das" with
  sloppy and with clean taps; "Word", "fork", "inline" and "sort" typed cleanly must stay.
- **M4 — docs:** spec, progress, history.

Tests that must exist in every milestone: the existing `veto_en` cases of `GermanChatEvaluationTest` stay
green, "due"/"sue" and the still blacklisted "aks" are corrected as before, and foreign words without a near-miss neighbour behave exactly
as before.

## 9. Open points

- The start values 300 and 75 (M1).
- How close to the border counts as tap evidence (M1, then device round B).
- Whether a chip-only verdict shows the German word in the first slot.

## 10. Out of scope

- Detecting smeared double taps in the touch data: recorded in `backlog.md`.
- Any change to the A-03 classifier or the C-23 threshold.
- Correcting German typos towards foreign words.
