# AdaptKey — Plan: the mini-LLM decides close cases of glide typing and autocorrect

**Status: DONE, D-695 (LLM Choice for Glide). All stages are implemented: Stage 1 (glide) in version 1.6.7, Stage
2 (a brake for autocorrect) in 1.6.8, device test passed on 2026-12-26. Both work in further languages since 1.6.10 (D-697, §7).
Stage 3 (equally close corrections), swapped letters (§6) and the case of nouns in five Slavic languages (§7.3) are implemented in 1.6.12
(D-698); device test passed on 2026-12-26, except for the Slavic languages, which the user does not speak. The one open point (§3.3) is the
community feedback on glide quality and battery, which may never arrive — it is evaluation, not implementation work, and can start its own
plan if it ever comes. Closed and moved to done on the user's instruction, 2026-12-27.** This is the plan announced under M6 of `llm-integration.md`, which owns the
model, the queue, the time limits and the LLM switch.

## 1. Idea

A stroke for "dich" and one for "doch" look nearly the same. Until now frequency and learned word pairs decided. The mini-LLM reads the
text before the word and decides, but only between words the keyboard has found itself, and only if their shapes are nearly equal.

## 2. Decisions of the user

1. After the finger is lifted, the preview may change **once** (2026-12-24).
2. A word the LLM put first is **amber**, even if it was in the list already (2026-12-24).
3. M6 goes on with glide, and after it with the rest of this plan without a device test of glide (2026-12-26).
4. Stage 3, the swapped letters and the case in Slavic languages are done as well although each gains little, as long as nothing gets
   worse (2026-12-26).

## 3. Stage 1: glide

### 3.1 The word list, without the LLM
The LLM can only choose among words that were found. Glide looked at the 2000 most frequent words per first letter only. Learned words with
a small count were practically never found, and everyday words were missing.

- **All words** with the stroke's first and last letter now count (`DictionaryStore.wordsBetween`).
- **A cheap look first:** the length, whether the stroke passes near every letter (1.5 key pitches), and a comparison in large steps. Only
  the best 100 get the exact comparison and their context.
- One recognizer serves a whole stroke and keeps the words it has loaded.

| Synthetic strokes, right word first | before | now |
|---|---|---|
| everyday words, clean strokes (875) | 827 | 826 |
| everyday words, sloppy strokes (875) | 545 | 532 |
| names, learned (200) | 29 | 115 |
| other learned words (160) | 14 | 111 |
| mixed languages (200) | 114 | 141 |
| time per stroke on the desktop, median / 90 % below | 21 / 159 ms | 6–8 / 27–35 ms |

The price is a little precision with sloppy strokes: more words compete. The LLM more than makes up for it.

### 3.2 The choice
- **When:** after the final pass over the complete stroke (D-690), if at least two of the best five words are within 0.15 key pitches of the
  best shape. Not at a sentence start, and only where the LLM may work at all (German, switch on, no battery saver, no password field).
- **How:** all close words are scored as the next word. Another word needs a lead of 4 (log probability). Every word also counts with a small
  first letter, since the dictionary keeps only one spelling ("Glaube").
- **Protected:** a word the bundled dictionary does not know, such as a learned name, is never replaced. Common words are not protected,
  however often the user has written them; otherwise the LLM would have less and less to say.
- **Speed:** the model reads the text while the finger is still moving. At the release only the words are left to compare.
- **One change only:** the preview waits up to 250 ms, then both results appear together. A later answer changes the preview only if the final
  pass has not changed it already, otherwise just the chips. A committed or edited word is never touched, and nothing waits for the LLM at
  a word boundary.

| Same strokes | without LLM | better | worse | with LLM |
|---|---|---|---|---|
| everyday words (1750) | 77.6 % | 66 | 0 | 81.4 % |
| names, learned (200) | 57.5 % | 25 | 0 | 70.0 % |
| other learned words (160) | 69.4 % | 4 | 0 | 71.9 % |
| mixed languages (200) | 70.5 % | 5 | 0 | 73.0 % |

Without the small spelling 4 everyday words became worse. Without the protection the LLM made 23 learned words worse. It is asked for 78 % of
the everyday strokes.

