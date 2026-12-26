# AdaptKey — Plan: the mini-LLM decides close cases of glide typing and autocorrect

**Status: OPEN, D-695 (LLM Choice for Glide). Stage 1 (glide) is implemented in version 1.6.7; feedback comes from the community. Stage
2 (a brake for autocorrect) is implemented in 1.6.8 and waits for its device test. Stage 3 is a proposal the user has not approved yet.** This is the plan announced under M6 of `llm-integration.md`, which owns the
model, the queue, the time limits and the LLM switch.

## 1. Idea

A stroke for "dich" and one for "doch" look nearly the same. Until now frequency and learned word pairs decided. The mini-LLM reads the
text before the word and decides, but only between words the keyboard has found itself, and only if their shapes are nearly equal.

## 2. Decisions of the user

1. After the finger is lifted, the preview may change **once** (2026-12-24).
2. A word the LLM put first is **amber**, even if it was in the list already (2026-12-24).
3. M6 goes on with glide, and after it with the rest of this plan without a device test of glide (2026-12-26).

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
- Other languages need a measurement of their own.

## 4. Stage 2: a brake for autocorrect

**Implemented (2026-12-26, version 1.6.8); device test open.**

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

## 5. Stage 3, proposed: the choice between equally close corrections
Measured: 66 typos of 3480 corrected better, 3 worse (38.9 → 40.7 %). The smallest gain of the three.

## 6. Found on the way, without the LLM
Swapped letters are hardly repaired: 63 of 855 ("nahc" becomes "nahm" instead of "nach"). Worth a task of its own.
