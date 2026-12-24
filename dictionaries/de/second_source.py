# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): turns german-pos-dict (Morphy, extended by korrekturen.de; CC BY-SA 4.0) into the notation
# of extract_forms.py, as second source for build_forms.py.
#
#   python de/second_source.py      dumps/german-pos-dict/german.dict -> dumps/de/second_paradigms.tsv
#
# Only lemmas that are words of dict.tsv, or whose forms are, get written.

import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import second_sources  # noqa: E402
import word_forms  # noqa: E402

BASE = Path(__file__).resolve().parents[1]
SOURCE = BASE / "dumps" / "german-pos-dict" / "german.dict"
NAMES = {"NOM": "NOM", "GEN": "GEN", "DAT": "DAT", "AKK": "ACC", "SIN": "SG", "PLU": "PL", "MAS": "MASC", "FEM": "FEM",
         "NEU": "NEUT", "GRU": "POS", "KOM": "CMPR", "SUP": "SPRL", "SOL": "STR", "IND": "MIX", "DEF": "WEAK"}
TENSES = {"PRÄ": "IND;PRS", "PRT": "IND;PST", "KJ1": "SBJV;PRS", "KJ2": "SBJV;PST"}


def function(tag):
    """Returns (part of speech, bundle, gender or None) in the notation of forms.tsv, or None."""
    parts = tag.split(":")
    if parts[0] == "SUB" and len(parts) >= 4 and parts[1] in NAMES and parts[3] in NAMES:
        kind = NAMES.get(parts[5]) if len(parts) > 5 and parts[4] == "ADJ" else None
        return "N", ";".join(filter(None, (kind, NAMES[parts[1]], NAMES[parts[2]]))), NAMES[parts[3]]
    if parts[0] == "ADJ" and len(parts) >= 3:
        if parts[1] == "PRD":
            return "ADJ", f"{NAMES[parts[2]]};PRED", None
        if len(parts) >= 6 and parts[5] in NAMES:
            gender = NAMES[parts[3]] if parts[2] == "SIN" else None
            return "ADJ", ";".join(filter(None, (NAMES[parts[4]], NAMES[parts[5]], NAMES[parts[1]], gender, NAMES[parts[2]]))), None
    if parts[0] == "VER":
        parts = [p for p in parts if p not in ("AUX", "MOD")]
        if len(parts) >= 4 and parts[1] in "123" and parts[3] in TENSES:
            return "V", f"{TENSES[parts[3]]};{parts[1]};{NAMES[parts[2]]}", None
        if parts[1:2] == ["INF"]:
            return "V", "NFIN", None
        if parts[1:2] == ["EIZ"]:
            return "V", "NFIN;ZU", None
        if parts[1:2] == ["IMP"]:
            return "V", f"IMP;2;{NAMES[parts[2]]}", None
        if parts[1:2] == ["PA2"]:
            return "V", "PTCP;PST", None
    return None


def entries():
    """Yields (form, lemma, part of speech, bundle, gender or None) for every tag that has a counterpart here."""
    functions = {}
    for form, lemma, tag in second_sources.morfologik(SOURCE):
        if tag not in functions:
            try:
                functions[tag] = function(tag)
            except KeyError:  # a feature without a counterpart here
                functions[tag] = None
        if functions[tag]:
            yield form, lemma, *functions[tag]


def main():
    words = word_forms.dictionary_words(BASE / "de" / "dict.tsv")
    paradigms = defaultdict(lambda: defaultdict(set))
    for form, lemma, pos, bundle, gender in entries():
        # Old spellings ("mußte") and double entries in another casing ("Durchkreuzte") are not wanted.
        if word_forms.is_plain(form) and word_forms.is_plain(lemma) and form[0].isupper() == (pos == "N"):
            paradigms[lemma, pos, gender or ""][form].add(bundle)
    count = 0
    with open(BASE / "dumps" / "de" / "second_paradigms.tsv", "w", encoding="utf-8", newline="\n") as out:
        for (lemma, pos, gender), cells in sorted(paradigms.items()):
            if lemma.lower() in words or any(form.lower() in words for form in cells):
                text = " ".join(f"{form}={'|'.join(sorted(bundles))}" for form, bundles in sorted(cells.items()))
                out.write(f"{lemma}\t{pos}\t{gender}\t{text}\n")
                count += 1
    print(f"{count} paradigms")


if __name__ == "__main__":
    main()
