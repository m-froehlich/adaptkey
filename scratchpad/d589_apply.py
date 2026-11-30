# D-589 apply: purge the 5,363 unattested freq<=1 VERB rows, raise the 9 D-584-ladder keepers
# (chip-approved via scratchpad/d589_review_list.md). Line endings and row order preserved.
import io
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DICT = ROOT / "dictionaries" / "de" / "dict.tsv"
PURGE = ROOT / "scratchpad" / "d589_purge_rows.tsv"
KEEP = ROOT / "scratchpad" / "d589_keep_raise.tsv"

raw = io.open(DICT, encoding="utf-8", newline="").read()
nl = "\r\n" if "\r\n" in raw else "\n"
trailing = raw.endswith(nl)
lines = raw.split(nl)
if trailing:
    lines = lines[:-1]

purge = {}
for l in io.open(PURGE, encoding="utf-8"):
    if l.strip():
        f = l.rstrip("\n").split("\t")
        purge[f[0]] = f
keep = {}
for l in io.open(KEEP, encoding="utf-8"):
    if l.strip():
        f = l.rstrip("\n").split("\t")
        keep[f[0]] = f

assert len(keep) == 9, keep.keys()
removed, raised = [], []
out = []
for l in lines:
    f = l.split("\t")
    w = f[0]
    if w in purge:
        assert f[1] == "1", f"purge target no longer freq 1: {f}"
        removed.append(w)
        continue
    if w in keep:
        new = keep[w]
        assert f[2:] == new[2:], f"keeper shape drifted: {f} vs {new}"
        out.append("\t".join(new))
        raised.append(w)
        continue
    out.append(l)

with io.open(DICT, "w", encoding="utf-8", newline="") as fh:
    fh.write(nl.join(out) + (nl if trailing else ""))

print(f"removed: {len(removed)}, raised: {len(raised)} -> {len(out)} rows, nl={nl!r} trailing={trailing}")
assert len(removed) == 5363, len(removed)
