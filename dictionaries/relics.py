#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""D-708: remains of Wikipedia pages in the dictionaries, and how to remove them.

Two kinds, each with its list in `relics/`:

    code_words.txt   words of page code: tables, charts, formulas, templates, colours, addresses written as one word ("colspan",
                     "plotarea", "mathrm", "ffcccc", "nytimes"). They are words in no language, with the exceptions in
                     code_words_kept.tsv: a word that the lexicon or the everyday corpus of a language knows ("overset" is Danish).
    cut_words.tsv    per language, pieces of foreign words cut at a letter the first counting scripts did not know: "rgensen" from
                     "Jørgensen", "reykjav" from "Reykjavík". Proven by cutting real words the same way; a piece counts if several
                     dictionaries have it, but no lexicon, no corpus and no text counted with all letters.

quality_gate.py refuses both, and language_round.py leaves them out.

    python relics.py <code> [<code> ...]     remove them from dict.tsv and bigram.tsv
"""

import sys

import word_forms

FOLDER = word_forms.BASE / "relics"
# Real words, but at the top of the dictionary only because every page has them. Other languages have their frequencies from a corpus.
WITHOUT_CORPUS = {"az", "et", "sw", "uz"}
WEB_WORDS = {"www", "http", "https", "isbn", "issn", "doi", "url", "ref", "css", "html", "htm", "php", "asp", "jpg", "jpeg", "png", "svg", "gif", "pdf", "px",
             "välislingid"}
MAX_WEB_WORD = 200
# Only here bigram.tsv is free of pairs with unknown words. For the others build_pack.py leaves such pairs out.
CLEAN_PAIRS = {"bs", "de", "en", "hr", "sl"}


def lines(name):
    return [line for line in (FOLDER / name).read_text(encoding="utf-8").split("\n") if line and not line.startswith("#")]


def kept_words(code):
    return {word for language, word in (line.split("\t") for line in lines("code_words_kept.tsv")) if language == code}


def relics(code):
    """All words, in lower case, that must not be in the dictionary of this language."""
    cut = {word for language, word in (line.split("\t") for line in lines("cut_words.tsv")) if language == code}
    return set(lines("code_words.txt")) - kept_words(code) | cut


def clean(code):
    """Returns the removed words and the number of word pairs removed from bigram.tsv."""
    path = word_forms.dictionary_path(code)
    out = relics(code)
    rows = [line.split("\t") for line in path.read_text(encoding="utf-8").split("\n") if line]
    removed = [row[0] for row in rows if row[0].lower() in out]
    rows = [row for row in rows if row[0].lower() not in out]
    for row in rows:
        if len(row) > 3 and row[3].lower() in out:
            del row[3:]
        if code in WITHOUT_CORPUS and row[0].lower() in WEB_WORDS:
            row[1] = str(min(int(row[1]), MAX_WEB_WORD))
    rows.sort(key=lambda row: -int(row[1]))
    word_forms.save(path, "\n".join("\t".join(row) for row in rows) + "\n")
    if code not in CLEAN_PAIRS:
        return removed, 0
    pairs = path.with_name("bigram.tsv")
    before = pairs.read_text(encoding="utf-8").split("\n")
    after = [line for line in before if not line or not out & {word.lower() for word in line.split("\t")[:2]}]
    if len(after) < len(before):
        word_forms.save(pairs, "\n".join(after))
    return removed, len(before) - len(after)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for language in sys.argv[1:]:
        words, count = clean(language)
        print(f"{language}: {len(words)} words and {count} pairs removed", flush=True)
