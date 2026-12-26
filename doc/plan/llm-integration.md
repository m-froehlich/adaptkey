# AdaptKey — Plan: LLM Integration 1.6.0 — correct casus in chips and completions

**Status: OPEN, D-694 (LLM Integration), discussed with the user and agreed on 2026-12-25. M0 to M5 are done and
confirmed on the phone; open is M6, further uses with a plan of their own. The German data for M3 exist (`dictionary-word-forms.md`). This plan replaces the open rest of
`llm-casus-engine.md` and lifts the HARD-OFF of History §690.**

## 0. Summary

- **The LLM chooses, it never invents.** The dictionary supplies the existing forms of a word; the LLM only decides
  which one fits the sentence.
- **One question per finished word.** At the word end the LLM determines the case that the next noun will need. The
  answer serves the next-word chips and every noun completion of the word typed next. No LLM call per keystroke.
- **The bar never waits.** The chips stand immediately, as today. A correction arrives afterwards or not at all.
- **Amber shows what the LLM changed**, and only that.
- **The LLM is needed less over time**, because confirmed cases are learned.
- The model stays Qwen3 0.6B Base (Q4_K_M, 397 MB), fully offline.

## 1. Decisions

By the user:

1. Next words are never invented freely. At most, existing bigram chips are re-ranked, if a measurement shows a gain.
2. Qwen3 0.6B Base stays.
3. The fast ARM instructions must be used.
4. The LLM topic is released as 1.6.0.
5. The hardcoded German genitive code is removed and the HARD-OFF is reverted.
6. The extra row gets an LLM toggle labelled "LLM". From right to left: settings, touch zones, LLM, glide.
7. Missing word families are generated and stored. (Replaced on 2026-12-25: derived from the dictionary, not stored; see M4.)
8. Learned knowledge pushes the LLM back step by step.
9. Order: measurement and test set, dictionary, chips/completion/amber/toggle, word families, learning, then
   proofreading, autocorrect and glide.

10. The chip rule of §4.3, and one single LLM switch instead of the two settings (§4.6).
11. 1.6.0 contains chips, completion, amber and toggle (M3); word families and learning follow in 1.6.x.
12. When the caret is put into an existing word, its case is determined once from the text before it (§4.2).

## 2. What the phone measurement says

### First measurement (measuring app 1.0.0)

Pixel 9a (Tensor G4, Android 17), 2026-12-24. "Word end" = read the finished word (1 token) plus
the compact case probe (12 tokens). All values in ms.

