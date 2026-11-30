# D-589 analysis: measure the freq<=1 VERB tail, its bigram/lemma touchpoints, and
# emit the review-list inputs (purge list + keepers) for the chip decision.
# Run from repo root: python scratchpad/d589_analyze.py
import io
import collections
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DICT = ROOT / "dictionaries" / "de" / "dict.tsv"
BIGRAM = ROOT / "dictionaries" / "de" / "bigram.tsv"
OUT_PURGE = ROOT / "scratchpad" / "d589_purge_rows.tsv"
OUT_KEEP = ROOT / "scratchpad" / "d589_keep_raise.tsv"

rows = [l.rstrip("\n").split("\t") for l in io.open(DICT, encoding="utf-8")]
headerless = rows  # dict.tsv has no header row (first row IS 'der')
data = headerless  # keep naming simple

tail = [r for r in data if len(r) > 1 and r[1].isdigit() and int(r[1]) <= 1]
pos = collections.Counter(r[2] for r in tail)
with_lemma = [r for r in tail if len(r) > 3]
print(f"total dict rows: {len(data)}")
print(f"tail (freq<=1): {len(tail)}  POS: {dict(pos)}")
print(f"tail with lemma col: {len(with_lemma)}, without: {len(tail) - len(with_lemma)}")

bi = [l.rstrip("\n").split("\t") for l in io.open(BIGRAM, encoding="utf-8") if l.strip()]
tailset = set(r[0] for r in tail)
hits = [r for r in bi[1:] if (len(r) > 1 and r[0] in tailset) or (len(r) > 1 and r[1] in tailset)]
print(f"bigram rows touching tail: {len(hits)}")
for r in hits:
    print(f"  {r[0]} -> {r[1]} mass {r[2]}")

# rows outside the tail whose lemma target sits inside the tail
serves = [r for r in data if len(r) > 3 and r[3] in tailset]
print(f"rows whose lemma target is a tail word: {len(serves)}")

# keepers: tail surfaces attested by D-584's curated du->X chat-context ladder
keep = sorted(set(r[1] for r in hits if r[1] in tailset) | set(r[0] for r in hits if r[0] in tailset))
keeprows = [r for r in tail if r[0] in keep]
mass = {r[1]: int(r[2]) for r in hits if r[1] in tailset}
print("keepers (keep + raise to max(bigram mass, 200), D-584 add-rule):")
with io.open(OUT_KEEP, "w", encoding="utf-8", newline="") as f:
    for r in keeprows:
        newf = max(mass[r[0]], 200)
        f.write("\t".join([r[0], str(newf)] + r[2:]) + "\n")
        print(f"  {r[0]:<12} {r[1]} -> {newf}  ({'/'.join(r[2:])})")

purge = [r for r in tail if r[0] not in set(keeprows_ := keep)]
with io.open(OUT_PURGE, "w", encoding="utf-8", newline="") as f:
    for r in purge:
        f.write("\t".join(r) + "\n")
print(f"purge rows: {len(purge)}  (with lemma col: {sum(1 for r in purge if len(r) > 3)})")
print(f"after purge dict rows: {len(data) - len(purge)}")
