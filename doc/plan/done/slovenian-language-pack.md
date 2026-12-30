# AdaptKey — Plan: Slovenian Language Pack (D-704)

**Status: DONE — created, discussed and implemented 2026-12-29 (version 1.6.38), all values in §7. Closed by the user on 2026-12-30, after the
core round of all packs (D-711, version 1.6.47) had revised this one as well. The answer in the issue is written; the user posts it with the
next F-Droid release.**

Origin: https://github.com/m-froehlich/adaptkey/issues/21. The requester offered help in November 2026, but there is no fork, no pull
request and no answer since 2026-11-10. So the pack is built here.

## 0. Short version

- A **complete** pack: dictionary, bigrams, word forms, emoji words and measured LLM switches. No basic version is published first.
- The word forms come from **Sloleks 3.1**, the Slovenian reference lexicon. This replaces Wiktionary, which is too thin for Slovenian.
- The pack enters the catalogue only if it passes the gate in §5. Otherwise it stays out.
- The code part is small, but `sl` is not in the `Language` enum yet, so an app release is needed.

## 1. Settled by the user (2026-12-29)

1. No half pack: without word families it is worth much less since the LLM integration, and users would be disappointed.
2. The work does not wait for the requester.

## 2. Decisions on the open questions (user, 2026-12-29)

1. **Keyboard layout: QWERTZ**, as is usual in Slovenia. In the app every Latin language without an entry in `LayoutRegistry.KINDS` gets
   QWERTY, Croatian included. Whether Croatian and others should follow is a topic of its own.
2. **The thresholds in §5** apply as proposed.
3. **If no LLM switch passes its measurement** (§4, M4), the pack is published anyway. The word forms still serve the suggestions and autocorrect.

## 3. Sources

Checked on 2026-12-29, sizes from the servers:

| Source | Use | Licence | Size |
|---|---|---|---|
| Sloleks 3.1, http://hdl.handle.net/11356/2080 | word forms, base forms, parts of speech, frequency per form | CC BY-SA 4.0 | 263 MB zip |
| Wikipedia `slwiki` dump | words, bigrams | CC BY-SA 4.0 | 366 MB |
| `wordfreq` 3.1.1, small list | everyday frequencies | CC BY-SA 4.0 | already in `dictionaries/dumps/wordfreq/` |
| Universal Dependencies, Slovenian SSJ, 13,000 sentences | measuring only | CC BY-SA 4.0 | small |
| Unicode CLDR | emoji words | as for the other languages | small |

- **Sloleks** has about 365,000 entries plus 7,001 lexemes from spoken Slovenian. Each form has its corpus frequency and a note on whether it is
  standard language. About 100,000 entries are long established; the others are newer, and their proper nouns were not checked by hand.
- **Not used as main source:** the Slovenian Wiktionary dump has only 3.9 MB, and kaikki.org has no extract of it at the usual address. The
  English Wiktionary's Slovenian part (https://kaikki.org/dictionary/Slovene/) may serve as an independent cross-check.
- **Limit of `wordfreq`:** it has only the small list for Slovenian, which ends at about 1,000 per billion words. Below that, the frequencies of
  Sloleks have to help. Their corpus is mostly written language.
- **Independence:** Sloleks and SSJ come from the same research community and share conventions. A good result in the treebank check is
  therefore weaker evidence than usual; the cross-check with the English Wiktionary balances that.
- Every source used gets its entry in `CREDITS.md` in the same commit. Dumps stay in `dictionaries/dumps/sl/`, which Git ignores.

## 4. Milestones

### M1 — sources and word forms (decides whether to go on)
1. Download the sources, note date and checksum.
2. A reader for the Sloleks XML in `dictionaries/more_sources.py`, as a stream, since the unpacked files have many gigabytes. Its features follow
   the JOS specifications; `multext` there already translates the related tags of hrLex, so check first what can be shared.
3. `dictionaries/sl/forms_config.json`, then `forms.tsv`.
4. **The dual:** nouns, adjectives, pronouns and verbs have it next to singular and plural. `extract_forms.py` knows the feature `DU` already; check that
   the new reader, `quality_gate.py` and the app's query carry it through.
5. Leave out forms marked as non-standard and forms without any occurrence, as was done for hrLex.
6. Check ten common words of each part of speech by hand, irregular ones included ("človek/ljudje", "otrok", "biti", "iti").

**Stop here and report** if the form values of §5 are clearly out of reach. Little is lost at that point.

