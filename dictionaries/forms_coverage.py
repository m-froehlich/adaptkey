# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): how much of a dictionary its form layer explains, and which frequent words it does not.
#
#   python forms_coverage.py <code> [number of samples]
#
# "By use" weights each word with its frequency. OTHER alone (adverbs, conjunctions, foreign words) has no inflection as a rule.

import sys
from collections import Counter, defaultdict

import word_forms


def main(code, samples):
    path = word_forms.dictionary_path(code)
    forms = word_forms.read(path.with_name("forms.tsv"))
    with open(path, encoding="utf-8") as f:
        rows = [line.rstrip("\n").split("\t") for line in f if line.strip()]
    words, explained, use, used, linked = Counter(), Counter(), Counter(), Counter(), Counter()
    missing = defaultdict(list)
    for row in rows:
        kind = row[2] if len(row) > 2 and row[2] in ("OTHER", "PROPER_NOUN") else "NOUN/VERB/ADJECTIVE"
        words[kind] += 1
        use[kind] += int(row[1])
        linked[kind] += len(row) > 3 and bool(row[3])
        if forms.lexemes_of(row[0]):
            explained[kind] += 1
            used[kind] += int(row[1])
        else:
            missing[kind].append((int(row[1]), row[0]))
    for kind in sorted(words):
        print(f"{kind}: {explained[kind]} of {words[kind]} words explained ({explained[kind] / words[kind]:.1%}, by use "
              f"{used[kind] / max(1, use[kind]):.1%}), {linked[kind]} with a lemma link")
        print("  frequent and unexplained: " + " ".join(word for _, word in sorted(missing[kind], reverse=True)[:samples]))


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit("usage: python forms_coverage.py <code> [number of samples]")
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) == 3 else 40)
