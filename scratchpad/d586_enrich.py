# D-586: enrich the silent-class rare sides with their full dict rows (POS, lemma)
# and write the review-list working file. Read-only over dict.tsv.
import csv
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "dictionaries"))
from confusables_scan import scan  # noqa: E402

AGGRESSIVE_BAR = 0.70
root = Path(__file__).resolve().parents[1]
dict_path = root / "dictionaries" / "de" / "dict.tsv"

rows = {}
for line in dict_path.read_text(encoding="utf-8").splitlines():
    parts = line.split("\t")
    if len(parts) >= 2:
        pos = parts[2] if len(parts) > 2 else ""
        lemma = parts[3] if len(parts) > 3 else ""
        rows[parts[0]] = (int(parts[1]), pos, lemma)

silent = [f for f in scan(str(dict_path), "qwertz", 1) if f[0] >= AGGRESSIVE_BAR]
rare = {}
for score, risky, rf, safe, sf in silent:
    rare.setdefault(risky, []).append((score, safe, sf, rf))

out = root / "scratchpad" / "d586_rare_enriched.tsv"
with out.open("w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, delimiter="\t", lineterminator="\n")
    w.writerow(["rare", "freq", "pos", "lemma", "n_pairs", "worst_score", "partners"])
    for word in sorted(rare, key=lambda x: (rows.get(x, (0, "", ""))[1], x)):
        info = rows.get(word)
        if info is None:
            print(f"MISSING ROW for {word}")
            continue
        freq, pos, lemma = info
        partners = rare[word]
        worst = max(p[0] for p in partners)
        ps = "; ".join(f"{s:.2f}>{safe}({sf})" for s, safe, sf, _ in partners)
        w.writerow([word, freq, pos, lemma, len(partners), f"{worst:.3f}", ps])

# quick class census
from collections import Counter  # noqa: E402
freq1_verb = [w for w in rare if rows[w][0] <= 1 and rows[w][1] == "VERB"]
print(f"rare sides total: {len(rare)}")
print(f"  freq<=1 VERB rows (the D-462 minted class, M9 territory): {len(freq1_verb)}")
cap = [w for w in rare if w[0].isupper()]
print(f"  capitalised surfaces: {len(cap)}")
print(f"  freq<=1 total: {sum(1 for w in rare if rows[w][0] <= 1)}")
print(f"  freq 2..20: {sum(1 for w in rare if 2 <= rows[w][0] <= 20)}")
print(f"  freq 21..100: {sum(1 for w in rare if 21 <= rows[w][0] <= 100)}")
print(f"  freq >100: {sum(1 for w in rare if rows[w][0] > 100)}")
print(f"written: {out}")
