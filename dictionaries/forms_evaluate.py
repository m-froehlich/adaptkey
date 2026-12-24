# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): asks a forms.tsv the questions of dictionaries/<code>/forms_testset.txt.
#
#   python forms_evaluate.py <code> [<forms.tsv>] [-v]
#
# Verdicts, per question:
#   correct   the first form of the first word family is expected, and so is every other unmarked form of that family
#   variant   the first form is right, but the family offers a further form that is not expected
#   wrong     the first form is not expected - the case that hurts most
#   missing   no answer although one is expected
# Forms with a usage mark (*ARCH, *RARE ...) are ignored when an unmarked one exists.

import sys
from collections import Counter, defaultdict
from pathlib import Path

import word_forms

BASE = Path(__file__).resolve().parent


def questions(path):
    """Yields (group, word, pos, features, set of expected forms); an empty set means "has no such form"."""
    group = ""
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if line.startswith("# ---"):
            group = line[5:].strip()
        if not line or line.startswith("#"):
            continue
        kind, rest = line.split(" ", 1)
        fields = rest.split("|")

        def ask(pos, features, expected):
            if expected != "?":
                yield group, fields[0], pos, features, set() if expected == "-" else set(expected.split("/"))

        if kind == "Q":
            yield from ask(fields[1], fields[2], fields[3])
        elif kind == "N":
            yield from ask("N", "GEN;SG", fields[2])
            yield from ask("N", "NOM;PL", fields[3])
            yield from ask("N", "DAT;PL", fields[4])
            if len(fields) > 5:
                yield from ask("N", "ACC;SG", fields[5])
        elif kind == "ADJ":
            for features, stem, ending in (("POS;WEAK;DAT;MASC;SG", fields[1], "en"),
                                           ("POS;STR;NOM;MASC;SG", fields[1], "er"),
                                           ("CMPR;PRED", fields[2], ""), ("SPRL;WEAK;NOM;MASC;SG", fields[3], "e")):
                expected = stem if stem in "?-" else "/".join(s + ending for s in stem.split("/"))
                yield from ask("ADJ", features, expected)
        elif kind == "V":
            for features, expected in zip(("IND;PRS;3;SG", "IND;PST;3;SG", "PTCP;PST", "SBJV;PST;3;SG"), fields[1:]):
                yield from ask("V", features, expected)
        else:
            raise ValueError(f"unknown line: {line}")


def answer(forms, word, pos, features):
    """The unmarked forms of the first family of that part of speech."""
    family = next((lexeme for lexeme in forms.lexemes_of(word) if lexeme[2] == pos), None)
    first = [(text, all("*" in b for b in bundles)) for text, lexeme, bundles in forms.forms(word, features.split(";"))
             if lexeme == family]
    plain = [text for text, marked in first if not marked]
    return plain or [text for text, _ in first]


def evaluate(code, path, verbose):
    forms = word_forms.read(path)
    verdicts = defaultdict(Counter)
    for group, word, pos, features, expected in questions(BASE / code / "forms_testset.txt"):
        got = answer(forms, word, pos, features)
        if not expected:
            verdict = "wrong" if got else "correct"
        elif not got:
            verdict = "missing"
        elif got[0] not in expected:
            verdict = "wrong"
        else:
            verdict = "correct" if set(got) <= expected else "variant"
        verdicts[group][verdict] += 1
        if verbose and verdict != "correct":
            print(f"{verdict}\t{word}\t{features}\tgot {'/'.join(got) or '-'}\texpected {'/'.join(sorted(expected)) or '-'}")
    total = Counter()
    for group, counts in verdicts.items():
        total.update(counts)
        print(f"{100 * counts['correct'] / sum(counts.values()):5.1f} %  {dict(counts)}  {group}")
    print(f"{100 * total['correct'] / sum(total.values()):5.1f} %  {dict(total)}  TOTAL")


if __name__ == "__main__":
    arguments = [a for a in sys.argv[1:] if a != "-v"]
    if len(arguments) not in (1, 2):
        sys.exit("usage: python forms_evaluate.py <code> [<forms.tsv>] [-v]")
    evaluate(arguments[0], arguments[1] if len(arguments) > 1 else BASE / arguments[0] / "forms.tsv", "-v" in sys.argv)
