# AdaptKey — Plan: Dictionary Word Forms (word families with case, number and gender, all 32 languages, D-688)

**Status: DONE — plan created 2026-12-24 (D-688). Discussed with the user in three rounds on the same day; the user's
decisions are listed in §1. M1 (tools and format), M2 (app foundation), M3 (German pilot data), M4 (consumers) and
M5 (procedure) are implemented; M6 (the other languages) ran all four rounds on 2026-12-25, M7 (bundling) merged
everything into `main` as 1.6.3 the same day. The public push is the user's own release action, not a step of this
plan. Accepted residuals: the Finnish declined participles (end of M6) and the unmeasured memory/load of the largest
packs on the phone (M7). `llm-integration.md` (planned for 1.6.0) needs M1 to M3 of this
plan for its dictionary query. Closed and moved to done on the user's instruction, 2026-12-27.**

---

## 0. Summary

- **Goal:** for a word and a case (plus number, gender and article type where the language needs them) the app reliably
  gets the right form from the dictionary.
- **One lemma link per word is not enough.** A new layer of word families (lexemes) and inflection patterns is added
  next to today's `words` table, which stays the basis for search, frequency and ranking.
- **Old app versions keep working.** `dict.tsv` keeps its format, the new data is an additional file in the same zip.
- **No device stays incomplete.** Each pack carries a data level. A pack that was imported by an old app is offered as an
  update by the new app, even with an equal version number.
- **All 32 languages get every improvement.** German is the pilot, then one session per language, one after the other.
  Everything is published together.
- **The quality ledger** gets five new measure classes, each with a transferable procedure.

---

## 1. Decisions

By the user:

1. The separate layer of lexemes and forms next to `words` (2026-12-24, "Dein vorgeschlagenes Datenmodell passt").
2. No device may be left with an incomplete dictionary because an old app version imported the pack first.
3. All languages get these improvements now, so that no language is downgraded while the ledger stays truthful. One
   session per language, worked off one after the other, results bundled in the planning session.
4. Invented words and forms are removed: the next cleanup round.
5. Hidden capitalisation is a data task for all languages, at least for German.
6. Useful vocabulary growth is always welcome. The older rule "no vocabulary growth" only described the scope of earlier
   rounds and is not a general ban.
7. The licence must never endanger the F-Droid release.
8. Learned Words are never deleted by an update, except when the stock dictionary now brings exactly that word.

Resolved in this plan and accepted with "Plan schreiben": the data level (§3.4), patterns instead of single form rows
(§3.2), German as the pilot, publication only after all languages are done (§6).

---

## 2. Findings (2026-12-24)

Desktop measurements on `dictionaries/de/dict.tsv` v65 against the Wiktionary tables in the same folder. German noun
cells are partly derived, so the numbers are approximate.

### 2.1 What is missing today
- The dictionary stores word, frequency, part of speech and one lemma. **Case, number and gender are not stored.**
- 4.1 % of the covered German words belong to more than one lexeme; at frequency 1,000 and above it is 19.1 %. Examples:
  "Polen" (Pole, Pol, polen), "Reise" (Reise, Reis, reisen).
- 71 % of the German (lexeme, form) pairs have more than one grammatical function.
- 15,610 inflected German forms have no link, 808 contradict the source ("Pläne" → "planen", "Stämme" → "stammen").
- 12,908 forms of known German paradigms are missing.
- The dictionary contains invented forms ("Skeptizismusen", "Papstten", "Hadesen"), probably minted by the old rule
  scripts.

### 2.2 Why the links are missing
The collision rule of the ledger classes Q03/Q04 ("never write a form that already exists under any POS") skipped
existing rows in the German rounds instead of linking them. That hit the frequent words. The later language pipelines
link existing rows, but keep only the first lemma.

| Language | Inflected forms without link |
|---|---|
| de | 15,610 |
| el | 4,210 |
| en | 1,160 |
| es | 919 |
| ru | 410 |
| all others | 0 to 31 |

Several lexemes per word exist in every language: es 28 %, en 20 %, tl 16 %, fr 12 % of the covered words.

### 2.3 Hidden capitalisation
`words` has one row per lower-cased key. If that row carries both readings (`Leben` NOUN,VERB,OTHER), the app already
offers both casings (`CapitalisationEngine.isAmbiguousCasing`). But "junge" is tagged OTHER only: the noun is missing.
That is the case for 973 of 975 hidden German nouns. The candidate list also contains curiosities ("Die", "Für"), so it
needs a review and must not be applied automatically. In other languages mainly proper names are affected (pl "warszawa"
is stored in lower case and not tagged as a proper noun); their candidate lists contain function words too.

### 2.4 Size
Explicit form rows do not scale: Finnish would need 2.4 million, Russian 1.3 million. Patterns do. Measured without
feature tags, so the real number of patterns will be higher:

| Language | Lexemes | Patterns, suffix only | Patterns, prefix + stem + suffix |
|---|---|---|---|
| fi | 89,268 | 1,202 | not measured |
| ru | 111,481 | 2,100 | not measured |
| pl | 48,927 | 5,045 | 1,373 |
| cs | 29,190 | 3,588 | 1,552 |
| de (verbs only) | 3,677 | 2,535 | 833 |
| sw | 2,959 | 2,956 | 112 |

A suffix-only pattern fails for languages with prefixes and for German participles ("gemacht"). The prefix belongs in.

### 2.5 Delivery
- All app versions load the pack from `main` (`LanguagePackCatalog`, raw GitHub URL).
- F-Droid currently suggests 1.5.48. Its `LanguagePackInstaller` is identical to today's and skips unknown zip entries;
  `LanguagePackInstallerTest` covers that ("install ignores unrelated entries").
- `LanguagePackInstaller.readVersion` reads only the first two lines of `version.txt`, so a third line is safe.
- Updates are detected by version number only. An equal version gives no hint, and a repeated import is refused as
  "already current". That is the gap behind decision 2.

### 2.6 Learned Words
An update never deletes them (`DictionaryLoader.loadStores` reseeds only the stock tables). The exceptions today:
`purgeLearnedCoveredByBundled` (exactly the same surface is now in stock, not edited by the user), the expiry setting
(default: never), and removing a language (`language-removal-learned-words-warning.md`).
**Trap:** `SqliteDictionaryStore.onUpgrade` drops all tables including the learned ones. It has never run, because
`DATABASE_VERSION` has always been 1.

---

## 3. Design

### 3.1 Data model
- **Lexeme:** lemma in its true casing, part of speech, inherent features (gender, plural-only, ...), source, flags.
  "Junge" (noun) and "jung" (adjective) are two lexemes.
- **Form:** a surface in its true casing plus one or more feature bundles ("Kindern" = dative plural).
- **Variants:** several forms may share one bundle ("Tags"/"Tages"). Flags mark archaic, rare and colloquial forms.
- **Features are data.** The vocabulary follows UniMorph naming (`N;DAT;PL`). The code knows no language-specific list; it
  only checks whether a bundle contains the requested features.
- **Determiners and pronouns** are lexemes too. Their forms carry case, number and gender, and additionally which adjective
  type they require ("dem" → weak, "einem" → mixed). An adjective without a determiner is strong.
- **Verbs:** person, number, tense, mood, participles, infinitive, imperative, and the zu-infinitive of separable verbs.