### M2 — the dictionary
Contribution guide (`doc/recipes/AdaptKey-Language-Contribution-Guide.md`), section 8, every step, then `language_round.py sl` for the classes Q19 to Q25.
- `dict.tsv` and `bigram.tsv` from Wikipedia, categories and base forms from Sloleks.
- `hints.tsv` with `c=č`, `s=š`, `z=ž`, `diacritics.tsv` with the same three letters. `ć` and `đ` occur in names from neighbouring languages and
  become second variants.
- `abbreviations.tsv` ("npr.", "itd.", "oz.", "dr." and the like).
- `gap_check.py` and `gap_fill.py` for missing everyday words, the name round (`name_evidence.py`, `name_round.py`), and `confusables_scan.py` with the QWERTZ layout.
- **Typing without diacritics** ("cas" for "čas") is common and creates real pairs. The scan has to look at them separately.
- `emoji.tsv` by `build_emoji.py sl`, and at least 150 reviewed chip words in `emoji_chips.tsv`.

### M3 — the app
- `Language`: `SLOVENIAN("sl", "Slovenščina")`; `SlovenianRules` with its entry in `LanguageRulesRegistry`; the flag in `LanguagePacksActivity`; QWERTZ in `LayoutRegistry`.
- `LanguagePackCatalog` and `DownloadSources` only after the gate.
- `language_profiles.tsv` by `build_language_profiles.py`, and test sentences in `language_eval.tsv`. The risk is confusion with **Croatian and Bosnian**. If it shows, all
  three form a group in `LanguageDetectionEvaluationTest`, but only after the measurement.
- New column `sl` in `dictionaries/quality_ledger.tsv` and in `quality_score.py`. Only classes really worked through are booked.
- Tests that list the languages: `LanguageLetterHintsDataTest`, `LanguageRulesTest`.
- The app's own screens in Slovenian as a draft: `UiLocaleConsistencyTest` demands them for every language with a pack. (The first version of this plan
  had left them out.)

### M4 — the LLM
Measured on the desktop with the app's own rules, as in `llm-autocorrect-glide.md`, sections 5 to 7, on SSJ sentences. Each switch stands on its own:

| Switch | On if |
|---|---|
| `llmBrakeLead` | at most 4 % of the good corrections are lost |
| `caseProbe`, fitting form first | at least four nouns better for each one worse |
| `llmGlideLead` | at least four words repaired for each one spoiled, in the second sample and in both together |
| `llmChoosesCorrection` | clear gain, hardly any loss |

- Choice and confirmation use two **separate** samples, because small samples misled before.
- **Expectation:** the brake probably works, as in Croatian and Slovak. The case question passed there too. Glide failed in Croatian.
- The case question has to say how it treats the dual. The first version asks for singular and plural only.
- **Proofreading** is unlocked only by its own gate in `proofread-panel.md`, section 8. It is no condition for publishing.

### M5 — publishing
- `build_pack.py sl 1` with data level 3, `quality_gate.py` clean, checksum and commit pinned as in the contribution guide, section 4, full test suite green.
- Import on the phone with a test pack: import, typing, `č`/`š`/`ž` by long press and typed without diacritics, suggestions, glide, removal.
- Raise the third version component, build the release APK. The user pushes.
- Then answer in the issue and ask for proofreading: a short list of doubtful words is easier to answer than "please check the pack". Text approved by the user first.

## 5. The gate

The reference is what users already get for Croatian and Slovak. Measured on 2026-12-29 with `treebank_check.py <code> forms`:

| | hr | sk | cs | pl | **required for sl** |
|---|---|---|---|---|---|
| Nouns: base form known | 95.8 % | 90.2 % | 92.6 % | 96.2 % | **94 %** |
| Nouns: form known / right function | 99.9 / 99.7 % | 98.9 / 98.5 % | 99.6 / 99.5 % | 99.6 / 99.3 % | **99.5 / 99 %** |
| Verbs: base form known | 94.7 % | 81.1 % | 87.0 % | 95.6 % | **92 %** |
| Verbs: form known / right function | 99.7 / 99.6 % | 98.5 / 98.1 % | 99.6 / 99.2 % | 98.4 / 96.7 % | **99 / 98.5 %** |
| Adjectives: base form known | 74.4 % | 77.7 % | 87.0 % | 78.4 % | **78 %** |
| Adjectives: form known / right function | 100 / 99.5 % | 98.2 / 89.8 % | 92.3 / 79.6 % | 99.1 / 93.1 % | **99 / 98 %** |

In addition:

