# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-658 docs: append History section 694 to the CP1252 tail of AdaptKey-History.md
# (byte-consistent append, the established History-tail form). Run from the repo root:
# python scratchpad/d658_history_append.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-History.md")

SECTION = """
## §694 - Die Übersichtsseite "Was AdaptKey alles kann" zieht nach: neun neue Einträge, fünf berichtigte Beschreibungen - der komplette Mini-LLM-Stand geht mit rein, trotz HARD-OFF (D-658)

Nutzer-Anfrage (2026-12-17): die Feature-Übersichtsseite (D-89) ist seit dem letzten Zuwachs (der D-516-Glide-Eintrag) nicht mehr aktuell, und der ganze Mini-LLM-Stand soll hinein, auch wenn die LLM-Features derzeit abgeschaltet sind ("Dann spare ich mir die nächste Aktualisierung").

Die neun neuen Einträge f40 bis f48: Tastatur-Designs (D-644), Feature-Hinweise (D-559 bis D-566/D-619 bis D-628), der Space-Update-Marker (D-593 bis D-596), Paket-Versionen und -Qualität (D-597 bis D-602), die Emoji-Taste der untersten Reihe (D-555), der Sofort-Alt-Wisch auf Punkt und Komma (D-632), die Passwortfelder-Hygiene (D-650), die Uhrzeit-Chips (D-657) und der Kasus-Motor der Mini-KI (D-648/D-654). Letzterer ist bewusst mit drin, obwohl der LLM-Verbrauch per §690 HARD-OFF fährt: f16 nennt die Abschaltung ausdrücklich (die Einstellungen bleiben ausgegraut, Rückkehr mit einem künftigen Update), der Kasus-Eintrag formuliert bedingt ("mit eingeschalteter Mini-KI") - die Reaktivierung braucht so keine zweite Katalogrunde. Die fünf berichtigten Beschreibungen: f09 (D-615: ein ausdrücklicher Sprachwechsel übernimmt das Layout der neuen Sprache), f16 (Qwen3, ~378 MB, Satzkontext - statt des alten Ein-Satz-Stands), f26 (der Glide-Knopf der Extra-Reihe, D-532, plus die Ziffern-Rückholung per Wisch-Hoch bei ausgeschalteter Zahlenreihe, D-554), f32 (die Math-Seite ist seit D-635 nur noch automatisch; Long-Press auf der kombinierten !?#-Taste bleibt der eine manuelle Weg) und f34 (D-646: der Doppeltipp zieht das Gelernte über das Wort mit).

Umsetzung: FeatureCatalog.kt (der Kasus-Eintrag rückt direkt neben den Mini-KI-Eintrag f16, f40 bis f47 hängen hinter f39 mit dem gewohnten Refresh-Kommentar), values/strings.xml per Hand, alle 31 Übersetzungsordner über das byte-level-Skript scratchpad/d658_strings.py (23 Änderungen je Datei: fünf Ersetzungen, achtzehn Zugaben). Der erste Lauf steckte die Zugaben wegen des vor der Ersetzung berechneten </resources>-Offsets mitten in fremde Zeilen (values-az fiel im Ressourcen-Merge auf) - git-restore der 31 Ordner, zweiter Lauf ganz in Text-Koordinaten, danach XML-Parse- und CRLF-Check über scratchpad/d658_verify_strings.py (31 mal ok) und der UiLocaleConsistencyTest grün. Keine neuen Test-Pins: FeatureCatalogTest und der RoboTest zählen dynamisch. Volle Suite grün (Debug-Variante, 2570 Tests, 0 Failures), assembleRelease grün. Der LLM-Befund bleibt unverändert: der Provider baut nicht (LLM_USAGE_HARD_OFF), die Einstellungen sind ausgegraut; die Seite beschreibt den eingefrorenen Zielzustand. Bump 1.5.45 -> 1.5.46 folgt in seinem eigenen Commit; Push fährt der Nutzer.
"""

raw = PATH.read_bytes()
if SECTION.encode("cp1252")[:64] in raw[-2000:]:
    print("section already appended, skipping")
else:
    PATH.write_bytes(raw + SECTION.encode("cp1252"))
    print("appended §694")
