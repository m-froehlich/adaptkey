# D-592 audit corrections, chip-approved 2026-11-29 (see d592_audit_report.md):
# F1: book Q13 en as "x" retroactively (D-513 phase E applied the hints delta to the bundled
#     asset itself; the D-597 archaeology missed it - en has no catalog entry/comment trail).
# F3: the header rule's "n" example cites Q13/az whose cell is "-"; the table's only actual
#     "n" case is Q17/en. Comment-only fix.
# Column-indexed by header names, so no hand-counted tab surgery. Verifies en's column sum.

import sys

PATH = "dictionaries/quality_ledger.tsv"

with open(PATH, encoding="utf-8", newline="") as f:
    lines = f.read().splitlines()

changed = []

# F3: header comment example fix
for i, ln in enumerate(lines):
    if "az's reform-conform hints for Q13" in ln:
        lines[i] = ln.replace(
            "e.g. az's reform-conform hints for Q13",
            "e.g. the measured-no-tail case Q17/en",
        )
        changed.append(f"F3 header line {i+1}")
        break
else:
    sys.exit("F3 target line not found")

# F1: Q13 row, en column -> x, source note appended
header = next(ln for ln in lines if ln.startswith("id\t"))
cols = header.split("\t")
en_idx = cols.index("en")
q13_i = next(i for i, ln in enumerate(lines) if ln.startswith("Q13\t"))
cells = lines[q13_i].split("\t")
if cells[en_idx] != "-":
    sys.exit(f"unexpected Q13 en cell: {cells[en_idx]!r}")
cells[en_idx] = "x"
src_idx = cols.index("source")
cells[src_idx] += (
    "; en booked retrospectively by the D-592 audit"
    " (D-513 phase E applied the delta to the bundled asset itself)"
)
lines[q13_i] = "\t".join(cells)
changed.append(f"F1 Q13 row line {q13_i+1}, en col {en_idx}")

with open(PATH, "w", encoding="utf-8", newline="") as f:
    f.write("\n".join(lines) + "\n")

# Verify: en column sum (weights of x cells) must now be 27
w_idx = cols.index("weight")
total = 0
for ln in lines:
    if not ln or ln.startswith("#") or ln.startswith("id\t"):
        continue
    c = ln.split("\t")
    if len(c) > en_idx and c[en_idx] == "x":
        total += int(c[w_idx])
print("changed:", changed)
print("en column sum:", total, "(expected 27)")
sys.exit(0 if total == 27 else 1)
