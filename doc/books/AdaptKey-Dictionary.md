# AdaptKey — Dictionary Journal

The decision journal for the content of the dictionaries, for all languages: what went in or out, which rules exist, why, and what the
user decided. Started on 2026-12-25 with the German rounds of D-688 (Dictionary Word Forms). Earlier dictionary work is in
`AdaptKey-History.md`.

- **Append only.** A new round goes to the end. A later round may correct an earlier one, but the earlier entry stays.
- **What belongs here:** date, language, pack version, sources, numbers before and after, new rules and their reason, decisions,
  mistakes and what they taught, open points.
- **What does not:** complete word lists. They are in `dictionaries/<code>/`; name the file. The plan `dictionary-word-forms.md`
  holds the technical detail.
- **Private matters** (names, places, personal abbreviations from a user's export) never go here. Write "n private entries, see the
  private journal". That is `doc/private/AdaptKey-Dictionary-Private.md`, which Git ignores and which exists only on the
  maintainer's machine.
- **The procedure** for handling an export of learned words is the recipe `learned-words-intake.md`.

## Standing decisions

| Decision | By, since |
|---|---|
| No device may be left with an incomplete dictionary (data level) | user, 2026-12-24 |
| A licence must never endanger F-Droid | user, 2026-12-24 |
| Invented forms go, vocabulary growth is welcome | user, 2026-12-24 |
| All 32 languages get the same treatment, German first | user, 2026-12-24 |
| Finance, politics and IT count as everyday vocabulary | user, 2026-12-24 |
| A word that is a noun only by nominalisation is written small ("anfassen") | user, 2026-12-24 |
| OTHER means adverbs, pronouns, conjunctions and the like, not the adverbial use of an adjective | session, 2026-12-24 |
| No names of persons, places, companies or products, unless well known and asked for | D-504 and D-610; the exception by the user, 2026-12-25 |
| Everything published has version 65 until all languages are done; test packs count up from there | session, 2026-12-24 |

## German

| Pack | Rows | State |
|---|---|---|
| 65 | 183,195 | published |
| 65, first test pack | 208,539 | word families, new vocabulary, first learned words |
| 66 | 208,510 | spelling and categories, first round |
| 67 | 208,485 | categories derived from the sources |
| 68 | 208,507 | the user's additions; confirmed on the phone on 2026-12-25 |
| 74 | 208,507 | calibrated frequencies, contractions; built for publication with all languages |
| 75 | 223,445 | missing everyday words (D-696), test pack |
| 76 | 223,457 | the same with twelve words in today's spelling |

### 2026-12-24 — Word families and links

- Each word family now has its forms with case, number, gender, person and so on (`forms.tsv`), from German Wiktionary.
- **Why:** to a word and a case, the app must be able to find the right form. Before, a word only had a link to its base form, and
  many links were missing or wrong.
- 24,437 links added, 4,548 changed; 3,702 base forms added whose inflected forms were already there.
- 1,062 questions with answers written beforehand: 95.2 % right before, 99.2 % after. The answers have not been checked by a second
  person.

### 2026-12-24 — Invented forms removed

- 2,366 rows such as "Publikan", which old rule scripts had generated (`invented_forms_d688.tsv`). Approved by the user.
- **Lesson:** "Wiktionary does not know it" is not enough to remove a word. The rows also had the exact frequency those scripts
  assigned, stood in no bigram, and had a known base form.
- Later the same day 23 more of this kind ("gegreifbart").

### 2026-12-24 — Second source and vocabulary

- `german-pos-dict` as an independent second source, `wordfreq` for frequencies. Both are credited in `CREDITS.md`.
- 23,179 words added: everyday words, inflected forms, and finance, politics and IT.
- 4,965 everyday words raised, none lowered ("hast" from 127 to 3,425). The dictionary had been built from Wikipedia, which hardly
  uses the second person.
- Typing 120 everyday sentences: 3.59 instead of 3.91 letters per word, 202 instead of 181 of 402 slips repaired, no correct word
  changed any more (5 before).
- **Lessons:** "dein" had been missing since D-610 (Plain-Noun Noise Purge (de)), which had taken it for a noun. And "lecker" was
  reported as added although the selection had dropped it: look every named word up in the final file.

### 2026-12-24 — The user's learned words

- 629 entries: 156 in stock with the same spelling, 205 with other capitals, 268 missing. 164 of the missing ones are covered since,
  104 were left out (private entries among them, see the private journal).
- 680 rows for 242 families (`learned_words_d688.txt`). The export has no base forms, so the families were rebuilt from the sources.
- 23 rows were wrong themselves ("GiB" for "gib", "schaue" as an adjective).
- **Lesson:** "lecker" had come without "leckere". The vocabulary script has to run until it finds nothing new; that brought 149 rows.
- The editor now marks words that are in stock: D-691 (Learned-Word Stock Marks).

### 2026-12-24 — Spelling and categories, two rounds

- **Trigger:** the user noticed "Anfassen" with a capital, "Cool" as a noun and "agentisch" as OTHER; after the first round "Weg" as a
  verb, "Recht" as a name and "id" in small letters.
- **Cause:** the spellings came from Wikipedia, whose writers nominalise a lot, and the categories from an automatic tagger.
- **Rule:** 495,313 example sentences decide between the two spellings. The sources decide the categories. Decisions by hand have the
  last word (`readings_pins_d688.txt`).
- About 1,770 spellings and 50,000 categories changed in both rounds together, counting each change.
- **Lesson:** every reported word stood for a class. None of the existing checks had found these, because they look for damage, not
  for implausible categories. The class is now Q24 in the plan's quality ledger, for all languages.
- "Much" and "za" removed at the user's request.

### 2026-12-25 — Names and additions

- Names the user asked for: Habeck, Riester, PayPal, and well-known language models with their companies. Also "Steuerstundung", "PAB"
  and the bigram "MSCI World".
- "habe" got its noun reading. The session had advised against it, because both spellings now take a place in the suggestions of a
  very common word. The user decided for it.
- Pack 68 tried on the phone by the user: "Das neue Paket war jetzt super."

### 2026-12-26 — Missing everyday words (D-696)

- **Trigger:** a measurement for autocorrect. "drinnen" was missing and became "dringen", although it is four times as common.
- **Two causes:** `paradigms.tsv` has almost no uninflected words, because it was extracted for inflection; and the selection of D-688
  only took words from 100 occurrences per billion words.
- **Selection:** 15,060 words approved by the user, 14,950 added: 466 uninflected words, the rest participles, adjective forms, nouns and verb
  forms. The limit of 50 is deliberate: more words bring less and less and let more slips pass as real words.
- **Files:** `de/gap_words_d696.tsv` (the approved list), `gap_decisions_d696.txt` (what was changed or left out), `gap_words_d696.py`.
- **Left out, 110:** spelling before 1996 ("plaziert"), slips ("Kommision"), names and English words, and 23 datives such as "Flusse", where
  the umlaut of "Flüsse" was forgotten far more often than the old dative is meant.
- **Measured** with the app's own code on 14,000 sentences: right words changed 294 → 215 of 111,596, slips repaired 5,123 → 5,113 of 14,000,
  slips turned into another word 1,915 → 1,910. The test set stays at 99.2 %.
- **Rules that came out of mistakes:**
  - wordfreq writes "ss" for every "ß". The list had "gestreßte" with the count of "gestresste", which was missing too.
    Twelve such words are now taken in today's spelling. The first check overlooked that, because Python's `casefold` also turns "ß" into "ss":
    look words up by `lower`.
  - A rare word can take the link of a common one. The dictionary has one row per word, and a row others are linked to keeps no link:
    "Gewanne" would have cost "gewann" its link to "gewinnen". About 110 such words have no link now (`forms_exceptions.tsv`). Compare the links of the
    old rows after every round.
  - A new base form can make an old word its participle: "verscheiden" claimed "verschieden".
- **Open:** 29 further forms now qualify because their base form is there ("drinsteht", "abgeguckt"); not added without the user's approval.

### Open

- Import time and query time on the phone have not been measured.
- The 63 casus cases of the LLM work.
- 31 rare, mostly foreign words keep a doubtful spelling ("Such", "Vim"), because the confusables check would otherwise fail.
- Foreign words left over from Wikipedia have not been reviewed.

## All languages

### 2026-12-25 — First common round (D-688)
- **Tool:** `language_round.py <code>`; configuration in `<code>/forms_config.json`, exceptions in `round_exceptions.tsv`, added words the
  source lacks in `extra_words.tsv`. Numbers per language are in `dictionary-word-forms.md`, M6.
- **Sources:** Wiktionary via kaikki.org (dumps of 2026-10-30) and wordfreq 3.1.1, both CC BY-SA 4.0.
- **German** took part with its frequencies only: test pack 69. The hand-made values stayed, since only words with a lemma link are lowered.
- **Rules that came out of mistakes:**
  - A word may only be removed as invented after a look at the list. The automatic rule hit real Ukrainian, Spanish and Slovak words.
  - A small source that has the surname but not the adjective makes a name of the adjective. Names from the English edition therefore
    count only if they are well known.
  - "todavia" is no word but "todavía" typed fast: spellings with a more frequent accented twin are not added or raised.
  - Croatian, Bosnian and Serbian share their sources. Region marks and the ije/e spelling decide where a word belongs.
  - A base form far rarer than the word itself is none ("comme" is not a form of "commer").
- **Open:** a check by native speakers; the limits listed in the plan.

### 2026-12-25 — More sources, checked with real sentences (D-688)
- **Tool:** `treebank_check.py <code> forms` compares a dictionary with sentences annotated by hand. Run it after every change of a language's
  sources; its last line names the most frequent misses, which nearly always point to a table that is read wrongly.
- **Sources:** see `CREDITS.md`. Numbers before and after are in `dictionary-word-forms.md`, M6, second round.
- **Rules that came out of mistakes:**
  - "The sources agree" says nothing about what both leave out. Only the treebanks showed that Czech "práce" had no genitive.
  - Check the pattern of allowed letters against the alphabet: Azerbaijani "ə" lies outside the usual Latin ranges.
  - Before inflecting by rule, let the rule rebuild the tables that are printed in full, and read the differences.
  - A lexicon that says "free" may still say "for research only" on its web page. Read the page, not only the licence name.
- **Open:** as before, a check by native speakers.

### 2026-12-25 — Gaps closed, five more languages measured (D-688)
- **Tools:** `rule_tables.py` (inflection by rule), `suggestion_effort.py <code>` (letters until a word is offered; compares two states of one
  dictionary). `treebank_check.py` now also takes `bs`, `id`, `ms`, `sw` and `tl`. Numbers are in `dictionary-word-forms.md`, M6, fourth round.
- **Rules that came out of mistakes:**
  - Look at the frequencies, not only at the words: a language without wordfreq had thousands of never seen forms at the top.
  - A rule that adds to a table makes every verb a pattern of its own, and the file grows. If the rule covers the verb, it replaces the table.
  - Two forms with the same function name are taken for variants, and the rarer one is marked rare. Different things need different names;
    where there is none (the Turkic converbs), the config lists the function in `several_forms`.
  - News texts in Tagalog are full of English. Words from them count only if they are more common in Tagalog than in English.
  - Python and Kotlin make two characters of "İ" in lower case. Use `word_forms.lower` and, in the app, `formKey`.
- **Open:** as before, a check by native speakers.

### 2026-12-26 — Do the other languages have the German gap? (D-696)
- **Tool:** `gap_check.py <code> <dumps folder>` lists common missing words and whether a source knows them. It changes nothing. The table with a
  recommendation per language is in `doc/analysis/dictionary-gaps-languages.md`.
- **Result:** English has the same gap ("tonight", "oops"). Ukrainian lacks a fifth of its common words with "є". Lithuanian, Slovak, Tagalog, Danish and
  Norwegian lack words because their sources do. Uninflected words are no general problem.
- **Lesson:** count missing words per letter of the alphabet. That is how the fault with "є" showed, which no other check had found.
- **Open:** the user's approval. No dictionary but the German one was changed.

### 2026-12-26 — Common words added in 24 languages (D-696)
- **Decision of the user:** English and Ukrainian first, then the others, without further questions. So the lists were not approved word by word.
- **Tool:** `gap_fill.py <code> select`, then `apply`. Numbers and measurements are in `doc/analysis/dictionary-gaps-languages.md`. Packs of version 75, English 9.
- **Not changed:** Croatian, Bosnian, Serbian, Hungarian, Romanian, Indonesian and Malay.
- **Rules that came out of mistakes:**
  - "ł", "ø", "đ" and "ı" are letters of their own to Unicode. A search for forgotten accents has to name them, otherwise Polish "slowo" is taken for a word.
  - A source can list a misspelling without marking it. A word that differs by an accent only from one 20 times as common is left out, in Spanish also
    one that sounds the same ("huviera").
  - wordfreq splits at the hyphen. Russian and Ukrainian words ending in "-о" that no source has are mostly the first half of a compound.
  - A stem with several endings in the dictionary need not be a word: Swedish "kvinn".
  - Search patterns for coarse words also hit harmless ones ("хлебушек"). Read the hits.
- **Open:** see the analysis.

### 2026-12-27 — "Zwischenstand" (D-696)
- **Found by:** the first device round of proofreading (D-673): "Zwischensta nd" could not be joined, since the word was missing. Added on the user's
  request with its family as pack version 77. Build published packs with `build_pack.py`; the old `de/build_zip.py` leaves out the data level.
- **Added next,** as pack version 78, again on the user's request: "Zwischensumme" and "Bearbeitungsstand" with their families, found while adding
  "Zwischenstand".

### 2026-12-28 — "LLM" raised, "lim" removed (D-558, D-694)
- **Found by:** the user's report that the "LLM" chip often disappears. "lim" (90) next to "LLM" (5) made a typed "llm" look like a slip.
- **Changed,** as pack version 79: "LLM" 5 -> 200, "LLMs" 1 -> 40, by hand, since the sources are older than the word's spread. "lim" is gone:
  it came from the formulas of Wikipedia (`\lim`) and is no German word.
- **Also removed,** on the user's decision: 63 more LaTeX commands from the same formulas ("mathrm" 2727, "frac" 1643, "vec", "tfrac", "mathbb").
  "rangle" stays as a form of "rangeln", but with 2 instead of 321.
- **Kept:** commands that are also words or usual abbreviations ("log", "cos", "arctan", "color", "right", "partial"), with their frequencies.

### 2026-12-29 — Names out of the German nouns, rare names removed (D-611, D-610)
- **Why:** the noun penalty of autocorrect can only go when the plain nouns are free of names. A census found about 7 % names, foreign words and
  first parts of compounds from frequency 12 to 299.
- **Cause:** the compound check of D-610 accepted splits by chance ("petro" + "grad", "mich" + "elle").
- **Sources:** the name labels of the German Wiktionary extract and of `german-pos-dict`, for the rare names also the everyday frequencies of wordfreq.
- **Changed,** as pack version 80: 3,610 rows became PROPER_NOUN, "Vorhinein" became OTHER. 11,778 rows are gone: names below frequency 50 that no
  lexicon knows, "Hubbard" and 20 invented plurals such as "Fitnessen". 223,405 -> 211,627 rows. 155 word pairs went too, 35 of them left over from
  the LaTeX commands of version 79.
- **Decisions of the user:** rare unknown names go, well-known ones stay. That a removed name is corrected at first is fine, since AdaptKey
  learns the few names somebody types often.
- **Corrected before release:** "Off", "Western", "Ion", "Handling" and ten more had been taken for foreign words; a test found "Off".
- **Kept although rare:** 244 English words and short forms one slip away from a common German word, such as "Wine". Unknown to German, "wine" would
  have been corrected to "eine" (D-687, Foreign Near-Miss Words); a test found it.
- **Kept on purpose:** names of inhabitants of known places, abbreviations, and first parts such as "Rettungs", which are typed in "Rettungs- und".
- **Rule that came out of a mistake:** a word tagged as a name need not be one. Among the rows to delete were 497 real words such as
  "Entstehungsort" and "Epithel"; a sample of the deletions has to be read before they are applied.
- **Open:** a sample of 400 per band still shows 2 to 3 % names from frequency 50 to 299, about 1 % below.
- **Tools:** `scratchpad/d611_*.py`, the review list is `scratchpad/d611_review_list.md`.

### 2026-12-29 — The same for the other languages (D-611)
- **Why:** the user asked to carry the German round over to the other languages and to book it in the ledger.
- **Measured:** the 30 other downloadable languages with `name_evidence.py` and `name_round.py`; English had its own round (D-616). The sources are
  those of D-688. Apart from three packs nearly nothing was left to do, since D-688 had sorted names with the same sources. A check against
  the names of the other languages found only "lenin" (Turkish) and "nikolai" (Lithuanian) among the nouns.
- **Greek,** version 76: 8,795 rare names that no source knows are gone, 157,022 -> 148,227 rows. Forms of known names stay.
- **Turkish,** version 76: 775 rare names are gone, 709,566 -> 708,791 rows. Ten words such as "almas" no longer get a capital by force, "lenin" does.
- **Serbian,** version 75: 59 words such as "свобода" and "зајац" were tagged as names only and got a capital by force; now they may be written small.
- **Ledger:** Q18 is `x` for Greek, Turkish and Serbian and `n` (measured clean) for the other 27. So Q18 is no longer missing anywhere.
- **Not applied:** the proposal to make "l'amour" or "dell'arte" names. The sources know only the surname "L'Amour", the elided word is an ordinary one.
- **Not checked by a speaker:** the Greek, Turkish and Serbian lists were only read in samples by the session.

### 2026-12-29 — The more common names (D-611)
- **Why:** after version 80 a sample still showed 2 to 3 % names among the German nouns from frequency 50 to 299.
- **Changed,** as pack version 81: 179 names and English words such as "Duke", "Osiris" and "Traffic" became PROPER_NOUN. Nothing was deleted.
- **How:** read all nouns from frequency 50 on that only one lexicon knows, whose meaning in Wiktionary describes a name, or that are English words
  too. The choice is in `scratchpad/d611_third.py`.
- **Result:** about 1 % left in a sample of 500 per band. With that the noun penalty of autocorrect could be lowered, see History §721.

### 2026-12-29 — Slovenian, version 1 (D-704)
- **Added:** the pack for Slovenian, 316,075 words, 1.68 million pairs, 76,000 word families with the dual. Values and decisions: `slovenian-language-pack.md`, §7.
- **Sources:** Sloleks 3.1 for words, forms and frequencies, Wikipedia for the pairs, wordfreq for the calibration, the English Wiktionary as a cross-check.
- **Tools:** `sl/sloleks_forms.py`, `sl/extract_wiki_dump.py`, `sl/start_dict.py`, then `language_round.py sl` and `build_pack.py sl <version>`.
- **Rules that came out of mistakes:**
  - A reference lexicon with corpus counts is a better start than Wikipedia plus Wiktionary. Look for one before starting a new language.
  - Check the gender of common nouns after joining two sources. The treebank check does not see that it is missing.
  - An alphabet in a script has to be complete. Reading any run of letters first and rejecting foreign ones afterwards avoids invented fragments.
  - An English word is one only if it is never inflected: "moment" and "glad" (hunger) are Slovenian words.
- **Found, not repaired:** the Wikipedia scripts of **Croatian and Bosnian** lack the letter "c". Both packs have hardly any words with it (1.3 instead of about 20 %), no pair
  with it, and fragments such as "rkva" for "crkva".
- **Not checked by a speaker.**

### 2026-12-29 — Croatian and Bosnian rebuilt, version 76 (D-705)
- **Mistake:** the character list in `extract_wiki_dump.py` of both languages lacked the "c". Every word was cut there ("crkva" to "rkva", "centar" to "entar"), and no
  word pair had a "c". The 29 other scripts are complete.
- **Repair:** not only the letter. Both start dictionaries are built anew with the procedure of Slovenian: words, categories and frequencies from hrLex (counts of
  hrWaC), pairs from the Wikipedia dumps of 2026-12-01. Bosnian has no corpus of its own: a word must occur in the Bosnian Wikipedia or in both lexicons.
- **Kept:** words of the former dictionaries that a lexicon, Wikipedia or wordfreq knows, all exceptions and hand-made lists. **Gone:** fragments, forms generated by rule
  that no source has, and Serbian spellings beside the Croatian ones ("mesto" beside "mjesto").
- **Tools:** `wiki_counts.py` and `start_dict.py` now serve all three languages; they replace `sl/extract_wiki_dump.py` and `sl/start_dict.py`.

| | hr before | hr now | bs before | bs now |
|---|---|---|---|---|
| Words | 253,306 | 383,982 | 192,001 | 275,098 |
| with "c" | 3,373 | 36,941 | 3,576 | 24,347 |
| Word pairs | 636,290 | 1,697,515 | 279,223 | 813,474 |
| Base form known: nouns, verbs, adjectives | 95.8 / 94.7 / 74.4 % | 98.2 / 99.5 / 81.1 % | 97.5 / 96.7 / 83.6 % | 97.5 / 97.7 / 85.9 % |
| Right words autocorrect changes, two samples (bs: one) | 115, 182 | 26, 45 | 55 | 21 |
| Same slips: corrected rightly | 458, 480 | 451, 474 | 414 | 405 |
| Same slips: corrected wrongly | 104, 92 | 81, 70 | 135 | 112 |

- **Mini-LLM:** the Croatian limits were measured again and stay as they are. Brake with lead 4: 15 and 10 of 400 good corrections lost. Case: 59 nouns better, 11
  worse of 720. Glide with lead 6: 16/10 and 21/13, still off. Bosnian stays without.
- **Lesson:** a gap in the vocabulary shows in the number of right words that autocorrect changes. It stood in the table of D-697 (99 for Croatian), but was only
  taken for a sign of a small dictionary.
- **Not checked by a speaker.**

### 2026-12-30 — Croatian adjusted to QWERTZ, version 77 (D-706)
- **Why:** the app now shows Croatian on QWERTZ. There `z` lies beside `t`, `g`, `h` and `u`, and autocorrect would have silently turned "koza" (goat) into "koja".
- **Changed:** the frequencies of 511 words; no word came or went. `calibrate` in `hr/forms_config.json` has the layout and, as for Slovenian, `safe_from` 15:
  words from that frequency on are no longer replaced by a more frequent neighbour. Pairs at risk from frequency 15 on: 701 before, 200 now (names and very short words).
- **Measured on QWERTZ,** two samples, the same slips: corrected rightly 469 and 444 before, 469 and 445 now; wrongly 85 and 73 before, 85 and 74 now. Known words
  autocorrect changes: 7 and 9 before, 4 and 6 now.
- **Mini-LLM:** the brake was measured again on QWERTZ, since the slips are different ones there. With lead 4 it lost 11, 20, 19 and 19 of 400 good corrections,
  together 4.3 % (limit 4 %), with lead 3 only 2.8 %. So Croatian now has lead 3; it still keeps 30 of 47 right words instead of 35. Glide with lead 6: 25/17 and
  23/14, still off. The case question does not depend on the layout.

### 2026-12-30 — Bosnian adjusted to QWERTZ, version 77 (D-706)
- **Why and how:** as for Croatian, the same keyboard. The frequencies of 416 words changed, no word came or went. Pairs at risk from frequency 15 on: 582 before,
  173 now.
- **Measured on QWERTZ,** 900 sentences, the same slips: corrected rightly 397 before, 396 now, wrongly 121 and 121. Known words autocorrect changes: 3 and 3.
- **Mini-LLM:** Bosnian has none, so there was nothing to measure.

### 2026-12-30 — The ledger counts the level, not the repair (D-707)
- **Decision (user):** what is in a pack from the start, or was checked and found good, counts like a later repair. Only maintenance over time is a merit of its own.
- **Booked anew** from measurements with `ledger_check.py`: 92 cells. Slovenian 27 → 42, Croatian and Bosnian 30 → 42, most others 30 → 36 to 39, English 55 → 64.
  German stays at 68. No pack changed, so no version did either.
- **Not reached, found on the way:** 26 of 33 dictionaries still have words of wiki markup such as "bgcolor" and "colspan" (Q09). German and English are
  among them with "colspan" and "infobox", although they had booked the class. Only Slovenian, Croatian, Bosnian, Greek, Russian, Serbian and Ukrainian are free of them.
- **Not decided:** invented forms (Q21) in Estonian, Swahili, Uzbek and Azerbaijani, which have no wordfreq list.

### 2026-12-30 — Remains of Wikipedia pages removed in all languages (D-708)
- **Removed:** about 31,700 words in 29 dictionaries, each with a new version (German 84, English 10, the others 76 to 78, see `version.txt`). Slovenian, Greek,
  Serbian and Ukrainian had none.
- **Words of page code** (536 in the list): tables, charts ("plotarea"), formulas ("mathrm"), templates, colours ("ffcccc"), addresses in one word ("nytimes").
  Found by counting every word of 180,000 Croatian and Slovenian pages twice, in the source text and in the cleaned text, then chosen by hand.
- **Pieces of foreign words,** the larger part: most counting scripts cut a word at a letter their own language does not have, so "Jørgensen" left "rgensen" and
  "Reykjavík" left "reykjav". Azerbaijani has no "w" and had "idth", "orld" and "illiam". Proven by cutting real words in the same way. A piece only goes if at
  least four dictionaries have it (seven where the language has no corpus) and no lexicon, no corpus and no text counted with all letters knows it.
- **Kept:** what is a real word in a language ("overset" in Danish, "deg" in Norwegian), scientific names of species, and what people type ("http", "jpg").
  In Azerbaijani, Estonian, Swahili and Uzbek such web words stood at the top, for want of a corpus; now they have at most frequency 200.
- **For good:** `relics.py` with the lists in `dictionaries/relics/`; the quality gate refuses these words and `language_round.py` leaves them out.
- **Mistakes on the way:** a first rule would have removed Swahili "ndio" (yes), Romanian "de-a" and Estonian places. Read samples per language before deleting.
- **Open:** pieces that only one to three dictionaries have (one to six without a corpus) are still there.

### 2026-12-30 — Maintenance counts (D-709)
- **Decision (user):** regular maintenance is a merit of its own that a pack cannot have from the start. Stages at 1, 5, 15 and 40 rounds, 1 + 2 + 3 + 4 points.
- **Log:** `dictionaries/maintenance.tsv`. German has 23 rounds and with them 73 points. The other packs had only rounds over many languages so far, hence none.
- **Scores now:** Slovenian, Croatian, Bosnian and most others 42, Malay 43, Greek 47, English 64; the lowest are Azerbaijani and Swahili with 29.

### 2026-12-30 — Core round of all packs (D-711)

The packs showed "basic" as long as one core class of German was missing, among them maintenance (Q07), which a new pack cannot have. The user
decided that maintenance no longer counts there, and that every other class is measured and mended in all languages but German.

New tools: `core_sources.py` (what every source knows about a word), `core_round.py` (applies and measures), the files `core_words.tsv`,
`core_pairs.tsv` and `core_removed.tsv` per language. How to use them: Language Contribution Guide, section 7c.

- **Noise (Q01):** 342,993 words removed, most of them foreign words from titles in Wikipedia ("nightmare", "gmbh", "universidad"). Most in Italian
  (54,810), Dutch (41,035), Portuguese (39,897) and Polish (35,582); Slovenian had 6. Ukrainian wrote part of its words twice, with a
  typographic and a plain apostrophe; now only with the plain one.
- **Categories (Q02):** about 650,000 words had no category or a wrong one. Even Russian "человека" and Slovak "skupiny" were no nouns. With the
  categories about 220,000 words found the way to their family.
- **Confusables (Q10):** about 98,000 real words lifted, so that a neighbouring key does not silently turn them into another word. Not lifted: words whose
  neighbour is more than 2,000 times as frequent.
- **Everyday words and pairs (Q11, Q12):** 220 to 320 words and 40 to 135 pairs per language. Of the 4,660 more frequent ones, 55 % instead
  of 44 % are now among the first three completions once half of the word is typed.
- **Contractions (Q08):** "n" where a language writes none.
- **English (Q14):** pieces such as "didn" and formula code such as "sqrt" removed; they kept typing errors in every language from being corrected.
- **Verb forms nobody knows (Q17):** only Indonesian (1,766) and Tagalog (109) had them.

All packs now have every core class. **What this does not say:** the everyday words and pairs were written without native speakers. The sources for
Swahili, Uzbek, Azerbaijani and Estonian are thin, and for these four there is no independent word list to check the frequencies with. Their scores (50 to 52)
show the distance to the others (58 to 66).
