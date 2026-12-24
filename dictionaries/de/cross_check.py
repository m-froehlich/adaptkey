# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): compares the German forms.tsv with german-pos-dict (Morphy, extended by korrekturen.de; CC
# BY-SA 4.0), a source that does not stem from Wiktionary. It only reports. Since build_forms.py orders variants by the same
# source, the remaining differences are what counts: forms and genders the two really disagree about.
#
#   python de/cross_check.py [-v]      needs dumps/german-pos-dict/german.dict
#
# For every lexeme both know (same lemma, part of speech and, for nouns, a common gender) and every function both fill, the
# form that comes first here must be among the forms there.

import random
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import second_source  # noqa: E402
import word_forms  # noqa: E402

def main(verbose):
    forms = word_forms.read(Path(__file__).with_name("forms.tsv"))
    lemmas = {forms.lemma(x) for x in forms.lexemes}
    other = defaultdict(lambda: defaultdict(set))
    genders = defaultdict(set)
    for form, lemma, pos, bundle, gender in second_source.entries():
        if lemma in lemmas:
            other[lemma, pos, gender][bundle].add(form)
            if gender:
                genders[lemma].add(gender)
    result = defaultdict(Counter)
    samples = defaultdict(list)
    for lexeme in forms.lexemes:
        lemma, features = forms.lemma(lexeme), set(lexeme[3].split(";"))
        kind = "compound" if "*COMP" in features else "rare" if "*RARE" in features else lexeme[2]
        if lexeme[2] not in ("N", "ADJ", "V"):
            continue
        if lexeme[2] == "N":
            known = [other[lemma, "N", g] for g in features & genders[lemma]] or \
                    ([other[lemma, "N", g] for g in genders[lemma]] if "PLONLY" in features else [])
            if not known and genders[lemma]:
                result[kind]["other gender"] += 1
                samples[kind, "other gender"].append(f"{lemma}({lexeme[3]}/{','.join(sorted(genders[lemma]))})")
                continue
        else:
            known = [other[lemma, lexeme[2], None]] if (lemma, lexeme[2], None) in other else []
        if not known:
            result[kind]["unknown there"] += 1
            continue
        first = {}
        for surface, bundles in sorted(forms.cells(lexeme).items(), key=lambda c: all("*" in b for b in c[1])):
            for b in bundles:
                if "*" not in b:
                    first.setdefault(b, surface)
        wrong = []
        for b, surface in first.items():
            there = set().union(*(k.get(b, set()) for k in known))
            if there and surface not in there:
                wrong.append(f"{lemma} {b}: {surface} / {'/'.join(sorted(there))}")
            elif there:
                result[kind]["functions agree"] += 1
        result[kind]["agree" if not wrong else "differ"] += 1
        result[kind]["functions differ"] += len(wrong)
        if wrong:
            samples[kind, "differ"].append(wrong[0])
    for kind, counts in result.items():
        total = counts["functions agree"] + counts["functions differ"]
        print(f"{kind}: {dict(counts)}  functions: {100 * counts['functions agree'] / max(1, total):.2f} %")
    random.seed(1)
    for key, words in samples.items():
        shown = words if len(words) <= 60 or not verbose else words[:30] + random.sample(words[30:], 30)
        if verbose:
            print(f"\n{key[0]} {key[1]} ({len(words)}, most common first, then random):\n  " + " | ".join(shown))


if __name__ == "__main__":
    main("-v" in sys.argv)
