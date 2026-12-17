# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-658 docs: insert the Progress entry above the D-657 entry (newest on top, UTF-8).
# Run from the repo root: python scratchpad/d658_progress_insert.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")

ANCHOR = '- **D-657 [Time Completion Chips - Uhrzeit-Chips aus bloßen Ziffernfolgen:'
ENTRY = (
    '- **D-658 [Feature Overview Refresh - die Übersichtsseite "Was AdaptKey alles kann" zieht nach: '
    'neun neue Einträge (Tastatur-Designs D-644, Feature-Hinweise D-559..D-566/619..D-628, '
    'Space-Update-Marker D-593..D-596, Paket-Versionen/-Qualität D-597..D-602, Emoji-Taste der '
    'untersten Reihe D-555, Sofort-Alt-Wisch Punkt/Komma D-632, Passwortfelder-Hygiene D-650, '
    'Uhrzeit-Chips D-657, Kasus-Motor der Mini-KI D-648/D-654) + fünf berichtigte Beschreibungen '
    '(f09 Layout-Follow D-615, f16 Qwen3 + Abschalt-Vermerk, f26 Glide-Knopf/Ziffern-Rückholung '
    'D-532/D-554, f32 Math-Seite auto-only D-635, f34 Gelerntes zieht mit D-646); der komplette '
    'Mini-LLM-Stand ist bewusst drin, obwohl der LLM-Verbrauch per §690 HARD-OFF fährt - f16 nennt '
    'die Abschaltung, der Kasus-Eintrag formuliert bedingt, die Reaktivierung braucht so keine '
    'zweite Katalogrunde] - IMPLEMENTIERT (2026-12-17, History §694): FeatureCatalog.kt (Kasus-'
    'Eintrag direkt neben f16, f40 bis f47 hinter f39), values/strings.xml per Hand, alle 31 '
    'Übersetzungsordner über das byte-level-Skript scratchpad/d658_strings.py (23 Änderungen je '
    'Datei); der erste Lauf steckte die Zugaben wegen des vor der Ersetzung berechneten '
    'Offsets mitten in fremde Zeilen - git-restore, zweiter Lauf in Text-Koordinaten, '
    'XML-/CRLF-Check über scratchpad/d658_verify_strings.py + UiLocaleConsistencyTest grün. '
    'Volle Suite grün (Debug-Variante, 2570 Tests, 0 Failures), assembleRelease grün; '
    'Gerätecheck folgt im nächsten Blick-APK.**\n\n'
)

text = PATH.read_text(encoding="utf-8")
if "D-658 [Feature Overview Refresh" in text:
    print("entry already present, skipping")
elif ANCHOR not in text:
    print("anchor not found")
    raise SystemExit(1)
else:
    text = text.replace(ANCHOR, ENTRY + ANCHOR, 1)
    PATH.write_text(text, encoding="utf-8")
    print("inserted D-658 above D-657")
