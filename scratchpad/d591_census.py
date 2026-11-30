# D-591 (M11, EN colloquial register round) - the §7d rule-1 census + rule-3 neighbour check.
# Read-only over app/src/main/assets/en/dict.tsv. Prints, per candidate:
#   - the exact/fold surfaces found (word, freq, POS, lemma, rank-by-freq)
#   - fold-collision partners (a second surface with the same lowercase key)
#   - edit-distance-1 (sub/ins/del, lowercase-folded) dict neighbours with freq
# plus anchor words for floor calibration and the dict's overall shape.
import io, sys
from collections import defaultdict

PATH = "app/src/main/assets/en/dict.tsv"

rows = []  # (word, freq, pos, lemma)
with io.open(PATH, encoding="utf-8", newline="") as f:
    for line in f:
        line = line.rstrip("\n")
        if not line:
            continue
        p = line.split("\t")
        rows.append((p[0], int(p[1]), p[2] if len(p) > 2 else "", p[3] if len(p) > 3 else ""))

by_fold = defaultdict(list)
for w, fr, pos, lem in rows:
    by_fold[w.lower()].append((w, fr, pos, lem))

order = sorted(rows, key=lambda r: -r[1])
rank = {}
for i, (w, fr, pos, lem) in enumerate(order, 1):
    rank.setdefault(w.lower(), i)

print(f"total rows: {len(rows)}")
freqs = sorted((r[1] for r in rows), reverse=True)
for band in (100, 1000, 5000, 10000, 20000, 50000):
    print(f"  rows with freq >= {band}: {sum(1 for x in freqs if x >= band)}")
for anchor in ("very", "just", "now", "well", "always", "maybe", "really", "thanks", "hello"):
    fr = by_fold.get(anchor)
    print(f"anchor {anchor}: {fr[0][1] if fr else 'MISSING'} (rank {rank.get(anchor)})")

CANDS = ["gonna", "wanna", "ok", "okay", "really", "btw", "idk", "fyi", "thx", "pls",
         "y'all", "lol", "omg", "haha", "nope", "c'mon", "dunno", "lmao", "tbh", "ngl",
         "imo", "brb", "yeah", "kinda", "gotta", "asap", "hmu", "sorry", "thanks"]
ALPHA = "abcdefghijklmnopqrstuvwxyz'"

print("\n== census ==")
for c in CANDS:
    hits = by_fold.get(c.lower())
    if not hits:
        print(f"{c}: MISSING (fold)")
    else:
        for w, fr, pos, lem in hits:
            print(f"{c}: {w!r} freq={fr} pos={pos} lemma={lem!r} rank={rank.get(w.lower())}")

print("\n== edit-distance-1 neighbours (folded, freq>=20 shown, cap 8 per target) ==")
lower_words = {}
for w, fr, pos, lem in rows:
    lw = w.lower()
    if fr > lower_words.get(lw, (0,))[0]:
        lower_words[lw] = (fr, w)
lower_set = set(lower_words)

def d1_variants(w):
    out = set()
    for i in range(len(w)):
        out.add(w[:i] + w[i+1:])                       # deletion
        out.add(w[:i] + "_" + w[i] + w[i+1:])          # placeholder for substitutions below
    for i in range(len(w)):
        for ch in ALPHA:
            out.add(w[:i] + ch + w[i+1:])              # substitution
    for i in range(len(w) + 1):
        for ch in ALPHA:
            out.add(w[:i] + ch + w[i:])                # insertion
    out.discard(w)
    return out

for c in ["gonna", "wanna", "ok", "okay", "really", "btw", "idk", "fyi", "thx", "pls", "y'all"]:
    variants = {v for v in d1_variants(c.lower()) if v in lower_set}
    hits = sorted((lower_words[v][0], v) for v in variants)
    hits = [h for h in hits if h[0] >= 20][:8]
    print(f"{c}: {hits}")
