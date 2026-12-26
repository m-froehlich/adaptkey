# Missing Everyday Words in the Other Languages (D-696 (Dictionary Gaps), 2026-12-26)

German lacked everyday words such as "drinnen", for two reasons: its prepared source has almost no uninflected words, and the
frequency limit for new words was high. This is the check whether the other 31 dictionaries have the same gap. Nothing was changed in them.

## Method

`dictionaries/gap_check.py <code> <dumps folder>` compares each dictionary with wordfreq (words from 50 occurrences per billion) and looks the missing
words up in the raw Wiktionary dumps, the lexicons and the Wikidata lexemes.

- **Known to a source** means a real gap that can be closed with what is there. It is split into uninflected words, words below the limit of
  the data round of D-688, and words above it.
- **Known to no source** is a raw number after removing names and English words with a list of names and the English frequencies. A
  random sample of about 40 words per language says what it consists of.
- "Per 10,000" is how many of 10,000 written words are such a missing word. German for comparison: 45 before pack 75, 32 after.
- All numbers are raw: they contain some slips, foreign and vulgar words. Nobody who speaks these languages has checked them.

**Limits of the measurement.** For 14 dictionaries (bs, da, el, hr, hu, id, lt, lv, ms, ro, sk, sr, tl, tr) wordfreq only has a small list that ends at about
1,000 per billion. "Drinnen" would be found there, "diesig" would not. Four languages (az, et, sw, uz) have no list; they were measured with
9,000 to 99,000 words of example sentences, so their numbers are rough and not comparable.

## Result

| Language | Known to a source | of these uninflected / below limit / above | Per 10,000 | Known to no source, per 10,000 | Finding |
|---|---|---|---|---|---|
| en | 17,604 | 1,334 / 12,907 / 3,363 | 43 | 19, mostly names | same gap as German: "tonight", "avenue", "oops", "comfy" are missing |
| uk | 655 | 13 / 606 / 36 | 8 | 54, partly Russian | 20 % of the common words with "є" are missing, also "немає" (there is not) |
| lv | 762 | 136 / – / 626 | 28 | 8 | "labdien" (hello), "iesaku" (I recommend); the sources know them |
| lt | 7 | 0 / – / 7 | 1 | 72, mostly real | verb forms such as "sužinojau" (I learned), "pamenu" (I remember) |
| sk | 269 | 50 / – / 219 | 8 | 27, mostly real | "dneska" (today), "prať" (to wash), "skontrolujte" (check!) |
| fi | 17,145 | 626 / 15,279 / 1,240 | 34 | 56 | endings for "my, your" and particles ("mielestäsi"), partly left out on purpose because of the size |
| tl | 190 | 34 / – / 156 | 15 | 78, much of it real | "pano" (how), "syempre" (of course), "kamusta" |
| et | 2,835 | 175 / – / 2,660 | (357) | (306) | "professor", "president", "šokolaad"; small sample |
| it | 3,349 | 73 / 2,688 / 588 | 14 | 6 | verbs with a pronoun: "spiegami", "scusateci", "fidarmi" |
| cs | 11,755 | 210 / 11,239 / 306 | 13 | 37 | "děsně", "sleduju"; many colloquial forms |
| pl | 6,866 | 309 / 6,441 / 116 | 9 | 18, half without accents | "powolutku", "najzwyczajniej"; rare forms |
| ru | 5,198 | 274 / 4,885 / 39 | 5 | 15 | rare forms, and "ё" written as "е" |
| es | 3,718 | 80 / 3,630 / 8 | 5 | 14, mostly slips | verbs with a pronoun, rare |
| sv | 1,659 | 73 / 1,537 / 49 | 3 | 20, mostly compounds | "varsågoda", "jäkla" |
| nb | 262 | 16 / 234 / 12 | 2 | 29, mostly compounds | the source is thin: "videoovervåking" (video surveillance) |
| da | 8 | 1 / – / 7 | 0 | 9, much of it real | the source is thin: "serie", "transport", "dilemma" |
| pt | 1,286 | 79 / 1,191 / 16 | 5 | 7 | small |
| fr | 2,301 | 84 / 2,204 / 13 | 2 | 8, mostly names | small |
| nl | 1,140 | 114 / 1,004 / 22 | 2 | 6 | small |
| tr | 85 | 7 / – / 78 | 3 | 22, mostly without accents | small |
| id | 36 | 0 / – / 36 | 3 | 17, colloquial | small |
| hu | 22 | 0 / – / 22 | 2 | 13 | small |
| el | 53 | 4 / – / 49 | 1 | 12, mostly without accents | small |
| ro | 5 | 4 / – / 1 | 0 | 9, mostly old spelling | none |
| hr, bs, sr | 26, 33, 3 | 5, 5, 0 / – / rest | 0 | 3 to 4 | none; words of the sister languages were not counted |
| ms | 711 | 9 / – / 702 | – | 7 | the 702 are nearly all names; missing are colloquial words such as "takda" |
| sw | 268 | 15 / – / 253 | (112) | (846) | verb forms and "kwaheri" (goodbye), "hujambo" (hello); small sample |
| az | 162 | 15 / – / 147 | (49) | (630) | small sample |
| uz | 28 | 1 / – / 27 | – | – | 9,000 words of text, partly Cyrillic: no statement possible |

## Causes