**Limits of the measurement:** 150 self-written German sentences, synthetic strokes, an empty user profile. Reliable is the comparison, not
the absolute rate.

### 3.3 Open
- Real strokes, time (`AdaptKeyGlide`: "final: ms=", "llm: choice=") and battery. The user does not glide well enough to judge it, so this has to
  come from the community after the release (2026-12-26).
- Other languages: see §7.

## 4. Stage 2: a brake for autocorrect

**Implemented (2026-12-26, version 1.6.8); device test passed on 2026-12-26.**

The dictionary does not know every word. "gestelzt" became "gestellt", "hier drinnen" became "hier dringen". Before such a correction
the LLM compares both words in the sentence. If the correction is not better by 4 (log probability), the typed word stays.

- **When it is asked:** as soon as the letters are no longer the beginning of a known word, or after a short pause in typing. A word the
  dictionary knows costs nothing, a typo 2 to 3 questions.
- **Nothing waits:** the answer has the time between the last letter and the space bar. Without it the correction is made as before.
- **A word that stays** is not split and not rewritten by the search over the touch points either. The bar no longer announces the correction.
- **Not asked:** restored umlauts ("fur" → "für"), sentence starts, and wherever the LLM does not work.
- Both words count in the better of their spellings with a small or a capital first letter.

**Measured** with German example sentences from Wiktionary (39,485 sentences in several languages, the German ones filtered out) and one
random typo per sentence:

| Lead of the correction | right words kept, of 516 | good corrections lost, of 597 | wrong corrections of typos avoided, of 188 |
|---|---|---|---|
| 3 | 58 % | 0 | 24 % |
| **4** | **66 %** | **0** | **28 %** |
| 5 | 73 % | 1 | 35 % |
| 6 | 79 % | 2 | 40 % |

The first, smaller test had chosen 4 as well and lost 4 of 1354 good corrections. Every pair counts once.

**Open:** whether the answer comes in time on the phone ("brake:" in the log), and the many unknown words the test has found, which are
candidates for the dictionary.

## 5. Stage 3: the choice between equally close corrections

**Implemented (2026-12-26, version 1.6.12, D-698); device test passed on 2026-12-26.** If several words are exactly as close to the typed one, only the
frequency decided. Now the question of the brake contains up to two of the others, and the model may prefer one of them with a lead of 4.
The brake decides first, with the same words as before, so it keeps and corrects exactly what it did. Only the target can change.

Measured with the app's rules, including the swapped letters of §6, on 4,519 typos with several equally close corrections in 30 languages
(German 900, the others up to 150 each). Better/worse corrections with a lead of 4:

| de | en | es | fr | pt | ro | ru | el | pl | id | together |
|---|---|---|---|---|---|---|---|---|---|---|
| 40/1 | 7/0 | 6/0 | 2/0 | 4/0 | 6/0 | 5/0 | 3/0 | 3/0 | 5/0 | 81/1 |

All other languages stay without it: they gain nothing (Dutch 1/0, Czech 1/1), lose (Estonian 2/6, Slovak 7/8, Uzbek 2/4), or have no
brake (Tagalog). The samples outside German are small.

## 6. Swapped letters, without the LLM

**Implemented (2026-12-26, version 1.6.12, D-698); device test passed on 2026-12-26.** "nahc" became "nahm" instead of "nach", because a swap counted as two
wrong letters. It now costs as much as one missing letter. Swapped first letters need an additional look into the dictionary, since the
search starts from the first letter.

Measured with random typos in 30 languages (share of typos corrected into the right word; German 2,500 sentences, the others 500 each):

| | cases | before | now | better | worse |
|---|---|---|---|---|---|
| swapped inside the word | 8,864 | 11.2 % | 55.8 % | 3,949 | 0 |
| swapped first letters | 2,850 | 7.7 % | 47.2 % | 1,125 | 0 |
| wrong letter | 11,842 | 79.6 % | 79.6 % | 0 | 0 |
| additional letter | 13,045 | 62.4 % | 62.4 % | 0 | 4 |
| missing letter | 8,485 | 37.7 % | 37.6 % | 0 | 4 |
| unknown words left as typed | 5,430 | 78.2 % | 78.1 % | 1 | 6 |

