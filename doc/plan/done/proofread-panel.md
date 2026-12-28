# AdaptKey — Plan: the Proofread Panel ("Korrekturlesen") — whole-field offline proofreading by comparing alternatives with the mini-LLM (D-673)

**Status: DONE — closed by the user on 2026-12-27. Plan created 2026-12-22 (D-673), technique revised 2026-12-24. The panel is in the app since 1.6.15,
learning (§5.1) since 1.6.16, more kinds of errors and English since 1.6.17, the catalog entry since 1.6.18, 26 of the 32 languages since 1.6.19 (§8.5),
a more thorough check and Bosnian since 1.6.22 (§8.6). The user
confirmed 1.6.16 and 1.6.17 on the phone; the further languages were measured on the desktop only. Serbian, Azerbaijani, Estonian, Uzbek and Swahili miss
the gate and stay locked (the user's decision). What was left open is listed in §12.**

Origin: the 2026-12-21 gap-analysis row "Rewrite/proofread selected text via the mini-LLM"
(`doc/analysis/feature-gap-vs-mainstream-keyboards.md`), evolved over two planning chat rounds. The bar-level
micro-rewrite (selection popup, action chips, register variants) was dropped on the user's call. The real use
case is a whole text (an email, a letter), and the right vessel is a full-surface review panel: "Das Feature
wird man vermutlich nicht nutzen, um eine kurze Chat-Nachricht probelesen zu lassen, sondern eher einen ganzen
Text."

**What the 2026-12-24 revision changed:** the LLM no longer WRITES a corrected sentence (few-shot generation
plus diff). The app supplies the alternatives and the LLM only SCORES which sentence variant fits best. And
because that still raises false alarms, corrections are no longer accepted by default. The measurements behind
both changes are in §8.

---

## 0. Summary

- **One button, one panel.** An Extra-Row button (an icon, no string) opens a full-surface review panel. The
  editor field is neither visible nor reachable while the panel stands.
- **Whole field in, sentence by sentence checked.** For each word the app generates a closed set of
  alternatives (confusion sets, word family, casing, neighbours of unknown words). The LLM compares the
  log-probabilities of the sentence variants. It can choose wrongly, but it cannot invent text.
- **What the panel shows is what gets applied.** The text stands there corrected, every correction amber, the original struck through in front of
  it (a setting, on by default). The user rejects what is wrong and applies the rest with one button. Narrow decisions are not shown at all:
  missing an error is better than doubting correct text.
- **Findings appear while the run continues** and are usable at once. A determinate progress bar (sentence n of
  N, with cancel) shows that a clean text is being checked, too.
- **The apply is diff-based.** Only corrected stretches return to the field, each as ONE editor operation;
  unchanged text is never touched, learning follows §5.1. A stale-snapshot guard and a one-shot undo chip protect it.
- **No free generation in V1.** Errors that need new text (missing words, word order) are knowingly not found.
- **German first.** Every further language is unlocked by its own measurement.

## 1. The decision record

The user's calls of 2026-12-21/22, with the changes of 2026-12-24 marked:

1. **The panel, not the bar.** "Ich halte das für zu groß, um in eine Chipleiste gepresst zu werden." A
   full-surface panel "wie im Onboarding", opened by an Extra-Row button. The look is decided at Phase 0 ("so
   dass es schön aussieht").
2. **Whole texts, not chat lines.** The panel takes the whole field content.
3. **Pure corrections only (F6).** "Ein Mini-LLM ist vermutlich vollkommen überfordert von einer Umformulierung.
   Wir müssen uns auch reine Korrekturen beschränken." No "Formeller"/"Kürzer", no register variants.
4. **The progress bar.** "Wenn nichts korrigiert werden muss, und es trotzdem 10 Sekunden dauert, wirkt es tot.
   Ein Balken sollte zwischen Textblock und Tastatur wachsen."
5. **CHANGED — alternatives come from the app (was N10: the LLM corrects typo words itself, no
   dictionary neighbours).** Generation got only 2 of 5 typos right in the measurement, the dictionary
   neighbours plus scoring 4 of 5. The neighbours are therefore part of V1.
6. **Corrections count until they are rejected** (the user's call of 2026-12-21, given up on 2026-12-24 for the false alarms, and restored on
   2026-12-27 together with the look): "Anders könnte es aussehen, wenn im Text bereits die Korrekturen eingeblendet würden, natürlich in
   Amber." Every change is visible before anything reaches the field, so one look over the text is enough to apply all.
7. **Diff-based apply (N2).** Only changed stretches, one-op batches.
8. **Read-only panel V1 (N3)**, except for retyping a single word (17).
9. **Cancel (N4).** Already checked sentences keep their findings; the apply covers accepted ones only.
10. **Active keyboard language V1 (N5).** Mixed-language texts are later.
11. **The panel owns the screen (N6).** There is no "text changed meanwhile" UX path; the stale check is only a
    cheap technical guard.
12. **CHANGED — the model is settled:** Qwen3 0.6B Base (the user's call; 1.7B costs too much memory and
    latency). Its runtime belongs to `llm-integration.md`.
13. **NEW — the user-visible name is "Korrekturlesen"** wherever a name is shown (panel title, catalog).
14. **The panel also runs with the LLM toggle switched OFF** (the user's call, 2026-12-26: "Ja, auch dann"). Opening
    the panel is an explicit request; the toggle only governs the influence on typing. The gates of §2 still apply.
15. **The look is draft B** (2026-12-27: "Ganz klar Entwurf B!"): the text fills the panel, below it the pair for the focused word and one apply
    button. The keyboard and the suggestion bar are gone while the panel stands.
16. **The original stands struck through in front of its correction**, with a new setting to switch that off, default ON ("denn ich finde das
    großartig").
17. **One single word can be retyped in the panel** (the user's idea, 2026-12-27), because in a long text the one word without a fitting correction would be
    hard to find again afterwards, and the run should not be wasted. No chips and no autocorrect there: exactly what is typed stands. Details: §5.

## 2. Preconditions and gates

Two hard preconditions. Until both stand, nothing is built here:

- **P1: the LLM integration, `llm-integration.md`.** It owns the shared base, which this plan only consumes and
  never duplicates: lifting `LLM_USAGE_HARD_OFF`, the native scoring primitive with batched evaluation, the
  runtime choice of the ARM variant, cancellation and time limits, the shared serialised queue, memory.
  What the panel needs from it:
  - score a set of complete sentence variants against a shared prefix, in batches over a token trie;
  - the whole distribution after each token of the original sentence, so that first tokens of all alternatives
    are read without an extra decode;
  - cancellation in the middle of a sentence, and a time limit per call;
  - the lowest queue priority: typing-related requests always go first.
- **P2: the dictionary extension.** Complete word families including determiners and pronouns, several lexemes
  per form, and enough features to tell tenses apart (§4.2). Today's lemma column is not enough: `meinem`, `geht`,
  `neuen` and `neues` carry no link. If the installed pack has no form data (an old pack), the family source
  yields nothing and the other sources still work.

Gates checked fresh when the button is tapped: a model installed, C-06 not DISABLED, battery-saver mode off, the
active language unlocked (§4.5), never a password field (D-650 (Password Field Hygiene); the button hides
there). The incognito stance follows D-669 (Incognito Flag Compliance): inference on the user's own visible text is
allowed. That covers the whole field too (the user's decision, 2026-12-27): proofreading is offered in incognito fields and learns nothing there.

**No learning from reading:** checking a text teaches nothing. If the user has switched the diagnostic log on, it names single words and their alternatives, never the whole
sentence (§8.6). Only what the user decides in the panel has
consequences for the dictionary, see §5.1. Nothing runs proactively; the pipeline starts only when the user opens the panel.

## 3. Reading the field

1. Primary: `InputConnection.getExtractedText(new ExtractedTextRequest(), 0)`, the full text WITH offsets
   (`startOffset`). Editor support is flaky (null results are common).
2. Fallback: `getTextBeforeCursor` + `getTextAfterCursor` around the caret; offsets are reconstructed (caret −
   beforeLength); the panel then covers only the readable window.
3. Both null: the panel is not offered for that field; inert vs. hidden button is a Phase 0 look point.
4. Length cap (~10,000 chars as a start value, settled by the M2 latency): beyond it the panel checks the first
   N chars and says so.
5. The field snapshot (text + caret + offsets) is kept for the panel's lifetime (stale guard, §6).

## 4. The checking pipeline

### 4.1 Per sentence

- Segmentation reuses the existing sentence mechanics (the `sentenceAlignedWindow` lineage incl. the D-651
  committed-delimiter rules). No new boundary machine.
- Context: the preceding sentence(s) in front of the sentence, as far as the context window allows. In the
  measurement each sentence stood alone, and many false alarms sat at the sentence start (`Bis` > `Bus`). Whether
  context fixes them is the first question of M2. Unaccepted findings never enter the context.
- Step 1 scores the original sentence once. Step 2 looks up the alternatives of every word (§4.2) and drops those
  that are already hopeless by their left context. Step 3 scores the few survivors to the end of the sentence,
  because the right context often decides.
- The finding is the best alternative whose advantage over the original exceeds the threshold (§4.4). At most one
  finding per word. After a finding, neighbouring words were not re-scored against it in V1 (they are since 1.6.22, §8.6); overlapping findings in one
  phrase (`ein schönen Kleid`: `ein` or `schönen`) show only the stronger one.

### 4.2 Where the alternatives come from

| Source | Example | Owner |
|---|---|---|
| Confusion sets per language | das/dass, seid/seit, den/denn, wen/wenn, wie/als, mir/mich | a data file per language, never code |
| Word family | mein/meinem, Kinder/Kindern, kommen/kommt | the dictionary extension (P2) |
| Casing | essen/Essen, abend/Abend | dictionary casing |
| Neighbours of UNKNOWN words only | Termn/Termin | the existing autocorrect neighbour machinery |

Rules that keep valid text untouched:

- **No tense or mood switches.** `war`/`ist`, `hatte`/`habe` are often both right. Verb forms compare only within
  the same tense, plus infinitive/participle (`verkaufen`/`verkauft`).
- **Known words get no edit-distance neighbours.** `Packet` therefore stays unfound if the dictionary knows it; such
  pairs belong in the confusion sets.
- Words the user has learned, names, URLs, e-mail addresses, numbers and code-like tokens are skipped.

### 4.3 What is knowingly not found in V1

Missing words, word order, wrong auxiliary verbs (`habe`/`bin gegangen`), missing commas and doubled words. Two of them fit the closed-set
idea later without generation: doubled words by a plain rule, commas as "with or without" variants in front of
a per-language conjunction list (§9). Generation stays out: it repaired 6 of 9 such sentences, but it also changed the
meaning of correct ones (§8).

### 4.4 Threshold and uncertainty

- One threshold per language, calibrated on the tuning half of the test set (§8). Decisions below it are not shown,
  not even as "uncertain": there is no second marking level in V1.
- If single sources turn out clearly more reliable than others, the threshold may differ per source.

### 4.5 Languages

27 languages since 1.6.22 (§8.6), 26 since 1.6.19 (§8.5), before that German and English. The active keyboard language decides; a language without a language file, form data and a passed
measurement does not offer the button. What a further one needs: §8.4.

### 4.6 Runtime, progress, cancel

- Runs on the LLM executor of `llm-integration.md`, never on the IME main thread.
- **Progress bar:** determinate, sentence n of N, with a cancel control. Findings land while it grows and can be
  handled at once; a finished sentence is never reshuffled.
- Cancel keeps the findings so far. A sentence that hits its time limit is skipped and the run moves on, without a
  retry. If sentences were skipped, the end state says so instead of claiming a clean text.
- A complete run without findings ends in the "no corrections found" note. The wording must not promise an error-free text.
- Closing the panel or a field change cancels the run immediately.

## 5. The review state

- **Layout, from top to bottom:** title with a close button; the text; while the run lasts, the progress bar with "sentence n of N" and cancel; the
  pair for the focused word between two arrows; one button "apply n corrections".
- A corrected word is CORRECTED (initial; the correction in amber, with the setting on the original struck through and grey in front of it) or
  REJECTED (the original in the normal text colour, with a thin dotted underline so that it can be found again).
- **The pair:** ORIGINAL (black) and CORRECTION (amber), the current choice highlighted. Tapping one chooses it; this can be changed until the apply.
- The arrows go to the previous and next CORRECTION and scroll it into view, rejected ones included. They do not offer further suggestions for the
  same word. A tap on a marked word focuses it as well.
- There is no "accept all" and no "reset all": the apply button takes everything that is not rejected.
- **Retyping one word** (decision 17):
  - The text area shrinks and the keyboard appears. The word is selected completely when the mode opens. Nothing before or after it can be reached, there
    is no caret outside it, no chips, no autocorrect.
  - "Done" puts the word into the text and brings the pair back; "back" leaves the word as it was. The typed word joins the pair as a further
    choice, in a colour of its own, since amber belongs to the LLM. It is not checked again and counts as a correction for the apply.
  - The keys go to the panel instead of the field, as in the emoji search.
  - Confirmed by the user on 2026-12-27: a pencil button in the pair's row opens the mode, not the tap on the word itself, so that the keyboard does not
    jump up while reviewing. The button is as narrow as possible, the room belongs to the words. Every word of the text can be focused and retyped, not
    only marked ones; the space bar works, so that "dieserStelle" can be separated; an empty word is deleted.
  - **Scrolling:** the position stays, also while typing. The text scrolls no further than needed to show the word and one line below it.
- Apart from that the panel is read-only in V1.

### 5.1 What is learned and forgotten (decided by the user on 2026-12-27: "Ja, so umsetzen")

While typing, AdaptKey learns every word sequence at once, also a wrong one ("den" > "Kinder"). It serves the next-word chips and tells the case, so an
error that was overlooked harms both. Applying a text therefore takes it back:

| The user | is forgotten | is learned |
|---|---|---|
| applies a correction | the wrong word with its sequence | the sequence with the right word, not the word itself |
| retypes a word | the wrong word with its sequence | the word as in ordinary typing; an unknown one after several times |
| rejects the correction of an unknown word ("Kattwinkel") | nothing | the word at once, so that it is not questioned again |
| rejects the correction of a known word | nothing | nothing |
| leaves a word alone | nothing | nothing, that happened while typing |

- **Only what AdaptKey learned in this very field is taken back,** and exactly this one time. The list of the learned words lives in memory until the
  field is left. In pasted or earlier text a correction therefore teaches nothing either; only a retyped word counts there.
- The two words behind a changed one get their new sequence as well.
- A rejection also counts if the panel is closed without applying. Only the last choice matters.
- "Undo" after the apply takes the learning back, too; words learned by rejection stay.
- In incognito, password and login fields nothing is learned or forgotten.
- Code: `ProofreadLearning` (what belongs together), `learnFromProofreading` and `learnKeptWords` in the service.

## 6. The apply (diff-based write-back)

- One Apply tap, covering CORRECTED words only; with none left it is inactive. REJECTED words never reach the field.
- Contiguous changed words merge into stretches over the original offset space (`startOffset`). Per stretch:
  `setSelection(start, end)` + `commitText(corrected)`, ONE editor operation (the D-383 lesson), from the last stretch to
  the first so that earlier offsets stay valid, all inside one `beginBatchEdit`/`endBatchEdit`. The caret is restored, shifted by
  the length changes in front of it.
- **Stale guard:** the field is re-read before the apply and compared with the snapshot; a changed field refuses the
  apply with the "text changed — reopen the panel" note. A field change (onStartInput/onFinishInput, also via
  Recents/Home) closes the panel WITHOUT applying.
- One-shot undo chip after the apply (the original stretches re-applied through the same mechanism); it expires on the
  next field change.

## 7. The Extra-Row button

- Buttons are 36 dp plus 8 dp margin, so eight of them need exactly 360 dp (`ExtraRowView.kt`, `slotMarginStart`).
- With the LLM toggle of `llm-integration.md` the right side holds, from right to left: settings, touch zones, LLM,
  glide. With 🔑, 🕶 and emoji on the left that makes seven.
- The proofread button takes the eighth place, on the left next to emoji. In URL fields it is hidden: there the
  URL-mode button needs the place, and proofreading a URL makes no sense.
- On rows narrower than 360 dp (small phones, one-handed or split widths) it does not fit and is hidden. An alternative
  entry point for those is a Phase 0 question.

## 8. Quality: measured so far, and the release gate

**Desktop, 2026-12-24, Qwen3 0.6B Base Q4_K_M.** Hand-written German sentences, one error each, every sentence without
context. Small sets, not a representative benchmark. Alternatives were generated automatically, with word families from the
Wiktionary tables (not from today's lemma column). Threshold: 3 (difference of the summed natural log-probabilities).

| | Comparing | Few-shot generating |
|---|---|---|
| Coverable errors fixed, set A | 28 of 36 | 19 of 36 |
| Coverable errors fixed, set B (written afterwards) | 13 of 18 | not measured |
| Not coverable (§4.3) | 0 of 9 | 6 of 9 |
| Damage to correct text | 11 false alarms in 928 words (A: 7 in 645, B: 4 in 283) | 15 of 85 sentences changed, 1 rightly |

- The tense rule of §4.2 was derived from set A, set B was not used for tuning.
- Generation changed meaning ("endet gegen Mittag" became "endet gegen 17 Uhr"). Scoring its output afterwards is no
  safety net: the model rated several such sentences higher than the original.
- An earlier test with GIVEN alternatives got 16 of 16 right. It says nothing about false alarms.

**Latency.** Comparing cost ~72 extra tokens per sentence on average (after pruning). On a Pixel 9a, trie scoring took 116 ms for 12
tokens, 255 ms for 37 and 354 ms for 46 (armv8.6 variant, 4 threads). Extrapolated, that is roughly 0.6 to 0.8 s per
sentence and about 10 s for 15 sentences. This is NOT measured: the pruning needs several smaller batches, and weaker
phones are slower. Outliers of several seconds with an unknown cause were seen; hence the time limit and the cancel. Battery
is unmeasured.

**The test set (M1).** Real, anonymised or self-written whole texts (emails, letters, longer chats) with natural error
density, plus error-free texts, split into a tuning half and a final half that is never used for tuning. It runs on the
desktop with the phone's exact model file before each device round.

**Release gate per language, on the final half:**

- at most 1 false alarm per 200 words of correct text (measured so far: about 2.4);
- at least 70 % of the coverable errors found with the right correction;
- at most 1 s per sentence on average for a text of up to 20 sentences on the Pixel 9a (confirmed 2026-12-27, see §8.2).

The false-alarm criterion was not met in the first measurement; for the second see §8.1. If context, better alternatives and the threshold do not reach it, the panel
is not released, and the plan returns to the user.

### 8.1 Second desktop measurement, 2026-12-26

Same model. New: the real word families of the form layer (D-688), and **whole texts**: 14 self-written e-mails, letters and chats (1,336
words, 49 errors), split into a tuning and a final half. In front of every sentence stands the text before it, as written, errors
included, and a fixed German opening of two sentences.

| Whole texts, limit 4 | errors fixed | false alarms per 200 words |
|---|---|---|
| tuning half | 17 of 24 (71 %) | 0.30 |
| final half | 21 of 25 (84 %) | 0.00 |

**The context decides.** With the same rules as before and a limit of 3, the false alarms fell from 4.19 to 0.75 per 200 words when the
text before the sentence was given, and 82 instead of 73 % of the errors were found. Without it the model does not even know at the
start of a sentence that the text is German. Where there is no text before, the fixed opening helps (single sentences of the first
measurement: 1.14 instead of 5.31, with the new rules). The questions of §4.1 are answered: context helps, and errors earlier
in the text do no visible harm.

**New rules for the alternatives:** personal pronouns change their case only, never the person ("uns" does not become "mir"); for unknown
words of eight letters or more, rare dictionary words count as neighbours too ("Abendschulle").

**The gate is met for whole everyday texts, but not proven for real ones.** All of them have one author. The opposite extreme are 357 single
example sentences from Wiktionary (3,727 words), written to show rare words and without any context: 1.93 false alarms per 200 words at
limit 4. Some of them are real errors in the sentences ("Nimm das Wurm"), most are rare words ("bejahrt" > "bewahrt") and old or literary
grammar. Before a release the test needs real texts by several people.

**First real texts** (2026-12-26): five short messages of the user (352 words), first as written, then with 21 typical errors put in by hand. The
limit was fixed before.

| Limit | put-in errors fixed | false alarms in the corrected texts |
|---|---|---|
| 3 | 16 of 21 (76 %) | 4, i.e. 2.27 per 200 words |
| 4 | 12 of 21 (57 %) | 4, i.e. 2.27 per 200 words |

**So the gate is not met for real texts yet.** All four false alarms have two causes: names the dictionary does not know (2) and the greeting line of
a letter (2, the same greeting twice). On the phone most names are learned words, which §4.2 skips; the measurement had no such list. A rule
for names and for lines without a sentence would remove all four, but it is made from these texts, so it needs new ones as proof. Of the two real
errors within reach, limit 3 finds one and limit 4 none. Out of reach, as expected: compounds written apart (3 times).

**Still to improve:** two spellings of the same form ("Theaterstücks"/"Theaterstückes") must not count as a finding; unknown words
need a higher limit than the others.

**Cost:** about 190 extra tokens per sentence, more than twice the first measurement, because the word families are complete. Extrapolated
for the Pixel 9a that is 1 to 1.5 s per sentence. Not measured on the phone, and the preselection can still be tightened.

### 8.2 Third desktop measurement, 2026-12-26: the shipped code on real texts

From here on the app's own code is measured: `ProofreadMeasurementTest` runs the Kotlin classes against `sentence-scorer.cpp` (program
`scorer_server` in `../adapt-key-bench/host`). New texts: the pairs with and without typing errors in `doc/examples/texts/de`, ten of 30 to
1,000 words, and six self-written ones with names, lists and chat style. Rules and limits (4, for words the dictionary does not know 6) were
fixed before the new texts were read for the first time; nothing has been tuned on them.

| Texts | errors fixed | false alarms per 200 words | words |
|---|---|---|---|
| `doc/examples/texts/de` | 261 of 330 (79 %) | 0.58 (10) | 3,475 |
| self-written, tuning half | 17 of 24 (70 %) | 0.30 (1) | 662 |
| self-written, final half | 20 of 25 (80 %) | 0.00 (0) | 674 |
| self-written, later ones | 9 of 17 (52 %) | 0.49 (1) | 412 |

**The gate is met on the example texts.** The later self-written ones miss the 70 %, but 17 errors say little. The 330 errors leave out 21
that no exchange of one word can repair (mostly a missing space, "dieserStelle"). The five messages of §8.1 are not in the
repository and were not measured again.

**New rules, as announced in §8.1:** a second spelling of the same form is no alternative; salutation lines are not checked, nor the word
after "Frau", "Herr" and the like, nor unknown capitalised words that come up twice.

**What is still missed** is mostly one class: a missing umlaut or "ss" for "ß" that makes another real word ("schon" for "schön", "gezahlt" for
"gezählt", "Strasse"). Pairs of this kind could be a source of their own. "hatte"/"hätte" is the danger there, since both are often right.

**Cost:** 151 tokens per sentence. The sentence is read once and all variants of all words are compared in shared batches; asking for each word
on its own took 566.

**First run on the phone, 2026-12-26 (Pixel 9a, measuring app 1.3): too slow.** The 335 sentences of the example texts with errors were not
finished after 15 minutes, so a sentence took more than 2.5 s on average instead of the 1.1 s extrapolated here. Battery 29.1 to 38.6 °C, thermal status 1,
1,029 mA under load against 176 mA idle. The app lost its details at the time limit.

**Consequence, 2026-12-27:** most variants fail right after the changed word, so only those that are not behind after two more tokens are read on, and
hopeless ones are dropped a little earlier. That needs 72 instead of 151 tokens per sentence. Measured again completely: 260 instead of 261 of the 330
errors, the same 10 false alarms; the self-written texts are equal or one better. The model can now also be loaded with the weight copy
(370 MB more RAM, `loadModel( weightCopy )`), which `llm-integration.md` foresees for the open panel. Measuring app 1.4 compares both on the phone.

**Second run on the phone, 2026-12-27 (Pixel 9a, measuring app 1.4, armv8.6), complete in 7 minutes:**

| Texts | Weight copy | Sentence, mean | median / 90 % / max | Own RAM |
|---|---|---|---|---|
| 01 to 05 (514 words, 48 sentences) | no | 1,027 ms | 1,009 / 1,661 / 2,312 ms | 181 MB |
| the same | yes | 632 ms | 592 / 972 / 1,368 ms | 560 MB |
| 06 to 10 (2,933 words, 287 sentences) | yes | 967 ms | 845 / 1,503 / 4,934 ms | 557 MB |

- **An e-mail of 15 sentences takes about 10 s with the weight copy and 15 s without; 1,000 words take 109 s.** Loading takes 0.6 to 0.8 s.
- **Long texts get slower:** from 636 ms per sentence in text 06 to 1,091 ms in text 10. The current falls from 1,554 to 1,087 mA at the same time,
  so the phone probably lowers its clock. The thermal status stays 0, the battery ends at 36.3 °C.
- **Outliers:** 8 of 287 sentences took more than 3 s, at most 4.9 s. A time limit of 10 s per sentence would have skipped none.
- **Cancelling** in the middle of a sentence takes 2 to 3 ms; the next answer is right.
- **Findings:** 295 of the 303 desktop findings of both runs with the weight copy came back, 9 others were added. The copy changes nothing in the
  quality: without it, the first five texts give the same numbers.
- **Not contained:** looking up the alternatives in the dictionary, which the desktop had done before.

**Latency gate, confirmed by the user on 2026-12-27:** at most 1 s per sentence on average for a text of up to 20 sentences on the
Pixel 9a. Met with the weight copy (0.63 s), just missed without it (1.03 s). The panel then loads the copy if enough memory is free, and works without it otherwise.

**Code:** package `proofread` (`ProofreadText`: which words; `ProofreadAlternatives`: which alternatives; `ProofreadChecker`: findings),
`assets/proofread/de.tsv` (confusion sets, opening, titles), `LlmSession.scoreSentence`.

### 8.3 After the first device round, 2026-12-27: more kinds of errors, and English

The user's first verdict on 1.6.16: "Es funktioniert unheimlich gut. Es wurden fast alle Fehler gefunden." A text of theirs had three errors that were missed,
each one for a reason of its own:

| Missed | Reason | Now |
|---|---|---|
| "entschu'digen" | words with a sign inside were left out altogether | one apostrophe or digit inside counts as a typing error; "geht's", "l'eau" stay untouched |
| "..., das deiner" | "dass" led by 3.4, below the limit of 4, and lost against its neighbour | slips that are known to be frequent ("slip" in the language file) need a lead of 2.5 only; of two neighbours the one further above its own limit wins |
| "Zwischensta nd" | a space was never questioned | two pieces are joined if one of them is unknown and the whole is a word or a compound; a missing space ("dieserStelle", "ungefährbeiner") is found as well |

Also new: words typed without their marks ("Strasse", "futtern", "zwolf"), with the folding rules every language has already.

| `doc/examples/texts/de` | before | now |
|---|---|---|
| one word wrong | 260 of 330 (78 %) | 273 of 330 (82 %) |
| spaces | 0 of 21 | 17 of 21 |
| false alarms per 200 words | 0.58 | 0.58 |

The kinds of errors were chosen after looking at these texts, the limits were not tuned on them. The next honest test needs new texts.

**English is unlocked.** `assets/proofread/en.tsv` was written before the English example texts were measured for the first time, and it met the gate
at once: 270 of 344 (78 %), 0.22 false alarms per 200 words in 3,691 words. All four false alarms were tense switches, since an English participle is
mostly the past tense, too ("says" > "said"); they are ruled out now, and missing apostrophes ("isnt") were added. After that:
273 of 344 (79 %), 8 of 21 spaces, one false alarm in all (0.05).

### 8.4 What a further language needs

All 32 languages have the word families since D-688, and the code knows no language. For each one:

1. **A language file** `assets/proofread/<code>.tsv`: an opening of two sentences, titles before names, the frequent slips, the words that are often confused, and
   the cases of each personal pronoun. About 30 to 50 lines, to be reviewed by someone who speaks the language well.
2. **Test texts** like the ones in `doc/examples/texts`: about 3,000 words without errors, and the same with about 300 typical typing errors. Real texts are best,
   written by several people.
3. **The measurement** with `ProofreadMeasurementTest` (`PROOFREAD_LANGUAGE`), then rules for what stands out, as with the English participle.
4. **The gate of §8.** A language that misses it does not get the button.

The model knows the languages differently well, see the measured limits of autocorrect in `llm-autocorrect-glide.md`. What came out of it: §8.5.

### 8.5 All languages, 2026-12-27

The user put example texts for all 32 languages into `doc/examples/texts` (ten pairs each, about 3,000 words and 300 errors) and asked for all
languages at once. 30 language files were written; rules and limits were chosen on the texts 01 to 07 only (a third of the words). The texts 08 to 10 were measured
once at the end and gave practically the same values, so nothing was fitted to the texts. After that only small things were changed: marks in German, the limits of
Croatian, and pairs of words left out in Greek and Tagalog. The typing errors of the French, Italian, Spanish, Portuguese, Romanian and Dutch texts had been looked at before.

**26 languages are unlocked since 1.6.19.** Six stay locked, their files wait in `app/src/test/resources/proofread/locked`: the button does not appear there.

| Language | one word wrong, fixed | false alarms per 200 words | texts 08 to 10 alone | spaces | tokens per sentence |
|---|---|---|---|---|---|
| Italian | 282/315 (90 %) | 0.12 | 90 % / 0.18 | 19/21 | 75 |
| Spanish | 293/329 (89 %) | 0.17 | 89 % / 0.17 | 20/26 | 61 |
| Indonesian | 263/297 (89 %) | 0.00 | 89 % / 0.00 | 16/18 | 50 |
| French | 282/319 (88 %) | 0.06 | 89 % / 0.09 | 25/28 | 68 |
| Russian | 234/267 (88 %) | 0.14 | 86 % / 0.11 | 12/19 | 77 |
| Malay | 247/287 (86 %) | 0.13 | 87 % / 0.20 | 29/30 | 54 |
| Portuguese | 266/313 (85 %) | 0.18 | 86 % / 0.09 | 19/28 | 68 |
| German | 277/330 (84 %) | 0.69 | 83 % / 0.71 | 18/21 | 74 |
| Dutch | 274/328 (84 %) | 0.17 | 83 % / 0.17 | 25/28 | 65 |
| Polish | 226/272 (83 %) | 0.42 | 82 % / 0.43 | 14/16 | 81 |
| Ukrainian | 227/275 (83 %) | 0.34 | 82 % / 0.41 | 12/18 | 88 |
| Romanian | 248/308 (81 %) | 0.24 | 82 % / 0.28 | 20/27 | 68 |
| Czech | 219/271 (81 %) | 0.21 | 79 % / 0.21 | 16/19 | 97 |
| English | 277/344 (81 %) | 0.05 | 78 % / 0.08 | 7/21 | 44 |
| Swedish | 247/319 (77 %) | 0.52 | 76 % / 0.44 | 24/26 | 73 |
| Slovak | 207/270 (77 %) | 0.42 | 77 % / 0.55 | 12/17 | 73 |
| Greek | 232/306 (76 %) | 0.06 | 75 % / 0.09 | 20/22 | 155 |
| Finnish | 199/264 (76 %) | 0.36 | 76 % / 0.34 | 12/16 | 61 |
| Danish | 242/321 (75 %) | 0.47 | 74 % / 0.63 | 17/20 | 71 |
| Lithuanian | 182/243 (75 %) | 0.85 | 78 % / 0.97 | 11/17 | 90 |
| Turkish | 174/236 (74 %) | 0.23 | 72 % / 0.36 | 18/25 | 47 |
| Tagalog | 235/329 (71 %) | 0.45 | 66 % / 0.43 | 17/24 | 76 |
| Croatian | 205/289 (71 %) | 0.13 | 71 % / 0.10 | 19/19 | 57 |
| Hungarian | 185/261 (71 %) | 0.84 | 71 % / 0.98 | 15/24 | 76 |
| Latvian | 184/263 (71 %) | 0.49 | 71 % / 0.55 | 13/20 | 114 |
| Norwegian | 221/314 (71 %) | 0.23 | 71 % / 0.37 | 18/24 | 76 |
| Bosnian | 173/267 (65 %) | 0.47 | 67 % / 0.20 | 22/32 | 60 |
| Azerbaijani | 153/247 (62 %) | 0.51 | 63 % / 0.46 | 11/27 | 108 |
| Serbian | 169/280 (60 %) | 0.26 | 57 % / 0.31 | 15/23 | 81 |
| Estonian | 142/270 (53 %) | 0.21 | 55 % / 0.32 | 15/23 | 61 |
| Uzbek | 131/258 (51 %) | 0.57 | 54 % / 0.56 | 6/20 | 70 |
| Swahili | 89/265 (34 %) | 0.78 | 39 % / 0.98 | 7/17 | 67 |

- **Close to the gate:** Croatian, Latvian, Norwegian, Hungarian and Tagalog reach 70 to 71 %. With 300 errors that is uncertain by about 3 points; Tagalog has only
  66 % in the texts 08 to 10.
- **Locked:** Bosnian, Serbian, Azerbaijani, Estonian, Uzbek, Swahili. The model knows them too little, and the dictionaries of Uzbek and Swahili miss 12 % of the words.
- **Not measured on the phone.** By the German values (74 tokens, 0.63 to 0.97 s per sentence) most languages stay below 1 s, Latvian and Czech are close to it, and
  Greek (155 tokens) probably needs 1.3 to 2 s.
- The texts contain slips of the finger. They say little about wrong cases and agreement, which are hardly asked for outside German and English.

**What is different from German**, each a line of the language file:

| Line | Reason |
|---|---|
| `forms near` or `none` | other forms of a word found nearly nothing (3 of 650 errors) and caused nearly all false alarms. Only those one slip away are asked for, with a limit of 8, or none where words have many forms |
| `limit` | limits per source. Unknown words need 4.5 where the dictionary is good, 6 where it misses more than 3 % of the words |
| `elision` | "l'ampoule" is checked without the "l'" |
| `ending` | endings that sound alike: "manger", "mangé" |
| `capital` | polite forms with a capital letter are no error |
| `signs`, `space`, `locale` | the apostrophe of Ukrainian, the letters above the space bar of other scripts, the Turkish i |

**New for all languages:**

- A word that exists with marks only ("citam") is always reported, even against the model: many people leave the marks out, and it has read their texts. In 80,000 right
  words this was wrong 14 times. With a capital letter it must be a common word ("Hochbett" is not "Höchbett").
- Verb forms are compared by all their tenses, not only present and past; "era" is no alternative to "è".
- The first letter may be wrong or missing. The parts of a word with hyphens are checked if neither they nor the whole are known.
- An unknown word is reported even if its neighbour is wrong, too.
- Pairs that are both right in most sentences (tense, person, yes and no) do not belong into a language file, nor do whole paradigms of pronouns.

German has 277 of 330 (84 %) now, but 0.69 instead of 0.58 false alarms per 200 words; English is unchanged within one finding.

### 8.6 The more thorough check, 2026-12-28

A friend's test text with 13 errors showed only 7 of them. The user prefers precision to speed ("full power", no setting for it) and asked for general rules instead
of special ones for single words. Since 1.6.22 all 13 are found on the desktop.

| Cause | Change |
|---|---|
| Right alternatives were dropped too early, by the first words behind them | Every alternative that is not hopeless by its left context is compared further into the sentence |
| One error hid another beside it ("den ich macht") | Second pass: words beside a correction, with at most one word between, are compared again in the corrected sentence. Over the whole sentence it tripled the cost and found no more |
| "ich macht": the lead stayed below the limit of 4 | The verb behind a personal pronoun is compared with all its persons, with a limit of 2.5. The language file lists the pronouns (`pronoun`) that can only be the subject, so not "sie" in German |
| "paßt" was only a typing error among others | A spelling that differs from a known word only by marks, or by ß for ss, counts as that word without its marks |
| "wills" passed because of the name "Wills" | A proper name no longer makes the small word known |
| "ed" was too short to be asked for | Words of two letters are compared with very common neighbours only |

**The pronoun rule** holds in German, English, French, Spanish, Italian, Portuguese, Dutch and Russian. In a test of its own, with a wrong verb form put behind a
pronoun, 357 of 388 were found and 3 of 529 right ones doubted. In the other languages there were false alarms or too few examples. In the ordinary example texts, which
hardly contain such errors, it found one more error in German and raised false alarms in Dutch and Russian ("moest ik niezen", "я узнала"), so both have a limit of 4.

**The diagnostic log** gets one line per sentence: how many words and variants were compared, the clear and the close ones with their lead and limit, and the
unknown words without any alternative. The lines are written at the end of the run, because the log only reaches back one minute. The rules of the log itself are unchanged.

**The time limit** per sentence is 30 seconds now.

**Cost:** German needs 228 instead of 74 tokens per sentence. Reading the alternatives less far would save about a quarter and lose one of about 640 errors.

**Confirmed on the phone (Pixel 9a, 1.6.22, 2026-12-28):** the friend's text with 4 sentences took 13.1 s including 0.6 s for loading the model, the sentences 1.3 to 4.5 s,
3.1 s on average. All 13 errors were found, without a false alarm. The leads differ from the desktop by up to 1.8; "macht" was close (2.8 with a limit of 2.5), so was
"wills" (6.4 with 6). Nearly every sentence with errors is compared twice, so a text with few errors should be faster. The user finds it clearly slower, but worth it.

All example texts were measured again in all languages:

| Language | one word wrong, fixed | 1.6.19 | false alarms per 200 words | texts 08 to 10 alone | spaces | tokens per sentence |
|---|---|---|---|---|---|---|
| Italian | 286/315 (91 %) | 90 % | 0.12 | 91 % / 0.18 | 19/21 | 177 |
| Indonesian | 269/297 (91 %) | 89 % | 0.00 | 91 % / 0.00 | 16/18 | 75 |
| Spanish | 297/329 (90 %) | 89 % | 0.17 | 91 % / 0.17 | 20/26 | 143 |
| French | 287/319 (90 %) | 88 % | 0.00 | 91 % / 0.00 | 25/28 | 173 |
| Russian | 237/267 (89 %) | 88 % | 0.21 | 87 % / 0.22 | 12/19 | 190 |
| Portuguese | 276/313 (88 %) | 85 % | 0.18 | 89 % / 0.09 | 20/28 | 152 |
| Malay | 253/287 (88 %) | 86 % | 0.19 | 88 % / 0.20 | 29/30 | 80 |
| Ukrainian | 237/275 (86 %) | 83 % | 0.34 | 86 % / 0.41 | 12/18 | 101 |
| Dutch | 280/328 (85 %) | 84 % | 0.28 | 87 % / 0.35 | 23/28 | 148 |
| Polish | 232/272 (85 %) | 83 % | 0.28 | 83 % / 0.32 | 14/16 | 192 |
| German | 281/330 (85 %) | 84 % | 0.69 | 84 % / 0.80 | 17/21 | 228 |
| Czech | 229/271 (85 %) | 81 % | 0.21 | 83 % / 0.21 | 16/19 | 133 |
| Romanian | 251/308 (81 %) | 81 % | 0.30 | 82 % / 0.37 | 20/27 | 116 |
| Greek | 247/306 (81 %) | 76 % | 0.06 | 80 % / 0.09 | 22/22 | 180 |
| English | 277/344 (81 %) | 81 % | 0.05 | 78 % / 0.08 | 8/21 | 86 |
| Swedish | 254/319 (80 %) | 77 % | 0.58 | 79 % / 0.44 | 24/26 | 149 |
| Slovak | 214/270 (79 %) | 77 % | 0.49 | 78 % / 0.67 | 12/17 | 109 |
| Danish | 252/321 (79 %) | 75 % | 0.47 | 76 % / 0.63 | 17/20 | 158 |
| Finnish | 205/264 (78 %) | 76 % | 0.36 | 79 % / 0.34 | 12/16 | 73 |
| Croatian | 222/289 (77 %) | 71 % | 0.06 | 77 % / 0.10 | 19/19 | 81 |
| Turkish | 178/236 (75 %) | 74 % | 0.30 | 73 % / 0.48 | 18/25 | 58 |
| Lithuanian | 182/243 (75 %) | 75 % | 0.92 | 79 % / 0.97 | 10/17 | 107 |
| Norwegian | 235/314 (75 %) | 71 % | 0.29 | 75 % / 0.46 | 18/24 | 159 |
| Latvian | 192/263 (73 %) | 71 % | 0.42 | 73 % / 0.44 | 13/20 | 150 |
| Hungarian | 190/261 (73 %) | 71 % | 0.84 | 73 % / 0.98 | 15/24 | 109 |
| Tagalog | 239/329 (73 %) | 71 % | 0.45 | 68 % / 0.43 | 17/24 | 127 |
| Bosnian | 187/267 (70 %) | 65 % | 0.47 | 71 % / 0.20 | 22/32 | 82 |
| Azerbaijani | 163/247 (66 %) | 62 % | 0.65 | 68 % / 0.58 | 11/27 | 124 |
| Serbian | 180/280 (64 %) | 60 % | 0.20 | 61 % / 0.31 | 16/23 | 96 |
| Estonian | 150/270 (56 %) | 53 % | 0.21 | 59 % / 0.32 | 16/23 | 79 |
| Uzbek | 134/258 (52 %) | 51 % | 0.57 | 55 % / 0.56 | 6/20 | 92 |
| Swahili | 91/265 (34 %) | 34 % | 0.78 | 39 % / 0.98 | 7/17 | 96 |

- **Bosnian is unlocked**, with 187 of 267 (70.04 %) just above the gate. Croatian has left the edge (77 %).
- **Locked:** Serbian, Azerbaijani, Estonian, Uzbek and Swahili.
- Tagalog passes over all texts, but has only 68 % in the texts 08 to 10; Lithuanian and Hungarian are close to the limit for false alarms.
- The limits for Dutch and Russian were raised after the measurement; the table counts with the raised ones.

## 9. Deliberately out of scope (kept on file)

- Doubled words by rule, comma variants (§4.3): the first candidates after V1. (Missing and slipped spaces are done, §8.3.)
- Free generation for missing words and word order: only with a model that keeps the meaning, and never as a default.
- On-demand "more suggestions" on a focused word: with closed sets this is the next-best scored alternatives, "nur auf Wunsch
  ausgelöst".
- Panel editability, mixed-language texts, register variants, any proactive proofreading.

## 10. Milestones

- **M0:** both preconditions of §2.
- **M1 (done 2026-12-26):** test set, confusion sets for German, alternative generation as pure, unit-tested logic.
- **M2 (measured on desktop and phone; dictionary lookups on the phone open):** the pipeline on the desktop, then on the phone: context effect, threshold, false alarms, latency. **Gate: without
  the values of §8 no UI is built.**
- **Phase 0:** the look round: panel skeleton (button slot, field read, read-only text, close on field change) on the
  device; the user decides the arrangement.
- **M3:** field read, snapshot, length cap, gates; progress bar, cancel, time limit.
- **M4:** the review state: CORRECTED/REJECTED, the pair, navigation, retyping a word, the setting for the struck-through original.
- **M5:** diff apply, stale guard, undo chip, caret restore.
- **M6 (done 2026-12-27, 1.6.18):** strings in all locales, feature-catalog entry (the D-661 pattern). On the user's call it stands in the
  first section, after the next-word prediction. Its closing words named German and English until 1.6.19;
  now only the texts of the locked languages say that it is not available there yet. Example word pairs such as "das/dass" stand only in the German and English text, the others stay general.

## 11. Strings (all locales)

The button is an icon; cancel, navigation and accept/reset are icons where the look allows it, with content descriptions.
New strings: 1) the panel title ("Korrekturlesen"), 2) the length-cap note (placeholder), 3) "no corrections found",
4) the note for skipped sentences, 5) the stale-refusal note, 6) "apply n corrections" (plural), 7) title and summary of the setting,
8) "sentence n of N", 9) "undo", reused if the A-07 family already carries one.

## 12. Open points

Not pursued when the plan was closed; each one is worth a look only if it shows up in use.

- The speed of the further languages on the phone; German is measured (§8.6).
- The five locked languages: a better model or, for Uzbek and Swahili, a larger dictionary first (§8.5, §8.6).
- Phase 0: the button on unreadable fields (now a message), the entry point on
  narrow rows.
- M2: the time for the dictionary lookups on the phone, measured with the first panel; umlaut pairs as a further source of alternatives (§8.2).
- Editor compatibility of the apply (styles and undo across `setSelection` + `commitText`), checked per device round.
