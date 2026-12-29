# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-611 (names among the words, ledger class Q18): what the sources say about every word of a dictionary: name, word or nothing.
#
#   python name_evidence.py <code> [<code> ...]     writes dumps/<code>/name_evidence.tsv (word, kinds); several languages run in parallel
#
# Kinds: "name" (an entry of a name or a form of it), "word" (any other entry or form in small letters), "capital" (an entry that is no
# name but has a capital, such as an inhabitant or an abbreviation).

import gzip
import json
import sys
from collections import defaultdict
from concurrent.futures import ProcessPoolExecutor

import word_forms
from extract_forms import Extractor, load_config
from gap_check import lexicon_words

DUMPS = word_forms.BASE / "dumps"
WORKERS = 7


def kind_of(surface, part_of_speech):
    return "name" if part_of_speech == "name" else "capital" if surface[:1].isupper() else "word"


def collect(code):
    config = load_config(code)
    language = config["lang_code"]
    extractor = Extractor(config)
    known = {word_forms.lower(line.split("\t", 1)[0]) for line in open(word_forms.dictionary_path(code), encoding="utf-8") if line.strip()}
    found = defaultdict(set)

    def add(surface, part_of_speech):
        plain = extractor.surface(surface, {}) if surface else ""
        low = word_forms.lower(plain or "")
        if low in known:
            found[low].add(kind_of(plain, part_of_speech))

    paths = [DUMPS / "sh-extract.jsonl.gz"] if language == "sh" else [DUMPS / code / f"{code}{part}-extract.jsonl.gz" for part in ("", "-en")]
    mark = f'"lang_code": "{language}"'.encode()
    for path in paths:
        if not path.exists():
            continue
        with gzip.open(path, "rb") as lines:
            for line in lines:
                if mark not in line:
                    continue
                entry = json.loads(line)
                if entry.get("lang_code") != language or " " in entry.get("word", " "):
                    continue
                add(entry["word"], entry.get("pos"))
                for form in entry.get("forms", []):
                    text = form.get("form", "")
                    if text and " " not in text and "romanization" not in form.get("tags", ()):
                        add(text, entry.get("pos"))
    for surface, _, part_of_speech in lexicon_words(code, DUMPS):
        add(surface, part_of_speech)
    with open(DUMPS / code / "name_evidence.tsv", "w", encoding="utf-8", newline="\n") as target:
        for word in sorted(found):
            target.write(f"{word}\t{' '.join(sorted(found[word]))}\n")
    return f"{code}: {len(found)} of {len(known)} words found"


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit("usage: python name_evidence.py <code> [<code> ...]")
    # The largest sources first, so that no worker is left alone with one at the end.
    codes = sorted(sys.argv[1:], key=lambda code: -sum(p.stat().st_size for p in (DUMPS / code).glob("*extract.jsonl.gz")))
    with ProcessPoolExecutor(WORKERS) as pool:
        for line in pool.map(collect, codes):
            print(line, flush=True)
