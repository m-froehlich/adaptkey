# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 docs: insert the Progress entry above the D-660 entry (newest on top), fully
# byte-level - Progress.md is UTF-8-headed with cp1252 additions further down, so the
# entry is inserted as cp1252 bytes without touching the rest of the file. Run from
# the repo root: python scratchpad/d661_progress_insert.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")

ANCHOR = b"- **D-660 ["
ENTRY = (
    '- **D-661 [Feature Overview Categories - die Übersichtsseite "Was AdaptKey alles kann" wird '
    'kategorisiert und nach Wichtigkeit geordnet: sechs Sektionen mit Kopfzeilen (Das Prinzip / '
    'Sicherheit & Kontrolle / Korrektur & Rechtschreibung / Tippen & Komfort / Sprachen / '
    'Zwischenablage & Extras), f01 führt ("Die App heißt AdaptKey"), die D-518-Fußnote steigt als '
    'f49 "Eine Seite für alles" zum Eintrag auf, f16 rückt vor ihre eigenen Wirkungen (f48 Kasus-'
    'Chips, f15 Nächste-Wort-Vorhersage); Zusammenlegungen f34 in f13 (ein Fall-Feature, zwei '
    'Gesten), f31 in f14 (ein Zwischenablage-Feature), f43 in f28 (Versionen/Qualität als '
    'Schlusssatz); Umformulierungen f04 (Doppel-ODER-Einfach-Backspace je nach D-348-Schalter), '
    'f07 ("Zahlenreihe ein- oder ausblenden" - die Umschaltbarkeit ist der Punkt), f17 (bescheidener '
    '"Automatischer Sprachwechsel", gilt seit D-398 für jede installierte Sprache), f20 ("Optional: '
    'E-Mails und Namen aus Kontakten", ContactNamesSource trägt die Namen längst); raus: f05/f06 '
    '(Langdruck-Popups sind Standardverhalten, die Feature-Hinweise erklären sie im Moment des '
    'Nutzens) und f41/f42 (App-Verhalten, keine Katalog-Funktionen) - 48 Einträge werden 42, '
    'FeatureOverviewActivity rendert Sektions-Kopfzeilen, alle 32 Sprachdateien angepasst] - '
    'IMPLEMENTIERT (2026-12-19, History §697): FeatureCatalog.kt (SECTIONS mit sechs Kategorien, '
    'ENTRIES als flatMap darüber), FeatureOverviewActivity.kt (Kopfzeilen-View je Sektion, der '
    'Fußnoten-Block fällt weg), values/strings.xml per Hand, alle 31 Übersetzungsordner über das '
    'byte-level-Skript scratchpad/d661_strings.py (35 Änderungen je Datei: 20 Zugaben/Ersetzungen, '
    '15 Entfernungen); der erste Lauf steckte die cat-Zugaben in umgekehrter Reihenfolge hinter den '
    'Anker (jede direkt nach d89_learn_more) - git-restore der 31 Ordner, zweiter Lauf mit '
    'rückwärts iterierten Zugaben, XML-/Anker-/CRLF-Check über scratchpad/d661_verify_strings.py '
    '(32 mal ok) und der UiLocaleConsistencyTest grün. FeatureCatalogTest um den Sektions-Check '
    'erweitert (flatMappingsleichheit, unique Sektionstitel), der RoboTest zählt ENTRIES + '
    'SECTIONS + Reset-Link und prüft Kopfzeile sowie ersten/letzten Eintrag. Gezielte Tests und '
    'volle Suite grün (Debug-Variante); Bump 1.5.48 -> 1.5.49 folgt in seinem eigenen Commit; '
    'Push fährt der Nutzer.**\r\n\r\n'
).encode("cp1252")

raw = PATH.read_bytes()
if "- **D-661 [Feature Overview Categories" .encode("cp1252") in raw:
    print("entry already present, skipping")
elif ANCHOR not in raw:
    print("anchor not found")
    raise SystemExit(1)
else:
    i = raw.find(ANCHOR)
    PATH.write_bytes(raw[:i] + ENTRY + raw[i:])
    print("inserted D-661 above D-660 at byte", i)
