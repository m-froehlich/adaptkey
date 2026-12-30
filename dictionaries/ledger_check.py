#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-707: evidence for the classes of `quality_ledger.tsv` that can be read off a finished dictionary.

A class counts as soon as a pack is on its level, no matter whether that took a repair. This prints the numbers to decide by:

    Q05   words tagged only as NOUN (0; German writes nouns with a capital, the class does not exist there)
    Q09   tokens of wiki and HTML markup, and words that cannot be typed (both 0)
    Q17   verb forms with frequency 1 or less (less than 0.1 % of all words)
    Q21   linked forms that neither the lexicon nor wordfreq knows (at most the share of German, about 0.2 % of the linked forms;
          "?" without a wordfreq list, then it is not decided)

Usage: python ledger_check.py <code> [<code> ...]
"""

import re
import sys

import calibrate
import language_round
import quality_gate
import second_sources
import word_forms
from extract_forms import load_config

# Words in no language. "http", "jpg" or "isbn" are none of these: people type them.
MARKUP = set("bgcolor colspan rowspan cellpadding cellspacing valign nowiki nobr nbsp infobox".split())


def invented(code, rows):
    options = load_config(code).get("calibrate", {})
    calibrate.to_latin = options.get("latin", False)
    try:
        frequencies = second_sources.wordfreq(calibrate.ARCHIVE, options.get("wordfreq", code))
    except KeyError:
        frequencies = {}
    path = word_forms.dictionary_path(code)
    exceptions = path.with_name("round_exceptions.tsv")
    kept = {row[0]: row[1] for row in language_round.read(exceptions) if len(row) > 1} if exceptions.exists() else {}
    found = language_round.invented(rows, word_forms.read(path.with_name("forms.tsv")), frequencies, kept)
    return len(found), bool(frequencies)


def main(codes):
    for code in codes:
        rows = language_round.read(word_forms.dictionary_path(code))
        bare = sum(row[2] == "NOUN" for row in rows)
        markup = [row[0] for row in rows if row[0].lower() in MARKUP or row[0] in quality_gate.MARKUP_ARTEFACTS]
        untypeable = sum(bool(re.search(r"[\s()\d_/\\<>&;=]", row[0])) for row in rows)
        rare_verbs = sum(int(row[1]) <= 1 and "VERB" in row[2].split(",") for row in rows)
        linked = sum(len(row) > 3 and bool(row[3]) for row in rows)
        unknown, decided = invented(code, rows)
        print(f"{code}  Q05 {bare}  Q09 {len(markup)} + {untypeable}  Q17 {100 * rare_verbs / len(rows):.2f} %  "
              f"Q21 {100 * unknown / max(linked, 1):.2f} %{'' if decided else ' ?'}  {' '.join(markup[:6])}", flush=True)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1:])