Most of the 6 are typos in the texts themselves ("sellien", "mõtleisn"). Not taken: putting a swap before other equally close words (in German 52
instead of 48 % inside the word, but 63 other corrections worse), and trusting it like a slip to a neighbouring key (62 %, but
"unedel" becomes "unedle").

## 7. Further languages (D-697)

**Implemented (2026-12-26, version 1.6.10); device test passed on 2026-12-26 (not for glide typing).** The model knows the languages differently well, so each one was measured
on the desktop with the app's own dictionaries and rules, on sentences of the Universal Dependencies treebanks (39 to 900 per language).
Malay and Bosnian have no such texts and stay without the LLM. The lead is language data (`LanguageRules.llmGlideLead`, `llmBrakeLead`).

### 7.1 Glide
Two samples with different strokes. The first (59 to 220 strokes per language, 44 for Swahili, 28 languages) chose the candidates, the
second (311 to 751 strokes, 14 languages) decided. A language is switched on if the LLM repairs at least four words for every one it spoils, in the second
sample and in both together. Results of the second sample:

| Language | strokes | without LLM | better / worse, lead 4 | lead 6 | decision |
|---|---|---|---|---|---|
| English | 750 | 77.6 % | 28 / 1 | 21 / 0 | 4 |
| Greek | 311 | 80.1 % | 14 / 0 | 13 / 0 | 4 |
| French | 718 | 71.9 % | 43 / 5 | 34 / 3 | 4 |
| Italian | 352 | 69.3 % | 21 / 2 | 18 / 0 | 4 |
| Portuguese | 751 | 73.9 % | 41 / 4 | 39 / 1 | 4 |
| Spanish | 750 | 76.5 % | 34 / 8 | 27 / 3 | 6 |
| Indonesian | 750 | 78.8 % | 32 / 10 | 29 / 5 | 6 |
| Romanian | 750 | 70.1 % | 35 / 16 | 27 / 6 | 6 |
| Norwegian | 750 | 74.4 % | 28 / 24 | 25 / 11 | off |
| Danish | 750 | 73.2 % | 30 / 24 | 25 / 12 | off |
| Swedish | 750 | 77.2 % | 28 / 22 | 24 / 11 | off |
| Czech | 751 | 73.5 % | 28 / 20 | 18 / 12 | off |
| Croatian | 750 | 78.5 % | 22 / 25 | 15 / 14 | off |
| Lithuanian | 751 | 72.6 % | 24 / 38 | 16 / 21 | off |

The others were clearly not good enough in the first sample. In Norwegian and Czech that sample alone would have misled (16 / 5 and 7 / 2).

### 7.2 Autocorrect
"Kept" are words from the texts which the dictionary does not know and autocorrect would change; "lost" are good corrections of
random typing errors the brake would prevent. Lead 2 and 4, at most 110 and 130 cases per language:

