# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-611 (names among the words, ledger class Q18) for the languages that write nouns small. Needs name_evidence.py first.
#
#   python name_round.py <code> [<code> ...]            shows what would change; the lists go to dumps/<code>/name_round.tsv
#   python name_round.py --write <code> [<code> ...]    changes dict.tsv and bigram.tsv
#
#   name    a noun the sources know as a name only becomes PROPER_NOUN, which gives it its capital
#   word    a name the sources know as a word only, in small letters, also becomes a word: then nothing forces a capital
#   delete  a rare name no source knows, which everyday language does not know either and which is no form of a known name
#
# `<code>/round_exceptions.tsv` (word, "name", "word" or "keep", reason) overrules the rules.

import sys
import unicodedata
from collections import Counter
from concurrent.futures import ProcessPoolExecutor

import calibrate
import second_sources
import word_forms
from extract_forms import load_config

DUMPS = word_forms.BASE / "dumps"
WRITE = "--write" in sys.argv
ARCHIVE = DUMPS / "wordfreq" / "wordfreq-3.1.1.tar.gz"
# Names below this frequency are deleted if nobody knows them (the user's decision for German, 2026-12-29).
RARE = 50
# Occurrences per billion words from which on everyday language knows a name: Zipf 2.75, as in the German round.
EVERYDAY = 10 ** 2.75


def set_write(value):
    global WRITE
    WRITE = value


def read(path):
    return [line.split("\t") for line in path.read_text(encoding="utf-8").split("\n") if line] if path.exists() else []


def stem(word):
    """The word without accents and its last two letters: "Πτολεμαίου" and "Πτολεμαίος" are the same name."""
    return "".join(c for c in unicodedata.normalize("NFD", word) if not unicodedata.combining(c))[:-2]


def round_of(code):
    folder = word_forms.BASE / code
    calibrate.to_latin = load_config(code).get("calibrate", {}).get("latin", False)
    listed = load_config(code).get("calibrate", {}).get("wordfreq", code)
    everyday = second_sources.wordfreq(ARCHIVE, listed) if listed else {}
    english = {row[0].lower() for row in read(word_forms.dictionary_path("en")) if "PROPER_NOUN" not in row[2]}
    evidence = {row[0]: set(row[1].split()) for row in read(DUMPS / code / "name_evidence.tsv")}
    decided = {word_forms.lower(row[0]): row[1] for row in read(folder / "round_exceptions.tsv") if not row[0].startswith("#")}
    forms = word_forms.read(folder / "forms.tsv")
    path = word_forms.dictionary_path(code)
    rows = read(path)
    known_stems = {stem(word_forms.lower(row[0])) for row in rows if len(row) > 2 and "PROPER_NOUN" in row[2] and len(row[0]) >= 6
                   and (int(row[1]) >= RARE or word_forms.lower(row[0]) in evidence)}
    changes = []
    for row in rows:
        low, tags = word_forms.lower(row[0]), set(row[2].split(",")) if len(row) > 2 else set()
        kinds, verdict = evidence.get(low, set()), decided.get(low)
        if verdict == "name" and "PROPER_NOUN" not in tags:
            changes.append(("name", row))
        if verdict in ("keep", "word", "name"):
            continue
        if kinds == {"name"} and tags and tags <= {"NOUN", "OTHER"} and "NOUN" in tags and len(low) >= 5 and not set("-'’") & set(low):
            changes.append(("name", row))
        elif tags == {"PROPER_NOUN"} and kinds == {"word"} and "-" not in low and row[0][0].islower():
            changes.append(("word", row))
        elif tags == {"PROPER_NOUN"} and not kinds and int(row[1]) < RARE and not forms.lexemes_of(low) and not forms.lexemes_of(row[0]):
            if len(low) >= 6 and stem(low) in known_stems:
                continue
            if everyday.get(calibrate.key(low), 0) < EVERYDAY or low in english:
                changes.append(("delete", row))
    with open(DUMPS / code / "name_round.tsv", "w", encoding="utf-8", newline="\n") as target:
        target.writelines(f"{what}\t" + "\t".join(row) + f"\t{everyday.get(calibrate.key(word_forms.lower(row[0])), 0):.0f}\n" for what, row in changes)
    count = Counter(what for what, _ in changes)
    names = [row for row in rows if len(row) > 2 and "PROPER_NOUN" in row[2]]
    known = [row for row in names if int(row[1]) >= 100]
    share = sum(word_forms.lower(row[0]) in evidence for row in known) / max(1, len(known))
    return code, rows, changes, count, len(names), share


def apply(code, rows, changes):
    """Writes the dictionary and the word pairs; a word whose base form is deleted loses its link."""
    folder = word_forms.dictionary_path(code).parent
    what = {row[0]: kind for kind, row in changes}
    kept = []
    for row in rows:
        kind = what.get(row[0])
        if kind == "delete":
            continue
        if kind:
            row[2] = "PROPER_NOUN" if kind == "name" else "NOUN,PROPER_NOUN,OTHER"
        if len(row) > 3 and what.get(row[3]) == "delete":
            del row[3]
        kept.append(row)
    left = {word_forms.lower(row[0]) for row in kept}
    gone = {word_forms.lower(word) for word, kind in what.items() if kind == "delete"} - left
    pairs = (folder / "bigram.tsv").read_text(encoding="utf-8").split("\n")
    word_forms.save(folder / "dict.tsv", "\n".join("\t".join(row) for row in kept) + "\n")
    word_forms.save(folder / "bigram.tsv", "\n".join(line for line in pairs if not set(line.split("\t")[:2]) & gone))


def show(code):
    code, rows, changes, count, names, share = round_of(code)
    if WRITE and changes:
        apply(code, rows, changes)
    return f"{code}  rows {len(rows):8}  names {names:7}  common names known {share:5.0%}  -> name {count['name']:6}  word {count['word']:6}  delete {count['delete']:6}"


if __name__ == "__main__":
    codes = [a for a in sys.argv[1:] if not a.startswith("--")]
    if not codes or set(sys.argv[1:]) - set(codes) - {"--write"}:
        sys.exit("usage: python name_round.py [--write] <code> [<code> ...]")
    with ProcessPoolExecutor(7, initializer=set_write, initargs=(WRITE,)) as pool:
        for line in pool.map(show, codes):
            print(line, flush=True)
