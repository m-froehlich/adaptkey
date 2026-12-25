# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): how many letters one types until the wanted word is among the three most frequent words that begin so.
#
#   python suggestion_effort.py <code> [other dict.tsv]     sentences from dumps/tatoeba/<code>.tsv
#
# A simplified keyboard: only the frequencies of the dictionary count, no context and no slips. Good enough to compare two states of one
# dictionary, not to compare languages.

import heapq
import random
import re
import sys
from collections import defaultdict

import word_forms


def effort(code, path):
    words = {}
    with open(path, encoding="utf-8") as rows:
        for row in rows:
            word, count = row.split("\t")[:2]
            words[word_forms.lower(word)] = max(words.get(word_forms.lower(word), 0), int(count))
    with open(word_forms.BASE / "dumps" / "tatoeba" / f"{code}.tsv", encoding="utf-8") as rows:
        sentences = [row.rstrip("\n").split("\t")[2] for row in rows]
    random.seed(1)
    sample = [word_forms.lower(w) for s in random.sample(sentences, min(3000, len(sentences))) for w in re.findall(r"[^\W\d_]+(?:['ʻʼ][^\W\d_]+)*", s)]
    wanted = {w[:i] for w in sample for i in range(1, len(w) + 1)}
    best = defaultdict(list)
    for word, count in words.items():
        for i in range(1, len(word) + 1):
            if word[:i] in wanted:
                heap = best[word[:i]]
                heapq.heappush(heap, (count, word))
                if len(heap) > 3:
                    heapq.heappop(heap)
    letters = sum(next((i for i in range(1, len(w)) if any(w == other for _, other in best[w[:i]])), len(w)) for w in sample)
    known = sum(w in words for w in sample)
    print(f"{code} {path}: {len(sample)} words, known {known / len(sample):.1%}, letters until among three {letters / len(sample):.3f} of {sum(map(len, sample)) / len(sample):.2f}")


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit("usage: python suggestion_effort.py <code> [dict.tsv]")
    effort(sys.argv[1], sys.argv[2] if len(sys.argv) == 3 else word_forms.dictionary_path(sys.argv[1]))