| Language | kept, of | lead 2 | lead 4 | lost, of | lead 2 | lead 4 | decision |
|---|---|---|---|---|---|---|---|
| English | 43 | 21 | 32 | 130 | 0 | 1 | 4 |
| Greek | 15 | 12 | 15 | 123 | 2 | 2 | 4 |
| French | 1 | 0 | 0 | 66 | 0 | 0 | 4 |
| Spanish | 3 | 1 | 1 | 130 | 0 | 0 | 4 |
| Italian | 1 | 1 | 1 | 11 | 0 | 0 | 4 |
| Portuguese | 4 | 2 | 2 | 130 | 0 | 0 | 4 |
| Dutch | 3 | 3 | 3 | 123 | 2 | 3 | 4 |
| Norwegian | 43 | 27 | 32 | 130 | 2 | 3 | 4 |
| Swedish | 28 | 19 | 22 | 130 | 2 | 2 | 4 |
| Polish | 20 | 10 | 15 | 130 | 0 | 3 | 4 |
| Czech | 21 | 9 | 13 | 130 | 2 | 2 | 4 |
| Croatian | 99 | 65 | 78 | 130 | 3 | 5 | 4 |
| Turkish | 110 | 53 | 77 | 130 | 2 | 3 | 4 |
| Finnish | 77 | 34 | 45 | 130 | 2 | 3 | 4 |
| Hungarian | 8 | 7 | 8 | 56 | 1 | 2 | 4 |
| Indonesian | 88 | 59 | 71 | 130 | 0 | 2 | 4 |
| Romanian | 4 | 4 | 4 | 127 | 0 | 2 | 4 |
| Russian | 2 | 0 | 0 | 97 | 0 | 0 | 4 |
| Ukrainian | 9 | 9 | 9 | 130 | 0 | 2 | 4 |
| Azerbaijani | 33 | 13 | 20 | 22 | 0 | 0 | 4 |
| Danish | 14 | 11 | 13 | 96 | 2 | 7 | 2 |
| Slovak | 110 | 76 | 90 | 130 | 5 | 9 | 2 |
| Serbian | 19 | 11 | 13 | 130 | 3 | 9 | 2 |
| Latvian | 110 | 75 | 93 | 130 | 5 | 9 | 2 |
| Lithuanian | 110 | 74 | 91 | 130 | 4 | 7 | 2 |
| Tagalog | 110 | 60 | 85 | 130 | 9 | 14 | off |
| Uzbek | 110 | 57 | 78 | 130 | 13 | 25 | off |
| Estonian | 99 | 51 | 66 | 130 | 17 | 22 | off |
| Swahili | 17 | 14 | 16 | 25 | 3 | 5 | off |

At most 4 % of the good corrections may be lost. In French, Spanish, Italian, Portuguese and Russian autocorrect hardly ever changes a right word, so the
brake does little there, but no harm either. Where many right words are changed (Latvian, Turkish, Lithuanian, Slovak, Uzbek), the dictionary has gaps.

**Limits of the measurement:** the lead was chosen on the same cases it is judged by; Italian, Azerbaijani and Swahili have few; synthetic strokes and
typing errors; an empty user profile.

### 7.3 The case of nouns
Measured in Russian, Ukrainian, Polish, Czech, Slovak, Croatian, Serbian, Latvian, Lithuanian and Greek, 140 nouns each. The LLM finds the
right form more often than the most frequent form is right (Czech 95 instead of 52, Croatian 111 instead of 61), except in Latvian and
Lithuanian. Yet the bar gets worse, because it then offers one form per word instead of several, and that one is wrong in 20 to 41 % of
the cases. Letters typed until the right word is among the first four chips:

| | cs | hr | sk | sr | pl | ru | uk | el |
|---|---|---|---|---|---|---|---|---|
| today | 4.01 | 3.91 | 3.73 | 3.91 | 4.06 | 3.42 | 3.99 | 3.35 |
| one form, as in German | 4.17 | 3.93 | 4.36 | 4.86 | 4.49 | 4.38 | 4.66 | 3.72 |
| right form first, the others behind it | 3.69 | 3.63 | 3.37 | 3.74 | 3.76 | 3.29 | 3.74 | 3.23 |

**The last row is implemented for five languages (2026-12-26, version 1.6.12, D-698); not tried on the phone in these languages.** Changes against the measurement
above: two probe words instead of four, because the question would take too long otherwise (on the desktop 1.4 to 1.8 times the German one);
only while typing, not for predictions; and only with a lead of 2 over the offered form. Checked with 360 new nouns per language:

| | pl | cs | hr | sk | sr | ru | uk |
|---|---|---|---|---|---|---|---|
| letters typed before | 4.25 | 4.03 | 4.24 | 3.32 | 3.49 | 3.09 | 3.38 |
| letters typed now | 4.01 | 3.88 | 4.10 | 3.23 | 3.41 | 2.96 | 3.37 |
| nouns with fewer/more letters | 54/11 | 30/7 | 33/7 | 20/4 | 18/3 | 35/12 | 2/0 |

Russian (fewer than four better for one worse) and Ukrainian (no gain) stay off, Greek is too slow (three times the German question),
Latvian and Lithuanian did not gain in the first sample. The time on the phone is estimated, not measured. If a phone is too slow, only this
question stops after five late answers, not the other tasks.
Finnish, Estonian, Hungarian and Turkish have 50 to 80 forms per word, too many to compare.
