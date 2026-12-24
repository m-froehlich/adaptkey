# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): raises everyday words whose frequency Wikipedia undercounts ("hast", "müde", "Feierabend"),
# with the frequencies of wordfreq. Run once from dictionaries/:
#
#   python de/raise_d688.py <weight> <output>          the German dictionary was raised with 0.7
#
# TypingComparisonTest (app) compared the weights 0, 0.3, 0.5, 0.7 and 1 on everyday sentences: the more, the earlier the right
# word appears, but at 1 more slips turn into a wrong word again.
#
# A word is raised when wordfreq, scaled to dict.tsv, sees it more than MIN_RATIO times as often. <weight> says how far:
# 0 leaves it, 1 takes over the scaled value, 0.5 is the geometric mean of both. Nothing is ever lowered; the values earlier
# rounds set by hand stay if they are higher.
#
# Left alone: names, spellings wordfreq cannot tell apart (it folds "ß" to "ss", so "heisst" would inherit "heißt"), and
# words no source knows as German. A rare word next to a raised one is lifted to 1/75 of it (D-586's rule), so that it is not
# silently corrected.

import math
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.path.insert(0, str(Path(__file__).resolve().parent))
import confusables_scan  # noqa: E402
import second_sources  # noqa: E402
import vocabulary_d688 as vocabulary  # noqa: E402
import word_forms  # noqa: E402

HERE = Path(__file__).resolve().parent
MIN_RATIO = 3
MIN_SCALED = 5
# "Bus" became "bis" after an article.
BY_HAND = {"Bus": 1000}


def main(weight, target):
    frequencies = second_sources.wordfreq(vocabulary.DUMPS / "wordfreq" / "wordfreq-3.1.1.tar.gz", "de")
    rows = [line.split("\t") for line in (HERE / "dict.tsv").read_text(encoding="utf-8").splitlines()]
    forms = word_forms.read(HERE / "forms.tsv")
    unwanted = vocabulary.lists()["not raised"]
    folded = defaultdict(list)
    for row in rows:
        folded[row[0].casefold()].append(row[0])
    raised = {}
    for row in rows:
        word, old = row[0], int(row[1])
        scaled = frequencies.get(word.casefold(), 0) * vocabulary.SCALE
        if scaled < MIN_SCALED or scaled <= MIN_RATIO * old or word in unwanted or row[2] == "NOUN,PROPER_NOUN":
            continue
        # Of "heißt" and "heisst" the one with "ß" is the German spelling; "muß" and "muss" the other way round.
        if len(folded[word.casefold()]) > 1 or "ss" in word and forms_with_sharp_s(word, forms):
            continue
        if not forms.lexemes_of(word) and "OTHER" not in row[2].split(","):
            continue
        raised[word] = round(old * (scaled / old) ** weight)
        row[1] = str(raised[word])
    by_word = {row[0]: row for row in rows}
    for word, frequency in BY_HAND.items():
        by_word[word][1] = str(max(frequency, int(by_word[word][1])))
    lifted = 0
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "dict.tsv"
        while True:
            path.write_text("".join("\t".join(row) + "\n" for row in rows), encoding="utf-8")
            risky = [f for f in confusables_scan.scan(str(path), "qwertz", 1) if f[0] >= 0.70
                     and f[1].casefold() not in {"due", "sue", "ddr", "aks", "alge", "maa", "beete"}]
            if not risky:
                break
            for _, word, count, _, frequent in risky:
                by_word[word][1] = str(max(int(count) + 1, math.ceil(frequent / 75)))
                lifted += 1
    Path(target).write_bytes(("\n".join("\t".join(row) for row in rows) + "\n").encode("utf-8"))
    print(f"weight {weight}: {len(raised)} words raised, {lifted} neighbours lifted")


def forms_with_sharp_s(word, forms):
    """Whether a "ß" spelling of the word exists: every "ss" is tried."""
    at = word.find("ss")
    while at >= 0:
        if forms.lexemes_of(word[:at] + "ß" + word[at + 2:]):
            return True
        at = word.find("ss", at + 1)
    return False


if __name__ == "__main__":
    main(float(sys.argv[1]), sys.argv[2])