### 3.2 Storage
- A **pattern** is a list of cells: prefix, suffix, feature bundles, flags. A lexeme stores its stem and its pattern.
  A form is prefix + stem + suffix.
- Irregular words simply get a pattern of their own.
- New tables `lexemes` (indexed by the lower-cased stem), `form_patterns` and `form_bundles`, created additively as in `ensureAdditiveSchema`. **`DATABASE_VERSION` stays 1.**
- **Form → lexeme:** split the word into every possible prefix/stem/suffix, look up the stems in one indexed query, keep
  the lexemes whose pattern contains that prefix/suffix pair. The patterns are loaded lazily.
- Confirmed in M1 with real tagged German data (§5). Limits: a lookup below 5 ms on the phone, and memory for the
  patterns below 5 MB for the largest language. The phone part is checked in M3, with
  the first real pack. If a limit is missed, the storage is
  revised here first; the query of §3.3 does not change.
- In memory the patterns belong in packed arrays with shared affix strings, not in one object per cell.

### 3.3 Query
In `DictionaryStore`, implemented by `SqliteDictionaryStore` and `InMemoryDictionaryStore`:

- `readingsOf(word)`: all word families a word belongs to, with the bundles it has in each.
- `formsOf(lexeme)`: the whole family.
- `forms(word, features)`: the matching forms of all its families.

The answer is always one of three: **no data** (the installed pack has no form layer), **unknown word**, or **a list** with
form, lexeme, bundles, flags and source. More than one entry means "ambiguous"; the caller decides. No call may ever
return a guess. This is the interface that M2 of `llm-integration.md` expects.

Forms generated on the device (M4 of `llm-integration.md`) are personal data: they go into a separate table that no
reseed touches, are merged into the answers with their own source, and never override stock data. That table and its
writing belong to that plan.

### 3.4 Data level
- `version.txt` gets a third line: the data level. Missing = 1. Packs with form data have level 2.
- `LanguagePackCatalog.Entry` gets `dataLevel`. The app has a constant for the highest level it understands.
- `InstalledLanguagesStore` records the level that was **really read in**: the smaller of the pack's level and the app's
  level. Old apps record nothing, which reads as 1.
- **Update available** = lower version **or** lower level than the catalog. This applies to both existing places:
  `LanguagePacksActivity.buildRow` and `LanguagePackCatalog.updateAvailableFor` (marker on the space bar). `buildRow`
  uses the shared function from now on instead of its own copy.
- **Import** accepts an equal version if the pack's level is higher than the recorded one. An older version stays refused.
- **Dismissed hints** (`suppressCatalogVersion`) also store the level, so an old dismissal cannot hide the new hint.
- **Reseed:** `DictionaryLoader.loadStores` also reseeds if the level in the store is lower than the installed one. The level
  is stored only after a complete seed.
- If a newer pack no longer contains a file, the old copy is deleted, so that data from two packs never mixes.
- English ships in the APK: its form data comes with the app, triggered by `BUNDLED_DICTIONARY_VERSION`.

| Case | Result |
|---|---|
| Old app, new pack | works as today, form data skipped |
| Then the app is updated | "update available", also with the same version; import accepted |
| New app, old pack, never updated | works as today, `no data` for form queries |
| New app, new pack | complete |
| Pack with a higher level than the app understands | known part is used; a later app version offers the update |

### 3.5 Pack format
- New optional zip entry `forms.tsv`: a header line with the format number, then three sections in this order: bundle sets,
  patterns, lexemes. The exact format is documented in `dictionaries/word_forms.py`.
- `dict.tsv` and `bigram.tsv` keep their formats. The `lemma` column stays filled with the single best link, because old
  app versions and today's consumers use it.
- If `dict.tsv` ever has to change incompatibly, the new app gets a new zip name and the old zip stays as it is. A
  separate branch is not needed.

### 3.6 What does not change by itself
- **New forms do not automatically become `words` rows.** Rare forms there change autocorrect. A form enters `words` only
  if it is attested in the corpus or clearly common.
- **Today's lemma consumers stay as they are until M4:** the same-family veto (D-404 (Learned Flooding: Three-Tier Plan)),
  the family ranking of D-590 (Lemma-Family Ranking), and the learned-word linking.
- `GenitivePromotion` and `genitiveCaseKeys` are removed by `llm-integration.md`, not here.

---

## 4. Sources and licence

| Order | Source | Use |
|---|---|---|
| 1 | Wiktionary via kaikki.org, native edition where it exists | main source, now with all features |
| 2 | A second source per language | cross-check; fills gaps only where source 1 is silent |
| 3 | Compounds via their last part ("Hauptwert" like "Wert") | only with a check, marked as derived |
| 4 | LLM | not for stock data |

