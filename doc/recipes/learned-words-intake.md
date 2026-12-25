# Recipe: Taking a Learned-Words Export into the Stock Dictionary

A user hands in the words their keyboard has learned. This recipe turns that export into reviewed dictionary rows with their word
families, and uses it as a source of bug reports: what a user had to teach the keyboard is what the dictionary got wrong.

**Reference implementation:** the German round of 2026-12-24 and 2026-12-25 (D-688 (Dictionary Word Forms)), described in the plan
`dictionary-word-forms.md`. Files: `dictionaries/de/learned_words_d688.txt`, `learned_words_d688.py`, `casing_d688.py`,
`readings_pins_d688.txt`, `forms_exceptions.tsv`.

**Prerequisite:** the language has a form layer (`forms.tsv`) and its sources lie in `dictionaries/dumps/`. Without them, the words can
be added, but their families have to be spelled out by hand.

## 1. Receive the export

Words also arrive as GitHub issues ("Words for <language>", D-693 (Word Donation)). They hold one word per line, followed by its categories,
without frequencies and base forms; continue with step 2. They are public already, but the privacy rule below still holds: if an issue
contains names or addresses, ask the maintainer to delete it, do not quote it.

1. The user exports with "Export as stock TSV" in the Learned Words editor, after removing what is nobody's business.
2. The file goes to `dictionaries/dumps/`, which Git ignores. Check with `git check-ignore -v <file>`.
3. Ask, if it is not clear: may everything in it be published? Everything taken over is public after the next push.

Format: `word<TAB>frequency<TAB>categories<TAB>base form`. The last two may be empty. The frequency only counts how often this user
typed the word, so never copy it into the dictionary.

**Privacy:** nothing from the export that was not taken over may appear in a committed file, a commit message or a test. That
includes lists of rejected words: names of family members and places are typical entries. They go into the private journal, see
step 8.

## 2. Sort by relation to the stock

Compare every entry with the **current** `dict.tsv`, not with the pack on the user's phone, which may be older. Look words up by
their lower-cased form, because the dictionary has one row per word whatever its capitals.

| Class | What it tells |
|---|---|
| same spelling, same categories | nothing to do |
| same spelling, other categories | either the user's entry or the stock is wrong: check it |
| other capitals | the stock may be written the wrong way round ("Anfassen", "GiB" for "gib") |
| not in stock | candidate, see step 3 |

Do not skip the two middle classes. In the reference round they held about 40 % of the entries and most of the real errors.

## 3. Select

Take:
- ordinary words of the language, including technical terms and established loan words,
- words the user explicitly asks for, also names. Mark those as such in the list.

Leave out:
- names of persons, places, companies and products, unless well known and asked for,
- slips and plainly wrong spellings, however often they were typed,
- words of another language: they belong in that language's dictionary,
- private abbreviations.

Write the selection to `<code>/learned_words_<topic>.txt`. The head of the German file explains the notation.

## 4. Build the families

The export has no usable base forms. For each base form, in this order:
1. **A source knows it:** take its paradigm.
2. **A noun no source knows:** write gender, genitive and plural into the list.
3. **A verb or adjective no source knows:** name a model that is inflected the same way ("hosten" like "kosten").
4. **No family:** abbreviations, adverbs, names.

Read the generated forms before writing them. Typical nonsense: a dative "-n" on an abbreviation ("HEMSn"), and second persons nobody
says ("umschichtetest").

Complete the families of words that were in stock already, too. Where one form was missing, its siblings usually are as well.

## 5. Look for the class behind each finding

Every correction the user reports is a sample. Before fixing the single row, ask which rule let it through, and count how many other
rows it hits. In the reference round, "cool is no noun" led to 720 wrong noun tags, and "agentisch is an adjective" to 21,000 words
that were only tagged OTHER.

- Fix classes in the script, with evidence from independent sources or counted sentences.
- Fix single decisions in the pins file. It has the last word, so a later run does not undo what the user decided.
- If a wish has a cost, say so before or when doing it. Example: a second reading on a very common word takes a second place in the
  suggestions.
- Removing rows needs the user's approval, unless they asked for exactly that or it is a class they have approved before.

## 6. Run

From `dictionaries/`, with `PYTHONUTF8=1` on Windows. Keep a copy of the old `dict.tsv` in `dumps/` for the comparison.

```
python <code>/vocabulary_<topic>.py          # must find nothing new, otherwise run it with --write first
python <code>/learned_words_<topic>.py       # shows the result; then again with --write
python <code>/casing_<topic>.py --write      # spelling and categories, pins last
python build_forms.py <code>
python repair_links.py <code>                # read every proposal; then again with --write
python build_forms.py <code>
python repair_links.py <code>                # must report 0
```

Wrong link proposals go into `forms_exceptions.tsv` with a reason. Then compare old and new `dict.tsv`: every changed row must be one
you can explain.

Bigrams go into `bigram.tsv` in lower case. Both words need a row in `dict.tsv`.

## 7. Check

- `quality_gate.py`, `lemma_check.py`, `forms_evaluate.py`, `python -m unittest test_word_forms`.
- The full app test suite with `--rerun`. Gradle does not notice changes in `dictionaries/`.
- `TypingComparisonTest` with the old and the new `dict.tsv` (`ADAPTKEY_TYPING_DICTS`). It must not get worse.
- Look up every word the user named in the final `dict.tsv`. Do not report a word as added because the script selected it.

## 8. Deliver

- Give each test pack a new, higher version in its `version.txt`. With the same number the app answers "already current". The version
  published later must be higher than the last test pack.
- The keyboard cleans up learned words when the pack is imported, so the app with the wanted cleaning rules must be installed
  first. Remind the user to make a backup.
- Report: how many entries were in stock, added and left out; what was changed beyond the wish; where you decided against a wish,
  and why.
- Record the round in the dictionary journal `doc/books/AdaptKey-Dictionary.md`: numbers, new rules with their reason, the user's
  decisions, lessons. Its head says what belongs there.
- Record what is private in `doc/private/AdaptKey-Dictionary-Private.md`, under the same date: the words left out and why, and what
  personal abbreviations mean. The public journal only says "n private entries, see the private journal". The file is ignored by Git;
  check with `git check-ignore` before writing, and create it if this machine has none.
- The user deletes the export when they like; the committed list is enough to
  repeat the run.

## Pitfalls

- `casing_<topic>.py` run twice must not change anything the second time. If it does, a rule reads its own output.
- Line endings: some files are CRLF. A script that rewrites a whole file must keep them.
- The confusables check compares words of the same case. Writing a word small can reveal a pair that existed before.
- Names raise a conflict with ordinary words ("Fröhlich" and "fröhlich"). Leave these to the learned words.
