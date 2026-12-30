#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
"""
D-711: what the sources of a language know about each word, as evidence for the core classes of the quality ledger (core_round.py).

    python core_sources.py <code> [<code> ...]     writes dumps/<code>/source_readings.tsv

One line per lower-cased word: the word, its tags as in dict.tsv, and "own" if it is a word of its own, "form" if it is only a form.
Forms the dictionary does not have are left out; Finnish alone would have 25 million.
Sources: every Wiktionary extract of the language, Wikidata, the form layer (forms.tsv) and extra_words.tsv, thus also the lexicons
more_sources.py read into the form layer.
"""

import glob
import gzip
import json
import sys
from collections import defaultdict
from multiprocessing import Pool

import word_forms
from extract_forms import Extractor, load_config
from language_round import NO_WORDS, ORDER, TAGS
from more_sources import cyrillic

KINDS = {"noun": "N", "name": "PROPN", "verb": "V", "adj": "ADJ", "prep": "PREP", "postp": "PREP", "num": "NUM"}
WIKIDATA = {"Q1084": "N", "Q147276": "PROPN", "Q34698": "ADJ", "Q24905": "V", "Q4833830": "PREP"}


def tags_of(kind):
    """The tags of dict.tsv; the OTHER that stands beside every NOUN there is left out, so that it still means something."""
    return ["NOUN"] if kind == "N" else TAGS.get(kind, "OTHER").split(",")


def readings(code):
    config = load_config(code)
    extractor = Extractor(config)
    script = extractor.script
    found = defaultdict(set)
    own = set()
    wanted_words = {word_forms.lower(word) for word in word_forms.dictionary_words(word_forms.dictionary_path(code))}

    def add(word, kind, is_own):
        word = extractor.surface(word, {}) if word else ""
        if not word or len(word.split()) != 1 or word.split()[0] != word or script and not script.search(word):
            return
        low = word_forms.lower(word)
        if not is_own and low not in wanted_words:
            return
        if kind == "N" and word[0].isupper() and code != "de":
            kind = "PROPN"
        found[low].update(tags_of(kind))
        if is_own:
            own.add(low)

    folder = word_forms.BASE / "dumps" / code
    dumps = glob.glob(str(folder / "*-extract.jsonl.gz"))
    if code in ("hr", "bs", "sr"):
        dumps.append(str(folder.parent / "sh-extract.jsonl.gz"))
    wanted = {config.get("lang_code", code), code}
    for dump in dumps:
        with gzip.open(dump, "rt", encoding="utf-8") as lines:
            for line in lines:
                entry = json.loads(line)
                if entry.get("lang_code") not in wanted or entry.get("pos") in NO_WORDS or "word" not in entry:
                    continue
                kind = KINDS.get(entry["pos"], "OTHER")
                add(entry["word"], kind, True)
                if kind in ("N", "V", "ADJ", "PROPN"):
                    for form in entry.get("forms", ()):
                        if form.get("form") and not {"romanization", "table-tags", "inflection-template"} & set(form.get("tags", ())):
                            add(form["form"], kind, False)
    wikidata = folder / "wikidata.jsonl.gz"
    if wikidata.exists():
        with gzip.open(wikidata, "rt", encoding="utf-8") as lines:
            for line in lines:
                entry = json.loads(line)
                kind = WIKIDATA.get(entry["pos"], "OTHER")
                add(entry["lemma"], kind, True)
                for surface, _ in entry["forms"]:
                    add(surface, kind, False)
    layer = word_forms.BASE / code / "forms.tsv"
    forms = word_forms.read(layer) if layer.exists() else None
    for lexeme in forms.lexemes if forms else ():
        add(forms.lemma(lexeme), lexeme[2], True)
        for surface in forms.cells(lexeme):
            add(surface, lexeme[2], False)
    if code in ("hr", "bs", "sr"):
        # The form layer has no adverbs, conjunctions and other uninflected words; the lexicon does.
        with gzip.open(folder.parent / ("sr/srLex_v1.3.gz" if code == "sr" else "hr/hrLex_v1.3.gz"), "rt", encoding="utf-8") as lines:
            for line in lines:
                surface, lemma, tag = line.split("\t", 3)[:3]
                if tag[0] in "RCQIPS":
                    write = cyrillic if code == "sr" else str
                    add(write(surface), "PREP" if tag[0] == "S" else "OTHER", surface == lemma)
    extra = word_forms.BASE / code / "extra_words.tsv"
    if extra.exists():
        for line in extra.read_text(encoding="utf-8").splitlines():
            if line and not line.startswith("#"):
                word, kind = line.split("\t")[:2]
                add(word, kind, True)
    return found, own


def write(code):
    found, own = readings(code)
    lines = ["\t".join((word, ",".join(tag for tag in ORDER if tag in found[word]), "own" if word in own else "form")) for word in sorted(found)]
    word_forms.save(word_forms.BASE / "dumps" / code / "source_readings.tsv", "\n".join(lines) + "\n")
    return f"{code}: {len(found)} words, {len(own)} of them words of their own"


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    with Pool(min(4, len(sys.argv) - 1)) as pool:
        for result in pool.imap_unordered(write, sys.argv[1:]):
            print(result, flush=True)