- **Second source for German:** `german-pos-dict` by LanguageTool, CC BY-SA 4.0 according to its `LICENSE` and `pom.xml`
  (https://github.com/languagetool-org/german-pos-dict).
- **Other languages:** UniMorph is a candidate. Its licence and origin are checked per language; data derived from the same
  Wiktionary is no independent check.
- **Licence rule:** only sources compatible with the data licence CC BY-SA 4.0. No NC or ND, no unclear origin. If the
  licence cannot be proven at the source itself, the source is not used. Every source gets its entry in `CREDITS.md` in
  the same commit.
- **Compounds:** the naive split produces nonsense ("Süddeutschland" → "Schland"). Required: a known first part, a plausible
  joint, a head with a minimum length, and matching gender where it is known.
- **Downloads:** each file is announced with name, source and size and needs the user's approval. Raw dumps are never
  committed (`.gitignore`: `dictionaries/*/*.jsonl`; the compressed files need the same protection). They are read as a
  stream.

---

## 5. Milestones

### M1 — tools and format, with German data
- Shared extractor `dictionaries/extract_forms.py`: reads a dump as a stream and writes lexemes and forms with features.
  What differs per language is configuration in the language folder, not a copy of the script.
- Shared pattern builder, `forms.tsv` writer and reader, and a check that rebuilding all forms from the patterns gives
  exactly the extracted forms.
- Measure size, lookup time and memory (§3.2).
- Extend `dictionaries/quality_gate.py`: every pattern reference resolves, no empty forms, no unknown features, every
  `lemma` in `dict.tsv` agrees with the form layer or is listed as an exception.
- **Gate:** the limits of §3.2 are met.

**Implemented 2026-12-24.** Source: `de-extract.jsonl.gz` (310 MB, dump of 2026-10-30, sha256 `39ea5598…bf24c5`).
- `dictionaries/extract_forms.py` with `dictionaries/de/forms_config.json`, `dictionaries/word_forms.py`, 19 tests in
  `dictionaries/test_word_forms.py`. Raw dumps and intermediate files live in `dictionaries/dumps/<code>/` (ignored by Git).
- Extracted: 120,791 nouns, 17,115 names, 17,756 adjectives, 14,422 verbs and the pronouns, articles and numerals.
- For the lemmas in `dict.tsv`: 40,435 lexemes, 1,879 patterns, 236 bundle sets. `forms.tsv` has 1.07 MB, 0.26 MB
  compressed. Rebuilding all forms gives exactly the extracted ones.
- The size estimate of §2.4 for explicit rows was 6.7 MB more database; it is now 2.2 MB.
- Lookup in SQLite on the PC, including the split: median 0.15 ms, maximum 0.43 ms, at most 96 rows read.
- Larger languages, from today's untagged tables: ru 111,481 lexemes, 1,846 patterns, 8.2 MB database; fi 89,268 lexemes,
  1,112 patterns, 4.9 MB. Lookups are as fast as for German.
- **Not measured yet:** time and memory on the phone (M3), pattern counts of the other languages with features (M6).
- `quality_gate.py` checks the form layer as soon as a `forms.tsv` lies next to `dict.tsv`. For today's German dictionary it
  would report 848 contradicting lemma links; 18,277 inflected words have no link. That is the baseline for M3.
- `forms.tsv` is generated but not yet part of the pack. That happens in M3.

**Known gaps for M3:**
- 462 verbs have only the short table, mostly reflexive ones ("schämen"): first person plural and others are missing.
- Two-word forms are left out on purpose: "fahre ab" would link "fahre" to every prefix verb. "Am größten" has no entry
  either, but the form "größten" exists.
- "zwei" and similar numerals, whose table shows whole phrases ("zweier Dinge"), have no forms.
- Rare lexemes compete with common ones: "Teufel" and "Junge" are surnames too, "Tag" exists three times. Every lexeme
  needs a rank by frequency, otherwise a query reports ambiguity where nobody sees any.

### M2 — app foundation
- Data level (§3.4), additive tables, streaming seed, the query (§3.3).
- `onUpgrade` must no longer drop personal tables (learned words, bigrams, trigrams, blacklists). Covered by a test, even
  though the version is not raised.
- Nothing uses the new data yet, so typing does not change.

**Implemented 2026-12-24.** Full suite 2,774 tests, 0 failures.
- `WordForms.kt` (patterns and query), `WordFormsParser.kt`, `LanguagePackDataLevel.kt`; the query is part of `DictionaryStore`
  with both stores behind it.
- `InstalledLanguagesStore.updateAvailable` is the one answer for the language settings and the space bar.
- `onUpgrade` rebuilds only the stock tables.
- A broken `forms.tsv` is refused as a whole and never costs the dictionary: the store then answers `NoData`. The same holds
  while a reseed is running.
- `PackDataLevelPinTest` compares version and data level of every catalogue entry with its zip in `language-packs/`.
- Checked once with the complete German data on the PC: 20,000 words give exactly the answers of `word_forms.py`. Import
  1.0 s, median query 0.09 ms, 99 % below 0.45 ms, slowest 5.5 ms.
- The installer of 1.5.48 imports a pack with `forms.tsv` and data level 2 without problems and skips the new file.
- **For consumers:** the first query loads the patterns (55 ms on the PC). It must not run on the main thread.
- All packs still have data level 1. No update is offered until M3 to M7 deliver new ones.

### M3 — German pilot data
- Fix the test set and the baseline first (§7).
- Ship `forms.tsv` in the pack: `build_zip.py` (done); third line of `version.txt` and `dataLevel` in the catalogue with M7.
- Measure query time, import time and memory on the phone (limits in §3.2).
- Links: add missing ones, correct wrong ones. The best lemma per word follows the more frequent reading.
- Form layer for nouns, adjectives, determiners, pronouns and verbs, in this order.
- Compounds (§4).
- Cleanup of invented forms: a form is suspicious if it has no source, no bigram and was minted by a rule. Suspicious
  forms are checked against the second source, then removed. "Wiktionary does not know it" alone is not enough.
- Hidden capitalisation: review the 975 candidates, add NOUN where the noun is really used ("Junge").
- Vocabulary: common words that are missing ("Reißverschluss"), selected by frequency in a second corpus with a checked
  licence, not imported in bulk.
- Run the confusables scan again after every change to `words`.
- **Gate:** the targets of §7 are met. From here on `llm-integration.md` can work with German.

**State 2026-12-24.** Data in `dictionaries/de/`: `forms.tsv`, repaired `dict.tsv`; the published pack is unchanged. Tools:
`build_forms.py` (selection, compounds, variants, ranking), `repair_links.py`, `forms_evaluate.py`; the one-time German steps
are in `dictionaries/de/round_d688.py`.

| | before | after |
|---|---|---|
| Test set (1,062 questions), correct | 95.2 % | 99.2 % |
| of these: wrong form | 2.4 % (26) | 0.4 % (4) |
| Functions agreeing with the independent second source | N 99.1, ADJ 99.0, V 98.4 % | 99.7 % each |
| Rows in `dict.tsv` | 183,195 | 207,710 |
| Dictionary words the form layer explains | not available | 177,773 of 207,710 |

The second column of the third row was measured before the second source was used in the build, so it is the independent
figure; afterwards that source also decides which variant comes first.

- **Second source:** `german-pos-dict`, read by `second_sources.py` and `de/second_source.py`, compared by `de/cross_check.py`.
  It fills 2,273 word families Wiktionary lacks, orders variants, and marks genders it does not know as rare ("der Rolle").
- **Vocabulary:** 23,179 words added by `de/vocabulary_d688.py`: everyday words, inflected forms such as "könntest" and
  "bekommst", and finance, politics and IT at the user's request (`domain_words_d688.txt`). Frequencies from `wordfreq`.
  Decisions by hand are in `vocabulary_lists_d688.txt`. Left out: names, places and brands (the line of D-504 and D-610
  (Plain-Noun Noise Purge (de))), old spellings, slurs, sexual insults.
- **Undercounted everyday words:** 4,965 raised by `de/raise_d688.py` ("hast" 127, "müde" 28, "Feierabend" 12 before), towards
  the frequencies of `wordfreq` with weight 0.7. Nothing was lowered. `TypingComparisonTest` measures the effect on 120
  everyday sentences written for it (`german_typing_corpus.txt`); it only runs on demand:

| Everyday sentences | published 65 | new words | and raised |
|---|---|---|---|
| Letters until the word is among three chips | 3.91 | 3.77 | 3.59 |
| Words found after at most three letters, of 528 | 250 | 254 | 290 |
| Slips silently repaired, of 402 | 181 | 183 | 202 |
| Slips silently turned into a wrong word | 36 | 35 | 32 |
| Correct words silently changed | 5 | 1 | 0 |

  The weights 0.3, 0.5 and 1 were compared too. At 1 the letters drop further, but more slips become a wrong word again. The
  sentences also led to some corrections of the data, so the figures are slightly optimistic.
- **"dein" was missing altogether:** D-610 (Plain-Noun Noise Purge (de)) had removed its row, tagged NOUN,OTHER. It is back, and
  its forms have realistic frequencies.

- **Test set:** `dictionaries/de/forms_testset.txt`. Lemmas drawn at random and stratified, plus a hard section. The answers
  were written down by the planning session from its own knowledge, before looking at the data. **Nobody else has checked them
  yet**; a spot check by the user is welcome.
- **Per part of speech:** nouns of the frequency ranks 1 to 2,000 100 %, 2,000 to 9,000 98.4 %; verbs 100 %; adjectives
  95 to 100 %; determiners, pronouns, numerals 100 %. The 4 wrong answers are comparatives of "armenisch" and inflected "rosa".
- **Links, first run:** 24,437 added, 4,548 changed, 663 removed. Two random samples of 130 new links each contained one mistake
  ("leider" → "Leid", now an exception).
- **Base forms:** 3,702 added whose inflected forms were already there ("jung", "heutig", "riesig", "edel").
- **Hidden nouns:** 127 rows, chosen by hand out of 666 candidates ("Junge", "Stamm", "Treffen", "Gewissen"). Left out on
  purpose: nouns next to a very frequent word ("Waren", "Sein").
- **Compounds:** 10,035. Checked against compounds the source knows itself: 96 % of the ones it splits get gender and forms
  right; it leaves about a third unsplit rather than guess.
- **Ranking:** surnames and hardly used homographs come last and carry a mark ("*RARE", "SURNAME"); within a family the usual
  form comes first.
- **Determiners and pronouns** are in the form layer, but deliberately not in the `lemma` column, which drives autocorrect.
- **Invented forms:** 2,366 removed with the user's approval, listed in `dictionaries/de/invented_forms_d688.tsv`. All of them
  had exactly the frequency the old rule scripts assigned, occurred in no bigram, and were unknown to a source that knows
  their lemma. Regular plurals of abstract nouns ("Kindheiten") and genitives were kept. The form layer did not change.
- **Checks:** full app suite green with the new dictionary, quality gate passed, app and Python answer 20,000 words alike.

**Open in M3:**
1. Phone measurement of §3.2. A pack for it: `dictionaries/dumps/de/adaptkey-lang-de.zip` (not committed), version 65 with
   data level 2, so the new app accepts it over the installed version 65.
2. The 63 casus cases of the LLM session.

**Learned words (2026-12-24, done):** the user's export had 629 entries, all without a base form. 156 were in stock just the
same or with other categories, 205 with another capitalisation, 268 were missing.
- `dictionaries/de/learned_words_d688.txt` holds the selection, `learned_words_d688.py` builds the families: 680 rows for 242
  families, also completing those of words that were in stock already ("entsperrt", but not "entsperre").
- **105 stay out:** names of persons, places, companies and products, a few English words, slips and wrong spellings. The user
  had cleared the export of secrets; it stays in `dictionaries/dumps/` all the same.
- 23 rows had a wrong spelling or tag ("GiB" for "gib", "schaue" as an adjective, "Fest" and "Runde" missing as nouns).
- **Found on the way:** `vocabulary_d688.py` had taken "lecker" late and forgotten its forms ("leckere"). A second run added 149
  rows of this kind. The language sessions must run it until it finds nothing new.
- Test set unchanged at 99.2 %, quality gate passed. The typing comparison is unchanged but for one slip of 402 that is now
  left alone.

**Spelling and tags (2026-12-24, done, `dictionaries/de/casing_d688.py`):** found by the user in the editor: "Anfassen" was written
with a capital, "Cool" was a noun, "agentisch" was only OTHER.
- **Spelling:** a word that is a noun as well as something else has one row. Its spelling now follows 495,313 example sentences of
  Wiktionary (first words and the headword itself not counted). An infinitive is written small unless its noun is clearly more
  common ("anfassen", but "Leben"). 1,449 rows changed. The app offers both spellings either way.
- **Wrong noun tags:** 720 removed where no source knows the noun and the small spelling is the usual one ("cool", "toll").
- **OTHER told apart:** 21,032 words are now tagged as adjective or verb where the sources agree. No app code reads these two
  tags; they matter for the editor, and for matching learned words with stock.
- 90 links added, 23 corrected, since the right tags let `repair_links.py` find the family ("schwarzen" to "schwarz").
- **Side effect of the confusables check:** it compares words of the same case, so 50 silent pairs only became visible now. 19 words
  were raised; 31 rare, mostly foreign ones keep their capital and tags ("Vim" beside "vom").
- Test set 99.2 %, quality gate and full app suite passed, typing comparison unchanged but for one word each way.

**Readings, second round (2026-12-24, done):** the user's next findings ("Weg" as a verb, "Recht" as a name, "erhitzen" capitalised,
"id" small) showed that single corrections do not suffice, so `casing_d688.py` now derives all categories from the sources.
- 30,300 words with other tags. OTHER now means adverbs, pronouns, conjunctions and the like, no longer the adverbial use of
  adjectives. Nouns behind verbs are found ("Fetzen", "Sieb", "Scheiße" were only verbs).