1. **Uninflected words:** not a general problem. The other languages were built with a list of all headwords, German was not. They are missing in numbers
   only in English and, as far as it can be measured, in Latvian and Slovak.
2. **Frequency limit:** the main cause in English, Finnish, Czech, Polish, Russian, Spanish, Italian and French. The limit of the common data
   round was 113 to 566 per billion, that of German 100. Only English loses much by it.
3. **New: the source lacks the word** (Lithuanian, Slovak, Tagalog, Danish, Norwegian). A lower limit does not help there.
4. **New: a fault with the letter "є"** in Ukrainian. Its cause has not been looked for yet.

## Recommendation

| Order | Languages | What |
|---|---|---|
| 1 | en, uk | English like German (limit 50 and uninflected words, list for approval first); find and repair the fault with "є" |
| 2 | lv, sk, lt | Latvian from the sources at hand; Slovak and Lithuanian verb forms by rule, checked against the treebanks |
| 3 | tl, et, it | closed from the sources at hand |
| 4 | da, nb | need a second word source under a licence that suits F-Droid |
| later | fi, cs, pl, ru, es, sv | rare words with little effect; Finnish endings are a question of file size |
| nothing | fr, pt, nl, hu, ro, el, tr, id, ms, hr, bs, sr | gap too small or not measurable below 1,000 per billion |
| no sufficient source | az, sw, uz | a frequency list of everyday language is needed first |

## What was done (2026-12-26)

The user asked for all languages without further questions. `dictionaries/gap_fill.py` chose the words, `<code>/gap_words.tsv` lists them with their
evidence, `<code>/gap_decisions.tsv` holds what was decided by hand. No old row was removed, and no frequency or category of one changed.
The packs have version 75, English is version 9.

| Language | Words added | Right words changed, before → after | Slips repaired, before → after |
|---|---|---|---|
| en | 15,494 | 29 → 18 of 7,487 | 1,336 → 1,332 of 3,014 |
| uk | 2,121 | 32 → 12 of 4,759 | 990 → 1,001 of 1,838 |
| lv | 799 | 268 → 256 of 8,244 | 1,254 → 1,256 of 3,070 |
| sk | 664 | 89 → 90 of 5,946 | 1,395 → 1,395 of 2,943 |
| lt | 1,925 | 222 → 224 of 6,840 | 1,039 → 1,043 of 2,355 |
| tl | 506 | 359 → 353 of 7,903 | 1,272 → 1,273 of 3,301 |
| et | 2,792 | 205 → 70 of 6,634 | 939 → 966 of 2,556 |
| it | 3,255 | 29 → 29 of 3,882 | 825 → 825 of 1,966 |
| cs | 21,708 | 45 → 36 of 6,164 | 735 → 734 of 2,003 |
| es | 3,246 | 4 → 4 of 14,024 | 1,371 → 1,370 of 3,503 |
| fr | 1,906 | 8 → 8 of 4,108 | 556 → 556 of 1,358 |
| pt | 1,127 | 23 → 23 of 9,834 | 1,418 → 1,417 of 3,272 |
| nl | 2,433 | 9 → 9 of 6,100 | 766 → 765 of 1,962 |
| sv | 5,011 | 22 → 20 of 11,137 | 1,277 → 1,277 of 3,351 |
| nb | 8,070 | 33 → 30 of 8,520 | 1,251 → 1,251 of 3,225 |
| da | 77 | 28 → 27 of 4,851 | 706 → 706 of 1,772 |
| tr | 124 | 134 → 132 of 6,958 | 1,101 → 1,102 of 3,179 |
| el | 71 | 26 → 27 of 5,516 | 938 → 939 of 2,172 |
| sw | 264 | 27 → 26 of 997 | 154 → 154 of 358 |
| pl | 6,839 | 23 → 19 of 3,905 | 997 → 995 of 2,730 |
| ru | 6,362 | 4 → 4 of 4,646 | 762 → 762 of 1,975 |
| fi | 19,979 | not measured | not measured |
| az, uz | 215 / 23 | not measured | not measured |

Measured with the app's own code on sentences of the Universal Dependencies treebanks, without word pairs. **These are news and literature,** where the
missing everyday words are rare, so the gain while chatting should be larger. The Estonian numbers are too good: part of its words were
found in the same treebank. The lists changed a little after some of these runs (names in Ukrainian, slips in Estonian).

English words that are common in German as well ("mythos", "tora") were left out: an English row keeps German slips from being corrected, and a test
guards that.

**Left as they are:** hr, bs, sr, hu, ro and id, where fewer than 50 mostly colloquial words were left, and ms, whose list was mostly chat spelling.

**Causes found on the way**
- **Ukrainian:** the texts were first read without the letter "є", so the original dictionary had not one word with it. D-688 brought back the more common
  ones the sources know, but no names: "Європа", "Києва", "Євген" and "Андрієм" were still missing. They are in now.
- **Danish, Lithuanian, Slovak, Tagalog:** words no source has were taken if they follow from a known word by rule, or are common and look like the
  language. In the samples nearly all of them were right.

**Still open:** a check by native speakers. Lithuanian still lacks many forms: 593 of 6,840 words of the treebank are unknown. Danish and Norwegian
need a second source. Azerbaijani, Swahili, Uzbek and Estonian need a frequency list of everyday language.