1. **Dictionary words explained:** at least 95 % of the nouns, verbs and adjectives have a word family (`forms_coverage.py`: hr 98.0, cs 96.2, sk 94.6 %).
2. **Dual:** 50 common words with their dual forms, written down before looking at the data; at least 48 right.
3. **Right words that autocorrect would change**, on the same number of SSJ sentences as for Croatian: no more than there. Slovak is no yardstick here, its
   dictionary has known gaps.
4. **Everyday words:** none of the 3,000 most frequent words of `wordfreq` is missing without a reason.
5. **Ledger:** at least the 30 points Croatian and Slovak have.

A missed value is reported with its cause. The user decides about exceptions, the thresholds are not lowered quietly.

## 6. Risks

- **Nobody here speaks Slovenian.** As with most other languages, sources and measurements replace the native speaker. The requester may help after publishing.
- **Frequencies lean towards written language** (§3). First countermeasures: the 7,001 spoken lexemes of Sloleks and the check of the 3,000 most frequent words.
- **Size:** 365,000 entries are far more than a keyboard needs. As in the other languages, only families of words in `dict.tsv` go into the pack. The Croatian
  pack has 5.3 MB as orientation.
- **Informal language** ("jst", "kva", "tko") is hardly in the sources. If the corpora show such words often, they are added like other everyday words.

## 7. Results (2026-12-29)

**The gate of §5 is passed.**

| | required | sl |
|---|---|---|
| Nouns: base form known; form / right function | 94 %; 99.5 / 99 % | **98.3 %; 99.9 / 99.8 %** |
| Verbs | 92 %; 99 / 98.5 % | **99.7 %; 99.9 / 99.9 %** |
| Adjectives | 78 %; 99 / 98 % | **97.4 %; 100 / 99.8 %** |
| Nouns, verbs, adjectives with a word family | 95 % | **100 %** (all but 30 of 303,621) |
| Dual, 53 forms written down beforehand (`dictionaries/sl/dual_testset.txt`) | 96 % | **53 of 53** |
| Right words autocorrect would change, 899 sentences | at most Croatian: 115 | **25 and 29** in two samples |
| Missing among the 3,000 most frequent words | none without a reason | single letters, English words and English names |
| Quality ledger | 30 points | **42** (27 until the rule changed with D-707) |

- **Ledger:** until D-707 only repairs of older data counted, and here there was nothing to repair.
- **Croatian is a weak yardstick** for the changed words: its dictionary lacks nearly all words with "c" because of a mistake in its Wikipedia script.
- **Independence:** 99.0 % of 69,085 functions agree with the English Wiktionary. 11,083 of 11,099 nouns of the treebank have the right gender.

**Different from the plan:**
- Words and frequencies come from Sloleks, whose counts are those of Gigafida 2.0 (1.1 billion words), instead of Wikipedia. Wikipedia gives the word pairs.
- Forms without an occurrence stay in, since they follow from a regular paradigm: many dual forms are never written. Words without any occurrence are left out.
- 10,000 forms of well-known names are in. Without them autocorrect turned "Viljem" into "ciljem".
- Common words are protected from being replaced silently by a more frequent neighbour (`safe_from` in `calibrate.py`).

**The mini-LLM**, two samples of 899 sentences each, the model file and the rules of the app:

| Switch | first sample | second sample | decision |
|---|---|---|---|
| Brake, lead 2: good corrections lost, of 400 | 15 (3.8 %) | 11 (2.8 %) | **on, lead 2** |
| Brake, lead 2: right words kept | 13 of 20 | 14 of 26 | |
| Glide, lead 4 / 6: better/worse | 19/45, 16/21 | 22/56, 18/28 | off |
| Equally close corrections, lead 4: better/worse, of 112 | 5/3 | 3/4 | off |
| Case, two probe words: nouns with fewer/more letters, of 360 | 35/5 | 33/11 | see below |

The case question missed 4:1 in the second sample. So a third one with 720 new nouns was to decide, the rule fixed beforehand: **74/17 (4.4:1), on.**
A neuter probe word added little and costs time. The time on the phone is not measured.

**Two mistakes found on the way:**
- Common nouns had lost their gender when Sloleks was joined with Wiktionary, and the case question had no effect. The treebank check does not look at genders.
- `CasusEngine` did not know the dual as a number, so a dual form counted for singular and plural too.

**Language detection:** Slovenian sentences are all recognised. 3 of 21 Bosnian and 1 of 21 Croatian ones are taken for Slovenian, so the three form a group in
`LanguageDetectionEvaluationTest`. This matters only to users who have installed both.

**Not done:** proofreading (needs example texts and its own gate) and a check by a native speaker. The 571 texts of the app's screens, the emoji words, abbreviations
and colloquial words ("zdej", "jst") were written by the session.