- 319 spellings changed. An infinitive is only capitalised if its noun is far more common.
- `de/readings_pins_d688.txt` holds decisions made by hand, mostly the user's. "Much" and "za" were removed.
- 23 more invented forms removed ("gegreifbart"), of the kind approved before.
- "habe" got its noun at the user's request on 2026-12-25, although both spellings now take a place in the suggestions.
- On 2026-12-25 also "Steuerstundung", "PAB", names the user asked for (Habeck, Riester, PayPal, well-known language models and their
  companies) and the bigram "MSCI World". The procedure is described in the recipe `learned-words-intake.md`.
- Results unchanged: test set 99.2 %, quality gate and app suite passed, typing comparison one slip less repaired.

**Test packs** (`dictionaries/dumps/de/adaptkey-lang-de.zip`, not committed) need a new version each time, otherwise the app
answers "already current". The first two had 65, then 66 to 68, the latest has **69** (calibrated frequencies). The version published in M7 must be higher than the last
test pack, or the user's phone would refuse it.

**Missing everyday words (2026-12-26, D-696 (Dictionary Gaps), pack 76):** 14,950 words added, among them the uninflected ones ("drinnen"), which
`paradigms.tsv` lacks because it was extracted for inflection. `dictionaries/de/gap_words_d696.py` holds the selection; numbers, rules and
decisions are in the dictionary journal. 24 other languages followed the same day, see `doc/analysis/dictionary-gaps-languages.md`. The German form layer grew from 69,966 to 73,297 families, the test set stays at 99.2 %.

**Publication:** version, catalogue and the zip in `language-packs/` stay at 65 until M7. `DeploymentPinsTest` ties the three
together, and everything pushed to `main` reaches the users at once.

### M4 — switch today's consumers
- "Same family" becomes "shares a lexeme" for the veto of D-404 (Learned Flooding: Three-Tier Plan), the
  ranking of D-590 (Lemma-Family Ranking) and the learned-word linking.
- One consumer at a time, each measured before and after with the existing suggestion and autocorrect tests. A consumer
  that gets worse stays on the lemma column.
- Without form data the lemma column remains the fallback.

**Implemented 2026-12-25.** Measured over the complete German dictionary, not only with samples:

| Consumer | Result |
|---|---|
| Veto of D-404 (Learned Flooding: Three-Tier Plan) | switched: the lemma link **or** a shared lexeme protects. Of 849 known words autocorrect overrides, 12 are decided differently, mostly for the better ("sprächen" no longer becomes "Sprachen"; "gerat" no longer becomes "Gerät"). |
| Learned-word linking | switched: the form layer decides where it knows the word ("Häuser" to "Haus"), the endings remain for unknown words. Words it knows to be unrelated are no longer linked. |
| Ranking of D-590 (Lemma-Family Ranking) | **stays on the lemma column.** With all families a form inherits from the wrong one ("wies" from "wie"). Since M3 the column is filled from the same data with the single best link, and it costs no additional lookup per suggestion. |

