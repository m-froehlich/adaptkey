# -*- coding: utf-8 -*-
# D-616.5 - Confusables-Vorabcheck mit der ECHten Scanner-Logik (REPORT-ONLY).
# Identisch zu confusables_scan.py: nur keyboard-adjacente EINZEL-SUBSTITUTIONEN gleicher
# Laenge; score = ratio_factor (ln(ratio)/ln(500), clamp [0,1]); AGGRESSIVE auto bar 0.70
# <=> ratio >= 500^0.70 (D-573-Invariante); MEDIUM auto 0.75 <=> ratio >= 500^0.75.
import math
from collections import defaultdict

ADJ_ROWS = ["1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm"]
positions = {ch: (r, c) for r, row in enumerate(ADJ_ROWS) for c, ch in enumerate(row)}
adjacency = defaultdict(set)
for ch, (r, c) in positions.items():
    for other, (r2, c2) in positions.items():
        if other != ch and abs(r - r2) <= 1 and abs(c - c2) <= 1:
            adjacency[ch].add(other)


def ratio_factor(ratio):
    if ratio <= 1.0:
        return 0.0
    return min(1.0, math.log(ratio) / math.log(500.0))


AGGRESSIVE_BAR = 0.70  # ratio >= 500^0.70
freqs = {}
lemma_of = {}
for line in open("app/src/main/assets/en/dict.tsv", encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if len(p) >= 3:
        freqs[p[0]] = int(p[1])
        if len(p) == 4:
            lemma_of[p[0]] = p[3]

import re
DEC = {}
for line in open("scratchpad/d616_r5_decisions.tsv", encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if p[0] == "kind":
        continue
    if p[6] == "MINT":
        DEC[p[2]] = (p[0], p[1], int(p[4]))

words_by_len = defaultdict(list)
for w, f in freqs.items():
    words_by_len[len(w)].append(w)

findings = []
for m, (kind, lemma, fl) in DEC.items():
    word_set = set(words_by_len[len(m)])
    for i, ch in enumerate(m):
        for repl in adjacency.get(ch.lower(), ()):
            cand = m[:i] + (repl.upper() if ch.isupper() else repl) + m[i + 1:]
            if cand == m or cand not in word_set:
                continue
            if lemma_of.get(cand) == lemma or cand == lemma:
                continue  # Familien-Paar
            fc = freqs[cand]
            score = ratio_factor(fc / max(fl, 1))
            score_rev = ratio_factor(fl / max(fc, 1))
            s = max(score, score_rev)
            if s >= AGGRESSIVE_BAR:
                findings.append((s, m, fl, cand, fc))

findings.sort(key=lambda x: -x[0])
print(f"Mint-Paare >= AGGRESSIVE-Bar 0.70: {len(findings)}")
for s, m, fl, c, fc in findings:
    print(f"  {s:.3f}  {m}({fl}) <-> {c}({fc})")
print("=> keine neuen stillen Paare, wenn 0." if not findings else "=> HANDLUNG ERFORDERLICH")
