# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 docs: append History section 697 to the CP1252 tail of AdaptKey-History.md
# (byte-consistent append, the established History-tail form). Run from the repo root:
# python scratchpad/d661_history_append.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-History.md")

SECTION = """
## §697 - Die Übersichtsseite "Was AdaptKey alles kann" wird kategorisiert und nach Wichtigkeit geordnet: 48 Einträge werden 42, die Fußnote wird Eintrag (D-661)

Nutzer-Anfrage (2026-12-19): die Seite soll nach Wichtigkeit sortieren statt nach Entstehungsalter, in Kategorien ("Sicherheit", "Komfort" &c.), und einzelne Punkte sollen rausfliegen oder zusammengelegt werden - "Adaptives Tipp-Modell muss auf Platz 1. Die App heißt AdaptKey."

Die sechs Kategorien: Das Prinzip (f01 Adaptives Tipp-Modell führt, dann die beförderte Fußnote als f49 "Eine Seite für alles", dann die optionale KI f16 direkt vor ihren eigenen Wirkungen f48 Kasus-Chips und f15 Nächste-Wort-Vorhersage), Sicherheit & Kontrolle (f18 nachweisbar offline, f46 Passwortfelder, f19/f20/f23 Login-Hilfen, f22/f30/f38/f12 Lern-Kontrolle), Korrektur & Rechtschreibung (f02/f03/f24/f25/f29/f04/f37), Tippen & Komfort (f39/f10/f36/f08/merge-f13/f33/f07/f11/f26/f21), Sprachen (f09/f17/f28) und Zwischenablage & Extras (merge-f14/f32/f35/f44/f45/f47/f40/f27).

Zusammenlegungen: f34 (Doppeltipp-Kasus-Flip, D-472-followup) in f13 - ein Feature, zwei Gesten, der Doppeltipp-Text zieht in die f13-Beschreibung; f31 (erste Zeile/Code-Chips) in f14; f43 (Paket-Versionen/-Qualität, D-597..D-602) als Schlusssatz in f28. Neu formuliert: f04 nennt jetzt die D-348-Einstellung (Doppel-Backspace oder einfach, je nach Schalter), f07 heißt "Zahlenreihe ein- oder ausblenden" (die feste Reihe ist Standard, die Umschaltbarkeit ist der Punkt), f17 wird zum bescheidenen "Automatischer Sprachwechsel" (seit D-398 gilt der Wechsel für jede installierte Sprache, der alte Titel klang nach Vollautomatik), f20 wird "Optional: E-Mails und Namen aus Kontakten" (ContactNamesSource, D-191, trägt die Namen längst mit). Raus: f05/f06 (Langdruck-Popups sind Standardverhalten - Gboard macht es genauso, die Feature-Hinweise erklären sie ohnehin im Moment des Nutzens) und f41/f42 (App-Verhalten, keine Katalog-Funktionen); die D-518-Fußnote steigt zum vollen Eintrag f49 auf, ihr kursiver Nachtrags-View in der Activity fällt damit weg.

Umsetzung: FeatureCatalog.kt (SECTIONS mit sechs Kategorien, ENTRIES als flatMap darüber - die Tests und die Activity bleiben an der flachen Liste hängbar), FeatureOverviewActivity.kt (Kopfzeilen-View je Sektion, fett und eine Stufe größer; der Fußnoten-Block samt NOTE_SPACING_DP ist weg), values/strings.xml per Hand, alle 31 Übersetzungsordner über das byte-level-Skript scratchpad/d661_strings.py (35 Änderungen je Datei: 20 Zugaben/Ersetzungen aus den vier d661_strings_data*-Modulen, 15 Entfernungen); der erste Lauf steckte die cat-Zugaben in umgekehrter Reihenfolge hinter den Anker (jede direkt nach d89_learn_more eingefügt, die nächste schob die vorige nach unten) - git-restore der 31 Ordner, zweiter Lauf mit rückwärts iterierten Zugaben, danach XML-/Namensmengen-/Anker-/BOM-Check über scratchpad/d661_verify_strings.py (32 mal ok, 477 Strings je Datei) und der UiLocaleConsistencyTest grün. FeatureCatalogTest um den Sektions-Check erweitert (flatMapping-Identität, unique Sektionstitel, keine leere Sektion), der RoboTest zählt jetzt ENTRIES + SECTIONS + Reset-Link und prüft Kopfzeile, ersten und letzten Eintrag. Gezielte Tests (FeatureCatalogTest, RoboTest, UiLocaleConsistencyTest) grün, volle Suite grün (Debug-Variante, 2571 Tests, 0 Failures); Bump 1.5.48 -> 1.5.49 folgt in seinem eigenen Commit; Push fährt der Nutzer.
"""

raw = PATH.read_bytes()
if SECTION.encode("cp1252")[:64] in raw[-2000:]:
    print("section already appended, skipping")
else:
    PATH.write_bytes(raw + SECTION.encode("cp1252"))
    print("appended §697")