**New consumer, found while measuring:** real forms that the word list lacks. The form layer knows 128,600 of them for German. In a
sample of 12,000, autocorrect silently replaced 771 ("neurotischem" by "neurotischen", "aufgebäumt" by "aufgeräumt"); now none.
- The same holds for automatic splitting ("auswichen") and for the correction by touch position without strong evidence.
- Price in the typing comparison: 1 of 402 slips is no longer repaired ("muttre", an imperative of "muttern"); the intended word
  stays in the suggestions. All other values are unchanged.
- For the other languages this matters more than for German, whose verb endings were already protected by a rule.
- `store.isUsualForm` skips hardly used homographs and forms with a usage mark. The patterns are loaded in the background right after the
  dictionaries, so no key waits for them.

### M5 — procedure and ledger
- Write the five classes of §8 into `dictionaries/quality_ledger.tsv` and the Language Contribution Guide, with what the
  pilot taught. Correct the collision rule in the guide's Q03 section: existing rows are linked, not skipped.
- Book German. Write the brief for the language sessions (§6).

**Implemented 2026-12-25.** Q19 to Q24 are in the ledger, all still at `-`; the guide has one section for the six, which is also the
brief. German is booked in M7 together with the catalogue, since `PackQualityLedgerTest` ties the ledger to the published quality.

### M6 — the other 31 languages
See §6.

**First round for all languages, 2026-12-25.** One tool chain instead of 31 single solutions: `forms_common.json` plus a small
`<code>/forms_config.json`, and `language_round.py <code>` for the whole round. It can be repeated at any time from the untouched
starting dictionary.

| Language | Rows before → after | Word families | Forms file | Lowered / raised | Words added | Names | Links added / changed / removed |
|---|---|---|---|---|---|---|---|
| az | 651,702 → 651,728 | 4,523 | 2.85 MB | – | 29 | 0 | 281 / 9077 / 218 |
| bs | 185,506 → 188,693 | 16,309 | 0.41 MB | 21833 / 8620 | 3189 | 697 | 2094 / 2084 / 447 |
| cs | 521,940 → 522,474 | 32,014 | 0.90 MB | 198700 / 31595 | 537 | 26032 | 1491 / 2205 / 532 |
| da | 208,383 → 208,518 | 18,611 | 0.40 MB | 15913 / 4864 | 137 | 83 | 405 / 3591 / 807 |
| el | 154,338 → 156,750 | 28,245 | 2.26 MB | 8192 / 10052 | 2412 | 1797 | 6663 / 1213 / 558 |
| en | 88,820 → 88,811 | 48,455 | 0.80 MB | 24678 / 8758 | 0 | 0 | – |
| es | 419,571 → 419,785 | 43,145 | 1.15 MB | 89164 / 19530 | 216 | 58 | 982 / 1409 / 1229 |
| et | 301,216 → 301,237 | 5,592 | 0.59 MB | – | 25 | 220 | 802 / 4738 / 170 |
| fi | 2,537,125 → 2,543,269 | 107,096 | 3.16 MB | 823841 / 58498 | 6150 | 2601 | 8140 / 64598 / 3402 |
| fr | 373,700 → 374,362 | 72,296 | 1.67 MB | 94290 / 14788 | 665 | 1795 | 1281 / 1181 / 963 |
| hr | 248,453 → 251,579 | 18,234 | 0.47 MB | 18823 / 9107 | 3129 | 945 | 2160 / 2408 / 474 |
| hu | 985,299 → 986,301 | 34,701 | 6.38 MB | 25126 / 9647 | 1007 | 1575 | 17283 / 7694 / 418 |
| id | 209,225 → 209,888 | 8,961 | 0.16 MB | 10260 / 5855 | 665 | 0 | 140 / 553 / 1248 |
| it | 613,988 → 614,089 | 34,930 | 1.20 MB | 174424 / 23066 | 107 | 738 | 479 / 1469 / 1016 |
| lt | 180,032 → 181,740 | 7,403 | 0.92 MB | 28703 / 5844 | 1709 | 331 | 2424 / 2206 / 141 |
| lv | 150,796 → 151,052 | 7,740 | 0.30 MB | 19769 / 8323 | 258 | 165 | 468 / 16828 / 913 |
| ms | 82,409 → 82,610 | 417 | 0.01 MB | 8321 / 2900 | 203 | 0 | 166 / 1 / 0 |
| nb | 250,821 → 251,024 | 18,871 | 0.37 MB | 123925 / 15291 | 211 | 121 | 155 / 1736 / 653 |
| nl | 715,368 → 715,736 | 112,902 | 2.77 MB | 199695 / 15338 | 373 | 2629 | 433 / 2968 / 998 |
| pl | 884,720 → 886,560 | 59,784 | 2.85 MB | 256283 / 45033 | 1871 | 16505 | 6603 / 11349 / 2686 |
| pt | 558,148 → 558,622 | 45,104 | 0.96 MB | 142747 / 12192 | 481 | 7399 | 13740 / 1243 / 529 |
| ro | 437,905 → 438,027 | 49,662 | 1.12 MB | 28547 / 4421 | 127 | 181 | 2875 / 7700 / 1134 |
| ru | 1,581,888 → 1,582,276 | 130,946 | 4.20 MB | 226995 / 40577 | 388 | 82294 | 2925 / 5231 / 840 |
| sk | 184,403 → 184,597 | 9,986 | 0.31 MB | 15908 / 5768 | 196 | 1052 | 625 / 8112 / 1163 |
| sr | 315,689 → 315,744 | 18,087 | 0.65 MB | 10849 / 10627 | 55 | 786 | 127 / 1872 / 420 |
| sv | 521,823 → 523,329 | 46,675 | 0.95 MB | 255242 / 31245 | 1508 | 1044 | 1156 / 3329 / 610 |
| sw | 52,979 → 53,045 | 6,063 | 0.17 MB | – | 66 | 0 | 301 / 765 / 50 |
| tl | 53,745 → 54,505 | 2,774 | 1.03 MB | 12084 / 3203 | 761 | 0 | 1341 / 148 / 37 |
| tr | 706,502 → 706,984 | 51,530 | 5.20 MB | 53875 / 14717 | 485 | 857 | 1306 / 17831 / 654 |
| uk | 606,723 → 611,569 | 26,122 | 1.35 MB | 278593 / 30332 | 4846 | 52 | 10037 / 22844 / 3218 |
| uz | 215,306 → 215,322 | 2,721 | 0.75 MB | – | 18 | 0 | 5 / 300 / 6 |

The app reads all files; a query takes a few microseconds on the PC (99 % below 0.2 ms). Full suite: 2,826 tests, 0 failures. Not measured:
on the phone, and typing in any language but German.

**What the round found, besides the planned classes:**
- **The most frequent words were missing in many dictionaries.** Norwegian had no "det, en, at, du", Croatian no "da, se, su", Lithuanian
  no "ir, tai, bet", Malay no "yang, dan, itu", Portuguese no "do, da, no, se", Ukrainian no "я, є, має". Croatian and Bosnian also
  lacked some 3,000 central words such as "crkva" and "policija". The cause was not looked for; presumably a filter of the first build.
- **Frequencies were wrong** (new class Q25): furniture of Wikipedia at the top, forms generated by earlier rounds with a share of their
  base form's frequency, everyday language far too low. Checked with German, the only language with a typing test: 7 more slips
  repaired (207 of 402), 2 more turned into a wrong word (34), words appear after 3.53 instead of 3.60 letters.
