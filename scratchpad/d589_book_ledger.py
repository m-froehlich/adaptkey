# D-589 ledger booking (Guide 7c rule 6: ledger FIRST, then version.txt) + version.txt bump.
# Q17 "verb-tail purge": weight 3, core y; de x, en n (documented), every other language -.
import io
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LEDGER = ROOT / "dictionaries" / "quality_ledger.tsv"
VERSION = ROOT / "dictionaries" / "de" / "version.txt"

raw = io.open(LEDGER, encoding="utf-8", newline="").read()
nl = "\r\n" if "\r\n" in raw else "\n"
trailing = raw.endswith(nl)
lines = raw.split(nl)
if trailing:
    lines = lines[:-1]

# locate header to learn the language column order, then build the row to match
hdr_i = next(i for i, l in enumerate(lines) if l.startswith("id\t"))
langs = lines[hdr_i].split("\t")[6:]
assert langs[4] == "de" and langs[6] == "en", langs
cells = ["-"] * len(langs)
cells[4] = "x"   # de
cells[6] = "n"   # en: no minted verb tail to purge (see Guide Q17 section)
row = "\t".join([
    "Q17",
    "3",
    "y",
    "verb-tail purge (unattested minted freq-1 verb forms removed; real rare forms inherit via the lemma family, M10)",
    "D-589 (de) / blueprint rest = D-592",
    "Q17",
] + cells)

assert not any(l.startswith("Q17\t") for l in lines), "Q17 already booked"
lines.insert(hdr_i + 1, row)  # keep rows in id order: after the header, Q01.. stay above
# rows are listed Q01..Q16 then? verify: they are listed after header in id order; insert after last Q row
qi = max(i for i, l in enumerate(lines) if l.startswith("Q") and l.split("\t")[0].startswith("Q"))
lines.remove(row)  # undo the header-adjacent insert; we insert after the last Q row instead
lines.insert(qi + 1, row)

with io.open(LEDGER, "w", encoding="utf-8", newline="") as fh:
    fh.write(nl.join(lines) + (nl if trailing else ""))

old = io.open(VERSION, encoding="utf-8", newline="").read()
assert old.strip() == "59", old
with io.open(VERSION, "w", encoding="utf-8", newline="") as fh:
    fh.write("60\n")

print("Q17 booked; de version.txt 59 -> 60")
