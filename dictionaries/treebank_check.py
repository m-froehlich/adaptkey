# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): an independent examination of a language's paradigms with real, hand-annotated sentences.
#
#   python treebank_check.py <code> [forms]     dumps/<code>/paradigms.tsv, or with "forms" the finished <code>/forms.tsv
#
# Reads the treebanks of Universal Dependencies in dumps/ud/<code>_*.conllu. For every noun, adjective and verb it asks: is the
# base form known, does it have this form, and with this function? The treebanks are only read here, nothing of them is shipped.

import re
import sys
from collections import Counter, defaultdict

import word_forms
from more_sources import cyrillic, treebank_words


def main(code, finished):
    forms, lemmas = defaultdict(set), set()
    if finished:
        loaded = word_forms.read(word_forms.dictionary_path(code).with_name("forms.tsv"))
        paradigms = ((loaded.lemma(x), x[2], x[3], loaded.cells(x)) for x in loaded.lexemes)
    else:
        paradigms = word_forms.read_paradigms(word_forms.BASE / "dumps" / code / "paradigms.tsv")
    for lemma, pos, _, cells in paradigms:
        lemmas.add((lemma.lower(), pos))
        for surface, bundles in cells.items():
            forms[lemma.lower(), pos, surface.lower()].update(frozenset(b.split(";")) for b in bundles)
    counts = defaultdict(Counter)
    wrong = Counter()
    for path in sorted((word_forms.BASE / "dumps" / "ud").glob(f"{code}_*.conllu")):
        if "train" in path.name:
            # more_sources.py learns from some of these parts.
            continue
        for surface, lemma, pos, features, given in treebank_words(path):
            wanted = features - {"IND", "POS", "MASC", "FEM", "NEUT", "ACT", "PASS"}
            if code == "sr":
                surface, lemma = cyrillic(surface), cyrillic(lemma)
            if "LOC" in wanted and code == "ru":
                wanted = wanted - {"LOC"} | {"PREP"}
            if "IMP" in wanted:
                wanted -= {"PRS"}
            if code in ("tr", "az") and pos == "V" and "PRS" in wanted and given.get("Aspect") == "Hab":
                wanted = wanted - {"PRS"} | {"AOR"}
            if "NFIN" in wanted:
                wanted = {"NFIN"}
            if pos != "V":
                wanted -= {"1", "2", "3"}
            if code == "sv" and pos == "ADJ":
                wanted -= {"NOM"}
            if pos == "V" and code in ("tr", "az", "uz"):
                back = re.search("[aıou][^aıoueəiöü]*$", lemma)
                lemma += "" if lemma.endswith(("mak", "mek", "moq")) else {"tr": "mak" if back else "mek", "az": "maq" if back else "mək", "uz": "moq"}[code]
            if code == "el" and "PST" in wanted:
                wanted = wanted - {"PST"} | {"AOR" if given.get("Aspect") == "Perf" else "IPFV"}
            if code in ("da", "nb", "sv") and "PTCP" in wanted:
                wanted -= {"SG", "PL"}
            if "PTCP" in wanted:
                wanted -= {"PRS", "PST", "1", "2", "3"}
            if code == "lt" and "3" in wanted:
                wanted -= {"SG", "PL"}
            if given.get("VerbForm") in ("Conv", "Sup", "Ger", "Vnoun"):
                wanted = set()
            count = counts[pos]
            count["all"] += 1
            if (lemma, pos) not in lemmas:
                continue
            count["lemma"] += 1
            bundles = forms.get((lemma, pos, surface))
            if not bundles:
                wrong[f"{lemma} has no {surface}"] += 1
                continue
            count["form"] += 1
            if any(wanted <= b for b in bundles):
                count["function"] += 1
            else:
                wrong[f"{surface} is not {';'.join(sorted(wanted))}"] += 1
    for pos, count in counts.items():
        known = max(1, count["lemma"])
        print(f"{code} {pos}: {count['all']} words, base form known {count['lemma'] / count['all']:.1%}; of these form known "
              f"{count['form'] / known:.1%}, with the right function {count['function'] / known:.1%}")
    print("  " + " ; ".join(f"{text} ({n})" for text, n in wrong.most_common(28)))


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit("usage: python treebank_check.py <code> [forms]")
    main(sys.argv[1], len(sys.argv) == 3)
