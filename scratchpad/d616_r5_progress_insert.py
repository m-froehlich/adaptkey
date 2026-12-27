# -*- coding: utf-8 -*-
# D-616.5 - Progress-Addendum hinter Runde-4-Zeile (803) einfuegen.
path = "doc/books/AdaptKey-Progress.md"
lines = open(path, encoding="utf-8").read().split("\n")
anchor_tail = "Plan-Chips Runde 4 gestempelt; Runde 5 (Q04/en, Paradigma-Vervollst\u00e4ndigung) bleibt als letzte Runde."
l = lines[802]
assert l.endswith(anchor_tail), repr(l[-120:])
add = open("scratchpad/d616_r5_progress_addendum.txt", encoding="utf-8").read().rstrip("\n")
assert add.startswith("  Runde 5 - IMPLEMENTED")
lines[802] = l + "\n" + add
open(path, "w", encoding="utf-8", newline="").write("\n".join(lines))
print("Progress: R5-Zusatz nach Zeile 803 eingefuegt (neue Zeile 804, Laenge", len(lines[803]), ")")