- **Many old links were nonsense:** Slovak "ženy" (women) to "aba", Danish "har" (has) to "brygge", Italian "è" (is) to "arrancare".

**Decisions of the round:**
- No names are added (standing decision). Existing rows that are names got their tag, so that they are capitalised.
- Invented forms are only removed in Polish. In Ukrainian and Spanish the automatic list contained real words. The calibration takes
  these forms out of the way anyway, since their frequency drops to nearly nothing.
- English keeps its hand-made vocabulary, links and tags. It got word families, corrected frequencies, and lost its German leftovers.
- A form whose function the source does not tell is stored with `UNSPEC`: it protects from autocorrect, but answers no question.

**Known limits:**
- Nobody who speaks these languages has checked them. No second independent source was used except wordfreq for the frequencies.
- Azerbaijani, Estonian, Swahili and Uzbek have no frequencies to compare with.
- Small sources: Malay (hardly any inflection data), Slovak, Lithuanian, Latvian, Estonian verbs, Tagalog nouns. Croatian, Bosnian and
  Serbian verbs lack their finite forms in the source. **Solved by the second round, except Tagalog nouns.**
- Finnish possessive forms are left out because of their number.
- Croatian and Bosnian may have kept a few Serbian spellings, and the other way round.
- `bigram.tsv` still has pairs with words that are not in the dictionary. `build_pack.py` leaves them out when it builds a pack.

**Second round, 2026-12-25: more sources, and an independent examination.** `treebank_check.py` asks real sentences annotated by hand
(Universal Dependencies): is the base form known, does it have this form, and with this function? It showed that the first round had read many
tables wrongly or incompletely. `more_sources.py` and `more_tables.py` now run after `extract_forms.py` in every round.

Share of the words whose base form is known that also have the right function, in percent:

| Language | Nouns before → after | Verbs before → after | Adjectives before → after | Base forms known (N/V/ADJ) before → after |
|---|---|---|---|---|
| hr | 99 → **100** | 17 → **100** | 95 → **100** | 87/91/64 → 96/95/74 |
| sr | 99 → **100** | 7 → **99** | 94 → **99** | 88/90/63 → 99/97/75 |
| lv | 100 → **100** | 69 → **100** | 89 → **98** | 66/50/58 → 88/84/74 |
| et | 97 → **98** | 95 → **97** | 83 → **88** | 57/86/50 → 78/93/66 |
| sk | 50 → **98** | 41 → **98** | 82 → **90** | 54/36/37 → 90/81/78 |
| lt | 99 → **99** | 51 → **86** | 95 → **92** | 69/56/60 → 88/78/77 |
| cs | 86 → **100** | 84 → **99** | 68 → **80** | 87/74/80 → 92/87/87 |
| pl | 88 → **99** | 98 → **97** | 89 → **93** | 94/82/77 → 96/95/78 |
| ru | 94 → **97** | 36 → **86** | 97 → **94** | 94/99/70 → 95/99/73 |
| fr | 97 → **98** | 67 → **98** | 47 → **99** | 90/100/96 → 91/100/97 |
| it | 98 → **98** | 71 → **85** | 42 → **95** | 80/96/92 → 90/98/97 |
| es | 100 → **100** | 90 → **100** | 24 → **84** | 89/99/82 → 96/100/94 |
| pt | 99 → **99** | 99 → **99** | 32 → **99** | 94/99/92 → 94/99/92 |
| ro | 88 → **98** | 66 → **98** | 55 → **98** | 94/99/89 → 94/99/89 |
| nl | 93 → **99** | 77 → **100** | 92 → **96** | 74/75/78 → 76/77/91 |
| da | 96 → **97** | 87 → **97** | 35 → **94** | 71/93/64 → 71/94/67 |
| nb | 97 → **100** | 96 → **96** | 80 → **95** | 74/97/74 → 74/97/74 |
| sv | 98 → **98** | 100 → **100** | 65 → **88** | 81/98/71 → 81/98/71 |
| el | 95 → **96** | 70 → **89** | 96 → **96** | 92/79/73 → 93/87/82 |
| hu | 70 → **96** | 3 → **82** | 82 → **82** | 78/82/66 → 78/82/66 |
| tr | 39 → **82** | 10 → **59** | 76 → **83** | 92/95/1 → 94/95/40 |
| az | 54 → **87** | 36 → **42** | 0 → **0** | 56/42/15 → 74/77/15 |
| uz | 50 → **75** | 36 → **57** | 1 → **1** | 57/57/32 → 57/57/32 |

The treebanks are only read, nothing of them is shipped, except the training parts of the Slovak and Lithuanian ones; those two are
examined with the other parts. Some of the remaining gap is naming (a treebank calls the Turkish aorist a present), abbreviations and
misspellings in the texts. Greek, Hungarian, Turkish, Uzbek and Azerbaijani have small or special texts. Not examined: Malay, Indonesian,
Swahili, Tagalog and Bosnian. German reached 98 % for all three without a change. English was only measured.

- **New sources**, all compatible with F-Droid and CC BY-SA 4.0 (`CREDITS.md`): hrLex and srLex, Tēzaurs.lv, Wikidata lexemes, MALINDO Morph, two
  treebanks, and the English Wiktionary for languages whose main source is their own edition.
- **Rejected because of their licence:** the Slovak morphological database ("solely for research purposes"), MorfFlex SK and the Slovak UniMorph
  file made from it (non-commercial), UniMorph Tagalog and Uzbek verbs (taken from books).
- **What was wrong:**
  - An own Wiktionary edition leaves out every form that looks like the headword: Czech "práce" had no genitive "práce". Which functions
    that concerns is learned from the words the English edition has too (at least 98 % right on at least 30 of them).
  - Azerbaijani lost every word with "ə", because the letter was missing in the pattern of allowed letters.
  - Slovak, Lithuanian, Tagalog, Hungarian and Romanian tables arrive without their functions, and the Turkish verb table names the
    wrong person. They are read by their place, or conjugated by rule.
- **Inflection by rule** (`GROWTH`): only what is regular, compared with the printed tables first: Lithuanian verbs 99 %, Slovak verbs
  99.8 %, Lithuanian nouns 99.1 % agreement, where most of the rest are mistakes of the tables.
- **Names of functions** beyond the common ones are in `MORE_FEATURES` of `extract_forms.py`: owner suffixes `PSS1` to `PSS3P`, reported speech `QUOT` and
  `EVID`, obligation `DEB` and `NEC`, Tagalog aspects and focus.
- **Everyday words:** many first and second persons were missing, since Wikipedia hardly has them: Croatian "šaljem" (I send), Latvian
  "zinu", Lithuanian "suprantu".
- **Sister languages:** a word five times more common in the other lexicon is not added to Croatian or Serbian.

**Known limits of the second round:** Estonian compounds are derived (95 % right on compounds the source knows). Tagalog has functions only where the
table names them. Uzbek and Azerbaijani adjectives have no entry, since they do not inflect. Nobody who speaks these languages has checked them.

**User decision, 2026-12-25:** the user speaks none of these languages and cannot test them. A check by speakers is therefore no condition for
publishing; the measurements above and the app tests have to suffice, and corrections come from users afterwards.