| Variant | Threads | Word end, median | 90 % below | Max | 8 chips compared directly | Own RAM |
|---|---|---|---|---|---|---|
| armv8.0 (today's build) | 2 | 426 | 454 | 468 | 1057 | 182 MB |
| armv8.0 (today's build) | 4 | 306 | 317 | 332 | 655 | 182 MB |
| armv8.2 (dotprod) | 2 | 192 | 2054 | 3045 | 436 | 554 MB |
| armv8.2 (dotprod) | 4 | 178 | 192 | 219 | 299 | 554 MB |
| armv8.6 (+i8mm) | 2 | 178 | 190 | 2976 | 417 | 554 MB |
| armv8.6 (+i8mm) | 4 | 170 | 189 | 236 | 255 | 554 MB |
| armv9.0 (+SVE2) | 2 | 178 | 203 | 2995 | 408 | 554 MB |
| armv9.0 (+SVE2) | 4 | 171 | 193 | 201 | 251 | 554 MB |

Own RAM comes on top of the memory-mapped model file (about 420 MB).

- **Speed: usable.** With the 4 threads the app already uses, armv8.6 needs 170 instead of 306 ms for a word end and
  255 instead of 655 ms for eight chips. SVE2 adds nothing.
- **Target:** known within 150 ms, at the latest after 300 ms. Reached in the second measurement.
- **Sustained typing** (one word per second, 3 minutes): median 173–218 ms, 90 % below 239–280 ms. No throttling,
  battery temperature 29.2 to 34.5 °C over the whole run.
- **Battery, rough:** 139 mA idle, 512 mA under load, so about 0.1 mAh per word. One hour of uninterrupted typing at
  that pace costs about 370 mAh.
- **Quality on the phone:** compact 81, thorough 79, lean 76, direct 73 of 88. The three probe nouns were chosen on the
  same 88 sentences; the larger test set below confirms them.
- **Larger test set** (desktop, same C++ code, 2026-12-24), noun forms with Mann/Kind/Frau and no margin:

  | Sentences | Correct | Correct forms made wrong | Wrong forms corrected |
  |---|---|---|---|
  | first set (88) | 80 | 1 of 27 | 54 of 61 |
  | set A (142), for choosing | 133 | 2 of 63 | 72 of 79 |
  | set B (147), unseen | 135 (92 %) | 3 of 58 | 80 of 89 (90 %) |

  Compared directly: adjectives 30/30, weak nouns 28/30. Comparing a noun's own forms directly is no better on the new
  sets (A 133, B 135) and worse on the first one (74), at a higher price per chip. With Tier instead of Kind, set B
  gives 1 of 58 made wrong and 77 of 89 corrected. The differences are a few sentences, so the choice stays open. The
  sentences are hand-written by one author; real typing will be less tidy.
- **What is still wrong** is partly impossible grammar: "der Direktor des Museen", "in unserem Dörfer", "diese beiden
  Wörtern". The article features of the dictionary plan rule such cells out before the LLM's answer counts (§3).

- **Outliers:** in the quality run (armv8.6, 4 threads) at least 10 % of the word ends took 3.4 s or more, the slowest
  5.7 s. Similar maxima of about 3 s appeared with 2 threads, only with the fast variants.

### Second measurement (measuring app 1.1.0)

Same phone, same day. "Fixed threads" = one thread pool for the whole run instead of new threads for every computation.
"Joined" = word and case probe in one batch. armv8.6 unless noted; values in ms, 24 words per cell.

| Setup | Separate: median / 90 % / max | Joined: median / 90 % / max | Own RAM |
|---|---|---|---|
| armv8.0 (today's build) | 286 / 303 / 361 | 244 / 281 / 319 | 165 MB |
| armv8.2 | 166 / 183 / 247 | 140 / 171 / 185 | 538 MB |
| armv8.2, no weight copy | 231 / 265 / 312 | 198 / 211 / 260 | 165 MB |
| 4 threads | 164 / 179 / 278 | 125 / 138 / 143 | 538 MB |
| no weight copy | 201 / 212 / 262 | 197 / 223 / 266 | 165 MB |
| **fixed threads** | 104 / 108 / 109 | **91 / 101 / 112** | 538 MB |
| **fixed threads, no weight copy** | **141 / 147 / 157** | 163 / 166 / 174 | **165 MB** |
| no memory mapping | 155 / 179 / 219 | 135 / 167 / 199 | 661 MB |
| fixed threads, 3 | 120 / 124 / 130 | 108 / 117 / 126 | 537 MB |
| fixed threads, 2 | 146 / 153 / 157 | 141 / 148 / 161 | 538 MB |

- **Fixed threads are the biggest gain** (164 to 104 ms) and make the times very even.
- **No weight copy is good enough:** 141 ms, at most 157 ms, with the same own RAM as today's build.
- **Joining** helps with the weight copy; with fixed threads and no weight copy, separate batches are faster.
- **Long run** over all 377 sentences (fixed threads, weight copy): median 94 ms, 90 % below 102 ms, maximum 114 ms,
  346 of 377 correct (desktop: 348). Battery temperature at the end 34.1 °C, no throttling.
- **Battery, rough:** 151 mA idle, 730 mA under load at almost two words per second, again about 0.1 mAh per word.
- **The outliers did not come back**, not even when the first run was repeated with its original setup (88 words, at
  most 271 ms). Their cause is therefore **not proven**. With fixed threads no word end out of 569 took longer than 174
  ms. Abort and time limit (M1) stay mandatory.
- Not measured without the weight copy: the direct comparison of eight chips and reading 32 tokens at once.

**Consequence:** armv8.6 or armv8.2 with fixed threads and **without** the weight copy. Proofreading reads much more
text; it may load the model with the weight copy while its panel is open (0.6 s) and release it afterwards.

## 3. How the case is determined

1. The context is the current line up to the finished word, prefixed with a line break, without a trailing space.
2. For one probe noun per gender (Mann, Kind, Frau) the LLM scores the existing forms as the next word. All forms share
   one token trie and are decoded in one batch.
3. Per gender this yields the best cell: singular base, genitive singular, plural, dative plural.
4. Cells that the article or pronoun directly before the noun excludes are dropped ("des" allows only the genitive
   singular). This uses the article features from the dictionary, not rules in the code.
5. The dictionary supplies the gender of the actual noun and its form for that cell.

Consequences and limits:

- **The probe is language data.** It belongs to `LanguageRules`. A language without probe data gets no case engine;
  nothing German is hardcoded in the service.
- **Weak masculine nouns** (der Junge, den Jungen) have a probe word of their own (Kunde), because their accusative and
  dative singular differ from the base form.
- **Adjectives** have the probe word "neu" and a second question, asked only if one is among the suggestions. Verbs are left
  out.
- **Ambiguous words** (several genders or families) follow their most common family, unless the article rules it out.
- **No margin:** on the test set a required lead cost more right answers than it saved. The best cell decides.

## 4. Behaviour in the keyboard

### 4.1 Word end
The bar appears at once from bigrams and dictionary. The case question runs in the background. At a sentence start,
after a paragraph break and in password fields it is not asked. If the next word end arrives first, the running
question is aborted.

### 4.2 While typing
The case is normally known by the first or second letter. Noun completions are shown in the right form from the start,
without a further LLM call.

The same applies when the user returns to a finished word: a tap into the word asks the case question **once**, for the
text before that word. From then on its completions and alternatives appear in the right form, exactly as in the flow of
typing. The answer is stored with the text it belongs to and is asked anew only if that text changes. Merely moving the
caret through the text asks nothing: the question waits until the caret has rested in a word for a moment. The jump
backwards costs more than a word end, because the line up to the word may have to be read again (32 tokens: about 150 ms
with the weight copy, not measured without); the tapped word shows its usual chips until then and follows the rule for
"known after display".

### 4.3 Chip rule
- **Case known before display** (completions, later also learned cases): one chip per word family, in the right form.
  Base forms are dropped and the freed slots go to the next best words.
- **Case known after display** (next-word chips): the form is swapped in its own slot, nothing moves. If that creates a
  duplicate, the later slot is filled with the next best word.
- **Case uncertain:** the base form stays.
- A chip never changes while a finger is on the bar.

### 4.4 Amber
Only the letters that the LLM changed are amber. A form the bar would have shown anyway is not coloured. The existing
`Tier3OriginMarking` is reused.

### 4.5 No silent changes
The LLM changes chips, never committed text. Autocorrect stays independent of it until its own plan says otherwise.

### 4.6 The LLM toggle
- One switch for everything, in the extra row and in the settings, with one stored value. The button follows the glide
  toggle's pattern (`toggleGlideTypingFromExtraRow`).
- "LLM threshold" and "Word suggestions by the LLM" are removed; both controlled mechanisms that no longer exist. A
  stored threshold of "Off" becomes "LLM off".
- Without an installed model a tap opens the model screen.
- Space: with the fourth button on the right the row needs 316 dp, in URL fields 360 dp (36 dp buttons, 8 dp gaps).
  That just fits a 360 dp wide phone; below that the gaps in URL fields have to shrink.
- In battery-saver mode the LLM pauses, as today.

## 5. Milestones

### M0 — second measurement and larger test set (outside the app)
- Measuring app 1.1: done, results in §2.
- Test set of at least 300 sentences: done, 377 with nouns and 60 with adjectives and weak nouns (results in §2). It
  lies in `../adapt-key-bench/host/`. One part chooses probe nouns and margin, the other only measures.
- Desktop measurement for next words: does re-ranking the bigram chips help, and from which sentence length on? No clear
  gain means it is dropped.
- **Gate:** 90 % of the word ends below 300 ms; at most 2 % of correct forms made
  wrong and at least 75 % of wrong forms corrected on the unseen half. State 2026-12-25: **met.** With the
  article features of the dictionary applied to the stored scores, without a margin: 143 of 147 correct, 85 of 89 corrected
  (96 %), 0 of 58 made wrong. Slightly optimistic, because the missing contractions were found with these sentences.
- **Rules for the article features** (German data of `dictionary-word-forms.md`, branch `dictionary-languages`, commit
  4d755e0b): every reading of the word before the noun that carries a `GOV.` feature counts, whatever its part of speech.
  Words without one ("viele", "wenige", adjectives) are skipped on the way back to the article.

### M1 — native foundation
- Several CPU variants in one APK, chosen at runtime: armv8.0, armv8.2 and armv8.6. SVE2 is left out. About 0.9 MB per
  variant. 32-bit ARM keeps today's build.
- This needs shared libraries instead of the single static one, and therefore `libc++_shared.so`. **Every** library must
  keep the reproducible-build treatment of D-660 (no build id, no `.comment`, relative paths, 16-KB pages), otherwise
  F-Droid rejects the release.
- One fixed thread pool with 4 threads that sleeps between two words (`poll = 0`), no weight copy
  (`use_extra_bufts = false`), word and case probe in separate batches.
- New native call: score a list of forms after a context. `n_outputs_max` must not be smaller than `n_seq_max`.
- Every decode can be aborted (`llama_set_abort_callback`), because the outliers of §2 are unexplained, and has a hard
  limit of 300 ms. A late answer is dropped.
- If a phone misses the limit repeatedly, the LLM pauses until the next start of the service, and the model screen says
  so.
- The model is loaded when typing starts and released under memory pressure or after a longer pause (loading: about 0.3
  s).
- The crash guard stays.
- Independent of the dictionary; the LLM stays switched off for the user until M3.

**Implemented 2026-12-25**, confirmed on the Pixel 9a with measuring app 1.2 the same day.
- `form-scorer.cpp` compares the forms and is free of JNI, so the desktop test set runs against the shipped code: 348 of 377
  nouns and 57 of 60 direct comparisons correct. Aborts hit the limit to the millisecond, and the next answer is unchanged.
- The context is read in steps of 32 tokens. An abort keeps the finished steps, so a long line is not read anew each time.
  Beyond 128 tokens the window is cut at multiples of 64, so that its start stays put for many words.
- ggml builds seven ARM levels; `app/build.gradle.kts` packages three. The libraries stay inside the APK and are loaded by
  name. The removal of `.comment` is part of CMake's link rule and thus covers every library.
- 32-bit ARM stays one library, but now needs `libc++_shared.so` too, since the STL setting holds for both.
- `LlmSession` loads, releases after five minutes without a question, and pauses the LLM after five late answers in a row
  (the first answer after loading does not count).
- **Left for M3**, because nothing in the service may load the model before that: calling `warmUp`, `release` and
  `releaseIfIdle` from the service, the crash guard around the new questions, and the note on the model screen.
- **Phone check:** measuring app 1.2 in `../adapt-key-bench` runs exactly these classes and libraries. The phone loads
  armv8.6_1. Word ends over all 377 sentences: median 150 ms, 90 % below 156 ms, maximum 203 ms, none late, 347 correct.
  Loading 0.5 to 0.6 s, first answer after it 269 ms. Limit and cancellation act within 1 to 3 ms. Own RAM 170 MB with the
  model, 64 MB after releasing it.
- **Consequences for M3:** a jump back into a line of about 45 words takes 461 ms, more than the limit; it gets a longer
  limit of its own. Comparing 27 forms directly takes 431 ms, so a direct question may contain only about 12 forms.

### M2 — dictionary query (delivered by the dictionary plan)
The query exists since M2 of `dictionary-word-forms.md`: `DictionaryStore` returns `WordFormsResult`, which is one of
"found" (every matching form of every word family), "unknown word" and "no data installed". Data follows with the German
pilot (M3 there), including determiners with the adjective type they ask for.

- "No data installed": the case engine stays off, everything else works as today.
- Several matching forms: §3, "Ambiguous words".
- The first query loads the inflection patterns (55 ms on the PC) and must not run on the main thread. It runs together
  with loading the model.

### M3 — chips, completion, amber, toggle (= 1.6.0)
- New pure class for case probe and form choice, replacing the frame loop in `dispatchTier3Inflection` and the
  generating refine path in `refreshSuggestions`.
- Chip rule §4.3, amber §4.4, toggle §4.6 including the new button order.
- Removed: `LLM_USAGE_HARD_OFF` with its gate, the block graying out the LLM settings in `SettingsActivity`,
  `GenitivePromotion` with test and both call sites, `genitiveCaseKeys` in `LanguageRules` and `GermanRules` with its
  tests, `Tier3Inflection`, and the refine persistence (`lastRefinePromotions`, `lastRefineWalkToken`).
- Log lines: case, margin, duration, reason for skipping. Never the text itself.
- Version 1.6.0 with the first build that has the LLM switched on; device rounds count on from there (1.6.1 and so on).

**Implemented 2026-12-25.** First device round the same day with 1.6.0: chips, completion and a caret dragged in the text work.
Corrected in 1.6.1:
- The bar flickered when the answer arrived, because the search ran again. Now only the forms of the shown words change.
- After the cursor gesture on the space bar no word was taken up, so there were no suggestions.
- In real typing an answer takes 230 to 330 ms instead of 150 ms, since the cores are clocked down between two words. The
  limit at a word end is therefore 600 ms, not 300 ms.
- The search for the whole word under the caret stays as it is (user decision).

- `CasusEngine` (which form), `CasusAssistant` (when to ask), `CasusContext` (which text), wired in `AdaptKeyService`.
- **No direct comparison any more:** one probe word per class is enough. "Kunde" tells the nominative of weak nouns from the
  other cases, "neu" stands for all adjectives; 30 of 30 correct each on the desktop. One question has 12 forms, the second
  one, only if an adjective is suggested, 6.
- **The probe words of the other genders count with weight 0.15.** That solves "Ich helfe den Nachbarn", which the own probe
  word alone misses. The weight was chosen on the test set itself, so the result is slightly optimistic.
- `german_casus_scores.tsv` keeps the model's scores for all 437 test sentences; `CasusEngineTest` checks the choice against it
  and must be renewed whenever model, probe words or scoring change.
- **Verbs** are left out: their form depends on the person, not on the case.
- **Finger-up** starts the question after the cursor gesture on the space bar. A caret dragged in the app itself reports only
  positions, so there 250 ms of rest count instead.
- Also removed, since nothing used it any more: the whole generating tier 3 (`Tier3Orchestrator`, prompts, parsers,
  `LlamaTier3Provider`, family generation) and the native rollout.

### M4 — missing word families
**Changed on 2026-12-25, agreed with the user:** the forms are derived from the dictionary while typing, not generated by the LLM, and
nothing is stored. The earlier idea (the LLM compares candidate forms) got gender right in 21 of 24 cases, genitive in 16, plural only
in 13. Marking, editing and a charging job are therefore not needed.

**Implemented the same day in 1.6.2** (`WordFamilies`, used by `CasusEngine` for nouns the form layer does not know):
- The last part of a compound decides, if the first part is a word too. The ways a first part may differ from a word are language data
  (`CaseProbe.compoundLinks`); without them unknown words keep their form.
- Otherwise the ending decides, if more than 20 of the 20,000 most common nouns share it and 95 % of them are declined alike.
- Different answers mean no answer.
- Only learned words tagged as noun and not as proper noun are derived. 1.6.2 lacked this limit and turned "deswegen" into
  "deswege" ("des" + "Wegen"); about 1,200 lower-case words of the dictionary were at risk, since only nouns had been measured.
  Corrected in 1.6.3 after the first device round, together with nouns none of whose forms fits the article ("des" before
  "Bananenrepublik").

**Measured** on nouns taken out of the dictionary, one at a time. An answer counts as wrong if the gender or any form is wrong:

| | Covered | Without a wrong form |
|---|---|---|
| base forms (6,000) | 61 % | 98.0 % |
| plural forms of these nouns | 68 % | 97.6 % |
| the app's own code (2,060 base forms, `WordFamiliesTest`) | 57 % | 97.9 % |

Part of the errors are nouns with two genders or variants. Words that users really learn may do worse; of 36 nouns from the user's
export, 14 were derived, all right. Names not tagged as such are the known weak spot: about a quarter of them looks like a compound
("Schwarzbach") and could take an ending in the genitive or plural.

**The LLM as a check** (the user's idea) was measured and dropped. Asked for article and plural of the derived words (about 107 wrong and
237 right ones), it finds 26 % of the errors if 2 % of the right answers may be lost, 36 % at 5 %. That lifts 98.0 to about 98.5 %, but
discards about four right answers per error found and costs two more questions per word.

### M5 — pushing the LLM back

**Done and confirmed on the phone (2026-12-26, version 1.6.6).** The log of 1.6.4 still showed no answer from the user's own texts (15
questions, all to the LLM, 115 to 306 ms); how often they answer in real use will show in the statistics.

- **No table of its own.** The word sequences the keyboard has always learned (two words before, one word before) already contain the
  case; the dictionary reads it from the noun. So the effect starts with everything learned so far, and incognito, backup, expiry
  and deletion need no new rules.
- **A context is clear** if at least three different nouns were written there and 90 % of them agree on one form of each probe word,
  with a lead of three nouns over the next best form. Two words before count first, then one. Every noun counts once.
- **No noun to be expected:** eight different followers and no noun among them ("ich bin") need no question either.
- **The form written before wins** over the LLM if it is the only one of its family after the same two words.
- Only text the user committed counts. A suggestion the LLM changed counts once the user has tapped it. Forms the article excludes
  never count, so wrong forms from earlier days ("mit den Kind") do no harm.
- The answer comes from the background, a moment after the bar, like the LLM's, only much sooner. Its chips are not amber.
- **Statistics of the last 7 days** (the user's idea, version 1.6.5) on the model screen, from the first word on: chips changed by the LLM,
  tapped ones among them, forms known from the user's own texts, and an estimated battery use per day. The computing time is measured,
  the 1900 mA while computing come from the first measurement (373 mA more at one word per second and about 0.2 s of computing each).
  The current itself is not measured in the keyboard: display and apps would drown out bursts of a quarter of a second.
  1.6.4 showed one line from 50 answered questions on; the user did not find it.
  1.6.11 adds the prevented autocorrections, and the button in the settings that opens the screen is now called "Statistics & model"
  instead of "Ready" or "Installed", which looked like a mere state.
- **Texts and button** (1.6.5): the info text, its short forms, the amber tip and the onboarding sentence still promised words predicted by the
  LLM; they now describe the choice of forms, in all languages. The letters of the LLM button are amber.
- **Sign that the LLM is running** (1.6.6, chosen by the user from rendered pictures): a short amber line in the space bar. A frame around the
  bar or the space bar was too loud. The dictionary update marker is blue instead of amber.

**Measured** with 40,000 example sentences from Wiktionary, one learned after the other, every fifth one tested before. The sentences
have nothing to do with each other, so a real user, who repeats themselves more, should do better.

| | result |
|---|---|
| word ends answered without the LLM | 14 % after 5,000 sentences, 19 % after 40,000 |
| places before a noun answered without the LLM | 29 % after 5,000 sentences, 35 % after 40,000 |
| right form there, 900 places: own texts / LLM | 96.4 % / 96.1 % |
| right form where the user has written the same noun before, 615 places: form written before / LLM | 99.2 % / 82.0 % |

"Kindes" and "Kinds" count as the same form. Most of the remaining errors are a question of singular or plural that the text before the
noun leaves open ("in Säcke").

### M6 — further uses, each with its own plan
- Proofreading: `proofread-panel.md`. It builds on M1 and M2.
- Glide and autocorrect: `llm-autocorrect-glide.md`. The LLM decides only close cases.

## 6. Tests

- JVM: case choice from given scores, returning to a finished word, margin, ambiguous words, weak nouns, missing data,
  both chip rules, amber, settings migration, learned contexts. The native side is replaced by a fake, as in
  `LlamaNwpEngineTest`.
- Desktop: the test set of M0 runs against the same C++ scoring code and is repeated whenever probe, model or
  llama.cpp changes.
- Reproducible build: two builds compared for every packaged library.
- Phone: fast typing, pauses, tapping into finished words, tapping a chip during a swap, app switch, low memory,
  battery saver, no model, old dictionary pack.

## 7. Risks

| Risk | Answer |
|---|---|
| The unexplained outliers return | fixed threads, hard limit and abort: the chips stay as they are |
| RAM too high | no weight copy, release after a pause |
| Weaker phones miss the time limit | the LLM pauses by itself; only the Pixel 9a has been measured so far |
| Quality drops on the larger test set | other probe nouns or two per gender; the time budget has little room for it |
| A correct form is made wrong | margin; base form when uncertain; amber makes it visible |
| Chips change too late for fast typists | next-word chips profit little, completions still do; M5 closes the gap |
| F-Droid build not reproducible | checked in M1, before any feature builds on it |

## 8. Open points

1. Proofreading with the LLM toggle off: `proofread-panel.md` recommends allowing it, because the user starts it
   explicitly. Recommended here as well; the toggle then switches off only what runs by itself.
2. The dictionary packs of all 32 languages are published together, so the public release of 1.6.0 waits for them.
   Development and device rounds can start after the German pilot.
