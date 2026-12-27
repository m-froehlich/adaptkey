# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 followup docs: extend the D-661 Progress entry with the catalog's editorial
# bar - the strategic guard so a future "please complete the overview page" request
# does not quietly reintroduce the entries that left or re-split the merged ones.
# Byte-level cp1252, the entry's own encoding. Run from the repo root:
# python scratchpad/d661_progress_editorial_bar.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")

# The D-661 entry's tail (it ends directly above the D-660 entry).
NEEDLE = "Commit; Push fährt der Nutzer.**".encode("cp1252")

INSERTION = (
    "Commit; Katalog-Schranke für jede künftige Runde - auch für ein schlichtes "
    "\"die Übersichtsseite bitte vervollständigen\": die Seite ist ein kuratierter Pitch in "
    "Nutzer-Wertigkeit, kein Bestandsverzeichnis alles User-facingen; ein Eintrag gehört nur "
    "hinein, wenn er etwas sagt, das man von einer guten FremdTastatur nicht ohnehin erwartet "
    "(echter AdaptKey-USP oder täglicher Nutzen); Standardverhalten, das Gboard & Co. genauso "
    "haben, bekommt nie einen eigenen Eintrag, sondern lebt höchstens als Halbsatz in einem "
    "größeren (die Langdruck-Popups stecken so in f49); App-Verhalten (Ansagen, Hinweis-Chips, "
    "Statusanzeigen) ist kein Feature; eine Fähigkeit ist ein Eintrag - Gesten, Varianten und "
    "Schalter derselben Fähigkeit falten in den bestehenden, statt eigene zu bekommen; "
    "ausgeschiedene und zusammengelegte Einträge bleiben es - ein Refresh ergänzt nur, was die "
    "Schranke nimmt, und fasst sonst nur im Wortlaut an (die Schranke steht auch im "
    "FeatureCatalog-KDoc); Push fährt der Nutzer.**"
).encode("cp1252")

raw = PATH.read_bytes()
if "Katalog-Schranke für jede künftige Runde".encode("cp1252") in raw:
    print("bar already present, skipping")
elif raw.count(NEEDLE) != 1:
    print("needle not unique:", raw.count(NEEDLE))
    raise SystemExit(1)
else:
    PATH.write_bytes(raw.replace(NEEDLE, INSERTION, 1))
    print("editorial bar appended to the D-661 Progress entry")