**German determiners, 2026-12-25** (requested by the LLM work): "am, im, zum, zur, vom, beim, ins, ans, aufs, fürs, durchs, übers, ums, unterm, vorm" are
word families of their own (`DET`, `DEF;ART;GOV.WEAK`) with the case and gender they contain. `GOV.WEAK` also for "manch", "solch", "beide", "sämtlich";
`GOV.MIX` for "irgendein"; the new `GOV.STR` for "einige", "mehrere" ("einige alte Häuser"). "viel" and "wenig" get none: they are inflected
like adjectives and leave the ending to what stands before them ("viele alte", "die vielen alten"). The mark is one per word family, so it does not
show that uninflected "manch" and "solch" ask for a strong adjective, that usage varies after "manche", and that "einigem" often takes a weak one.
Test pack 70.

**Articles and contractions of other languages, 2026-12-25** (user request). `extra_paradigms.tsv` of Italian, Portuguese, French, Spanish, Greek, Romanian and
Dutch lists the articles by hand, and the words a preposition and an article have merged into ("della", "nas", "aux", "del", "στην", "într-o"), one word
family per preposition; Portuguese also with "deste, nessa, àquele". A determiner in that file replaces what the source says about its words as determiners.
Gender, number and (Greek, Romanian) case agree with the treebanks in 99.9 to 100 % of 14,573 places; before, in 9 % (Portuguese) to 72 % (Greek),
Romanian was right already. Dutch could not be measured. Not included: forms with an apostrophe ("dell'", "l'"), since the dictionaries do not have them.
Possessives and the like got the missing function of their base form ("mio"). `PLONLY` (no singular) was also on nouns whose singular had been added later, in Spanish,
Italian and Dutch on tens of thousands; it is removed there. Test packs 71.

**Words with an apostrophe, 2026-12-25.** To the keyboard the apostrophe belongs to the word, but Wikipedia extraction and wordfreq cut "c'est" and "dell'acqua" in two.
French and Italian therefore knew none of these words, and autocorrect damaged correct ones ("n'a" to "na", "d'un" to "dun", "c'è" to "chè"). **The published packs
still do that.** `apostrophes.py` counts them in the sentences of Tatoeba (CC BY 2.0 FR) and wordfreq, adds regular combinations with a low
frequency, and writes `apostrophe_words.tsv` (French 10,124, Italian 15,509) and `apostrophe_pairs.tsv`; fragments such as "qu" and "n" went down.
Measured with the app's own suggestion code on 250 random sentences each (from Tatoeba too, so slightly optimistic):

| | French before → after | Italian before → after |
|---|---|---|
| Letters until the word is among three chips | 3.68 → 3.22 | 3.85 → 3.73 |
| Correct words silently changed | 16 → 3 | 15 → 10 |
| Slips silently repaired | 262 → 302 of 659 | 384 → 394 of 727 |
| Slips turned into a wrong word | 64 → 66 | 53 → 53 |

**Third round for weak languages, 2026-12-25.** Right function of known words in the treebanks: Uzbek nouns 75 → 92, verbs 57 → 76, adjectives 1 → 94;
Azerbaijani verbs 42 → 64; Turkish nouns 83 → 90, verbs 61 → 67; Finnish nouns 91 → 94; Hungarian verbs 83 → 90; Italian verbs 91 → 95. Turkic nouns are
declined by rule (97 to 98 % agreement with the printed tables) and taken from the dictionary only with at least three to six forms in real use. Finnish nouns got the
owners "my" and "his, her, their" in the singular; the others are left out because of the size. Test packs 72 for the ten languages changed.

**Fourth round, closing the gaps, 2026-12-25.** The five unmeasured languages have been measured, the weakest verbs completed.

| | Nouns known | right | Verbs known | right | Adjectives known | right |
|---|---|---|---|---|---|---|
| tr | 94 → 95 | 90 → **93** | 95 → 95 | 81 → **89** | 40 → **90** | 86 → 89 |
| az | 74 → 74 | 87 → 87 | 77 → 77 | 65 → 68 | 15 → **55** | 0 → 35 |
| tl | 0 → **64** | 100 → 100 | 54 → **78** | 68 → **88** | 2 → **65** | 100 → 100 |
| sw | 51 → **88** | 54 → **99** | 40 → **68** | 95 → 91 | 46 → **77** | 5 → **100** |
| id | 75 → **90** | 100 → 100 | 98 → 98 | 96 → 96 | 2 → **83** | 100 → 100 |
| ms | 34 → **78** | 100 → 100 | 92 → 92 | 93 → 93 | 0 → **69** | 100 → 100 |
| bs | 98 → 98 | 100 → 100 | 97 → 97 | 99 → 99 | 84 → 84 | 99 → 99 |

How to read it: "known" is the share of all words of that kind that have an entry, "right" the share of the known ones with the right function. Tagalog and
Swahili have treebanks of their own after all (NewsCrawl, OPUSGV). Bosnian is measured with the Croatian and Serbian treebank, Malay with the Indonesian
one, in both cases only on words their own dictionary has. The Azerbaijani treebank writes dialect ("olacax", "alıp"), so its number cannot rise much.
A Tagalog treebank word that is unknown is mostly English ("report, team"), which is left to the English dictionary on purpose.

- **Turkish and Azerbaijani verbs** are now conjugated completely by rule (94.7 % agreement with the printed Azerbaijani tables, whose vowels are partly
  wrong: "oxumayacağımuz"): condition of every tense, perfect, "can" and "cannot", converbs, all participles with owner and case. Passives stay verbs of their
  own, as in Turkish dictionaries; the check now knows that. Of the tables only what the rule does not cover stays, so verbs share their patterns:
  `forms.tsv` shrank from 7.1 to 4.2 MB (Turkish) and from 6.7 to 2.3 MB (Azerbaijani). Turkic nouns also have the case "with" (`INS`).
- **Swahili** verbs by rule with all tenses, negation, relative (`REL`) and attested objects (`ARGAC...`); nouns have their singular, adjectives their number.
- **Tagalog** verbs by rule from the root, taken only if at least two of the four aspects occur; the linker "-ng" is `LNK`. The names of roots, and which
  verbs are done to somebody, come from the training part of the treebank.
- **Nouns and adjectives without any other form** have an entry in Indonesian, Malay, Swahili and Tagalog, adjectives also in Turkish and Azerbaijani.
- **Copied frequencies, an old mistake found on the way:** in the four languages wordfreq does not know, forms from Wiktionary tables stood at the frequency
  of their base form (Swahili "kuweni" at 2.9 million). Words that are in no word pair now go to the end: Azerbaijani 141,840, Uzbek 48,952, Estonian 42,774, Swahili 11,822.
  Letters until the wanted word is among the three most frequent (`suggestion_effort.py`, Tatoeba): Swahili 3.79 → 3.39, Azerbaijani 4.25 → 4.19,
  Estonian 3.49 → 3.45, Uzbek 4.87 → 4.85. **The published packs still have the mistake.**
- **In the app** (an exception to section 6, asked for by the user): Turkish names with an ending, and "I" and "İ" looked up the Turkish way. Before,
  "Irak" was unknown and would have become "orak". Tested with 200 name forms from Tatoeba: none is changed any more, 198 are recognised.

**Still open after the fourth round:** Finnish declined participles belong to the participle, not the verb.

