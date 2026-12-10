# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-642 docs touch-up: unwrap the Progress D-642 entry's title into the book's one-line form.

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

path = Path("doc/books/AdaptKey-Progress.md")
text = path.read_bytes().decode("utf-8")

title = (
    "- **D-642 [Space-Update-Shortcut-Tip: beim ersten sichtbaren Einschalten des Space-Update-Markers\n"
    "(D-593/D-594) armiert, lehrt den D-595-Kürzel - Langdruck auf Space öffnet bei anstehendem Update\n"
    "direkt die Sprachpakete mit hervorgehobener aktiver Sprache; Bestandsinstallationen armieren bei\n"
    "der nächsten anstehenden-Update-Anzeige, verworfene Armierung heilt beim nächsten\n"
    "Marker-Refresh] - IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist\n"
    "bewusst für den Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend,\n"
    "Plan `space-update-shortcut-tip.md` bleibt in doc/plan/.**"
)
one = (
    "- **D-642 [Space-Update-Shortcut-Tip: beim ersten sichtbaren Einschalten des Space-Update-Markers "
    "(D-593/D-594) armiert, lehrt den D-595-Kürzel - Langdruck auf Space öffnet bei anstehendem Update "
    "direkt die Sprachpakete mit hervorgehobener aktiver Sprache; Bestandsinstallationen armieren bei "
    "der nächsten anstehenden-Update-Anzeige, verworfene Armierung heilt beim nächsten Marker-Refresh] "
    "- IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist bewusst für den "
    "Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend, Plan "
    "`space-update-shortcut-tip.md` bleibt in doc/plan/.**"
)

assert text.count(title) == 1, f"title anchor found {text.count(title)} times"
path.write_bytes(text.replace(title, one, 1).encode("utf-8"))
print("progress: D-642 title unwrapped to the one-line form")