### M7 — bundling and publication
- Build the packs with `build_pack.py <code> <version>`. English comes with the app: raise `BUNDLED_DICTIONARY_VERSION`.
- Merge the branch `dictionary-languages`. Then ledger, catalogue (version, quality, core-missing set, data level), `CREDITS.md`, zips. Checksums too if
  `catalog-checksum-verification.md` has landed by then.
- Compatibility check with the installer of 1.5.48 (last F-Droid version) and 1.5.61: import of every new pack, then
  update to the new app, then the hint and the import with an equal version.
- Phone: load time and memory with the largest packs (ru, fi, uk, pl, it).

**Implemented 2026-12-25.**
- Merged into `main` with version 1.6.3, no conflicts, full suite green.
- All 31 packs have version **74**, above every test pack, and data level 2; English is version 8. No checksums, `catalog-checksum-verification.md` has not landed.
- **Ledger:** Q20 (form layer) for all 32. Q19 (links) for all but English. Q21 (invented forms) only for German and Polish, the only ones whose list was
  reviewed. Q22 (hidden readings) where names were looked for, so not for Azerbaijani, Indonesian, Malay, Swahili, Tagalog and Uzbek. Q23 and Q25 not for Azerbaijani,
  Estonian, Swahili and Uzbek, which have no second corpus; Q23 not for English either. Q24 only for German.
- **Old apps:** the installers and parsers of 1.5.48 and 1.5.61 themselves were run on all 31 new packs: version read, installed, every row of words and pairs accepted, 
  `forms.tsv` skipped. The new app then offers the same version again, because the data level is missing (`LanguagePackCatalogTest`).
- **Phone:** the Russian pack, the largest one, was imported by the user: "Lief zügig." Memory was not measured.

---

## 6. The language sessions

- **One language at a time.** The next one starts when the previous result has been
  checked, so that each finding helps the next language. Since 2026-12-25 this happens in the dictionary session itself.
- **Separate from the app work (user decision, 2026-12-25).** The languages are worked on in the Git worktree
  `../adapt-key-dictionaries` on the branch `dictionary-languages`; the app goes on in the main checkout on `main`. Half-finished
  data therefore never reaches a build, a test run or a push of the app.
- **On that branch only** `dictionaries/`, `CREDITS.md`, this plan and the dictionary journal are changed, for English also
  `app/src/main/assets/en/`. App code, catalogue, zips and version stay untouched until M7, so that the merge has no conflicts. One exception on the user's
  request: the Turkish rules of the fourth round.
- **The raw dumps** lie in `dictionaries/dumps/` of both folders as hard links, so they take no extra space and removing the worktree
  does not delete them in the main checkout.
- **Each session does:** source and licence check, extraction with features, links, form layer, invented forms, hidden
  capitalisation and proper names, vocabulary, measurement before and after, quality gate.
- **Its result (in this plan) contains:** numbers before and after, sources with licence, which ledger classes were really done, which
  are not applicable and why, and what remains uncertain.
- **Nothing is pushed** before M7. Commits stay local.
- **English** additionally: remove the German leftovers listed at the end of `dictionaries/en/veto_victims_whitelist.txt`.
- **App tests after a data change** need `--rerun`: Gradle does not know that they read `dictionaries/` and otherwise reports
  the old result as successful.
- **On Windows**, run the scripts with `PYTHONUTF8=1`. Otherwise `quality_gate.py` stops when it prints samples with
  letters the console does not know (seen with Polish).

Order: languages with cases first, because the case engine gains most there. Sizes of the source dumps in MB (HTTP header,
2026-12-24):

| Group | Languages |
|---|---|
| Pilot | de 310 |
| Slavic and Baltic | pl 138, cs 40, sk 6, ru 309, uk 36, hr/bs/sr (shared dump, already on the disk), lt 9, lv 17 |
| Other languages with cases | el 116, fi 273, et 6, hu 55, tr 46, az 16, uz 2, ro 40 |
| Without noun cases | en 3,083, es 103, fr 737, it 44, pt 37, nl 135, da 12, sv 34, nb 12 |
| Little or different inflection | id 3, ms 6, tl 18, sw 8 |

Total about 5.6 GB, more than half of it English.

---

## 7. Measurement

- **Baseline first.** No data round starts before its starting values are recorded.
- **German test set:** about 300 lemmas, mixed by frequency and part of speech, checked by hand and not taken over from the
  build source. It includes homographs, weak nouns, variants and capitalisation pairs.
- **Targets for German** (form for a word plus features):

| Value | Target |
|---|---|
| Correct, nouns among the 10,000 most frequent | at least 98 % |
| Correct, adjectives and frequent verbs | at least 97 % |
| Wrong form delivered | at most 0.5 % |

  A wrong form is worse than a missing one.
- **Together with the LLM:** the 63 casus cases of the LLM session, before and after.
- **No regression:** suggestion and autocorrect tests, confusables scan, load time, memory.
- **Other languages:** a sample per language, compared with a second independent source where one exists. No session claims a
  check by a native speaker that did not take place. Without an independent source the note says so.

---

## 8. Quality ledger

The existing bookings stay valid: in the ledger the procedure counts, not the yield. The new work gets new rows. Ids and
weights are proposals and become final with the first commit (M5).

| Id | Weight | Class |
|---|---|---|
| Q19 | 3 | link repair: missing and wrong lemma links against the tagged source |
| Q20 | 5 | form layer: word families with features |
| Q21 | 3 | invented forms: minted forms without any evidence removed |
| Q22 | 2 | hidden readings: missing noun and proper-name readings behind a lower-case row |
| Q23 | 3 | vocabulary extension by frequency from a second corpus |
| Q24 | 3 | spelling and tags of words with several readings: "anfassen" small, "cool" no noun, OTHER told apart |

- All five start with `core` = `-`. As core classes, every pack that has not booked them yet would show the base-quality
  notice as soon as German books, including English, which has none today.
- Booked is only what was really done. "Not applicable" needs a written reason, for example a language without inflection for
  Q20.
- Catalogue values and `PackQualityLedgerTest` change in the same commit as the ledger.

---

## 9. Tests

- **JVM:** pattern round trip, form → lexeme with prefixes, umlauts and Cyrillic, several families, variants, all three
  answers of the query, broken lines in `forms.tsv`.
- **JVM:** every row of the table in §3.4, dismissed hints, interrupted seed, a pack without `forms.tsv` after one with it.
- **Robolectric:** learned words, blacklists and user edits survive a reseed and an `onUpgrade` run.
- **Data:** the quality gate and `quality_score.py --check` for every language.

---

## 10. Risks

| Risk | Answer |
|---|---|
| Too many patterns once features are added | measured in M1 before anything builds on it |
| Load time or memory with large packs | streaming seed as today, checked on the phone in M7 |
| More links weaken autocorrect | M4 switches one consumer at a time, with a comparison |
| Real words removed as "invented" | several independent signs required, lists reviewed before removal |
| Errors in languages nobody here speaks | second source, honest notes, conservative removal |
| 1.6.0 waits for 31 languages | consequence of the joint publication; the LLM work itself can go on after M3 |
| Two sessions edit the same files | only the planning session touches shared files |

---

## 11. Not part of this plan

- Case detection, chips and forms generated on the device: `llm-integration.md`.
- The warning when a language is removed: `language-removal-learned-words-warning.md`.
