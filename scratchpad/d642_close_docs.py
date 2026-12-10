# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-642 close pass (the user's device confirmation on 1.4.46/682, "Passt, bitte abschließen."):
# the moved plan's header flips to ABGESCHLOSSEN, History §642 gains the closing device-round
# paragraph, Progress D-642 flips to RESOLVED device-confirmed with the Abschluss paragraph.
# Byte-precise anchors, each asserted unique; both books stay LF-only.

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

HISTORY = Path("doc/books/AdaptKey-History.md")
PROGRESS = Path("doc/books/AdaptKey-Progress.md")
PLAN = Path("doc/plan/done/space-update-shortcut-tip.md")


def read(path: Path) -> str:
    data = path.read_bytes()
    assert b"\r\n" not in data, f"{path}: unexpected CRLF (book must stay LF-only)"
    return data.decode("utf-8")


def write(path: Path, text: str) -> None:
    assert b"\r\n" not in text.encode("utf-8"), f"{path}: CRLF would be introduced"
    path.write_bytes(text.encode("utf-8"))


def replace_once(text: str, anchor: str, replacement: str, name: str) -> str:
    count = text.count(anchor)
    assert count == 1, f"{name}: anchor found {count} times (must be exactly once)"
    return text.replace(anchor, replacement, 1)


# ---------------------------------------------------------------- Plan: header to ABGESCHLOSSEN
plan = read(PLAN)

OLD_HEADER = (
    "**Status: IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist bewusst für den\n"
    "Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend. Der Plan bleibt in\n"
    "`doc/plan/`, bis der Nutzer die Abnahme bestätigt — dann `git mv` nach `done/` mit ABGESCHLOSSEN-Header.\n"
    "Umsetzung: Befund re-lokalisiert (das D-593-Prädikat hat genau einen Schreiber, `updateSpaceLabel()`;\n"
    "der Marker zeichnet nur auf der Buchstabenseite, D-594), Arming am sichtbaren Übergang - der Aufruf\n"
    "steht nach dem Marker-Push im selben Refresh, hinter `SpaceUpdateMarker.visible()` mit den frisch\n"
    "geschobenen Werten, resistent gegen die PR-30-Guards (Wert-Neuberechnung, kein Rebuild-Nebeneffekt);\n"
    "der D-334-unterdrückte Zweig armiert nie. Code + Strings + Tests grün (Vollsuite je Variante 2.394,\n"
    "0 Fehler), Abschluss-Bump 1.4.45 -> 1.4.46 (681 -> 682) als eigener Commit vor dem Device-Glance-Build.\n"
    "Geräteläufe: gehostetes neueres Sprachpaket (D-580-Ablauf) -> die Ambra-Anzeige erscheint zum ersten\n"
    "Mal -> der Tip steht einmal in der Leiste; Langdruck auf Space öffnet die Sprachpakete hervorgehoben;\n"
    "nach zwei Wort-Commits ist der Tip weg; Reset im Feature-Katalog armiert bei der nächsten\n"
    "Marker-Anzeige neu.**"
)

NEW_HEADER = (
    "**Status: ABGESCHLOSSEN (2026-12-10, device-confirmed auf 1.4.46/682: \"Passt, bitte abschließen.\").\n"
    "Umsetzung als Reihenfolge-Chip 11 von 11 des Elf-Task-Batch (Chip 10 = D-641 ist bewusst für den\n"
    "Schlussakt zurückgestellt, nicht Teil dieses Themas): der SPACE_UPDATE_SHORTCUT-Tip armiert am ersten\n"
    "sichtbaren Einschalten des Space-Update-Markers (D-593/D-594) - der Aufruf steht nach dem Marker-Push\n"
    "im selben Label-Refresh, hinter `SpaceUpdateMarker.visible()` mit den frisch geschobenen Werten (der\n"
    "echte sichtbare Übergang, resistent gegen die PR-30-Guards: Wert-Neuberechnung, kein\n"
    "Rebuild-Nebeneffekt); der D-334-unterdrückte Zweig armiert nie; Bestandsinstallationen armieren bei\n"
    "der nächsten anstehenden-Update-Anzeige, verworfene Armierung heilt beim nächsten Marker-Refresh.\n"
    "String `d642_tip_space_update_chip` in allen 32 Locale-Ordnern (D-559/D-619/D-632-Präzedenz, bytewise\n"
    "CRLF-erhaltend), FeatureTipsTest +1 + erweiterter Store-Key-Pin, Vollsuite je Variante grün (2.394,\n"
    "0 Fehler), Abschluss-Bump 1.4.45 -> 1.4.46 (681 -> 682) als eigener Commit vor dem\n"
    "Device-Glance-Build (sha256 af8f802c…).**"
)

plan = replace_once(plan, OLD_HEADER, NEW_HEADER, "plan header")
write(PLAN, plan)
print("plan: header flipped to ABGESCHLOSSEN (in done/, folder and header in sync)")

# ---------------------------------------------------------------- History: closing device paragraph
history = read(HISTORY)

HISTORY_DEVICE = (
    "\n**Device round (2026-12-10, user on-device, 1.4.46/682, the device-glance APK sha256 af8f802c…,\n"
    "aapt2-verified 682/1.4.46) - the round closes: \"Passt, bitte abschließen.\"** The device checks\n"
    "confirmed: the hosted newer language pack (the D-580 flow) makes the amber update marker appear for\n"
    "the first time and the tip stands once in the bar; a long-press on space opens the language packs\n"
    "screen with the active language highlighted; after two word commits the tip is gone; the reset in\n"
    "the feature catalog re-arms at the next marker display (existing installs arm at their next\n"
    "pending-update display - documented intent). Plan `space-update-shortcut-tip.md` moved to done/ with\n"
    "the ABGESCHLOSSEN header (folder and header in sync per the plan README's rule 9 - the one-file git\n"
    "mv, nothing else changes); the topic is closed. Push rides the user's explicit instruction.\n"
)

assert history.endswith("instruction.\n"), f"unexpected history tail: ...{history[-80:]!r}"
history = history + HISTORY_DEVICE
write(HISTORY, history)
print("history: §642 device-round closing paragraph appended")

# ---------------------------------------------------------------- Progress: flip + Abschluss
progress = read(PROGRESS)

OLD_TITLE_TAIL = (
    "- IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist bewusst für den "
    "Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend, Plan "
    "`space-update-shortcut-tip.md` bleibt in doc/plan/.**"
)
NEW_TITLE_TAIL = (
    "- RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.46/682: \"Passt, bitte abschließen.\" "
    "- gehostetes neueres Sprachpaket (D-580-Ablauf): die Ambra-Anzeige erscheint zum ersten Mal und der "
    "Tip steht einmal in der Leiste; Langdruck auf Space öffnet die Sprachpakete hervorgehoben; nach "
    "zwei Wort-Commits ist der Tip weg; Reset im Feature-Katalog armiert bei der nächsten "
    "Marker-Anzeige neu): Reihenfolge-Chip 11 von 11 des Elf-Task-Batch (Chip 10 = D-641 ist bewusst "
    "für den Schlussakt zurückgestellt, nicht Teil dieses Themas), Plan "
    "`space-update-shortcut-tip.md` nach done/ verschoben (ABGESCHLOSSEN-Header).**"
)
progress = replace_once(progress, OLD_TITLE_TAIL, NEW_TITLE_TAIL, "progress title flip")

CLOSE_ANCHOR = "Push fährt\n  der Nutzer selbst.\n\n\n- **D-645 [E-Mail-Komma"
CLOSE_PARAGRAPH = (
    "  Abschluss (2026-12-10, 1.4.46/682): \"Passt, bitte abschließen.\" - die vier Geräteläufe bestätigt\n"
    "  (Ambra-Marker zum ersten Mal sichtbar mit dem Tip einmal in der Leiste; Space-Langdruck öffnet die\n"
    "  Sprachpakete mit hervorgehobener aktiver Sprache; nach zwei Wort-Commits ist der Tip weg; Reset im\n"
    "  Feature-Katalog armiert bei der nächsten Marker-Anzeige neu - Bestandsinstallationen armieren\n"
    "  dokumentiert bei der nächsten anstehenden-Update-Anzeige). Device-Glance-APK sha256 af8f802c…\n"
    "  (aapt2-verifiziert 682/1.4.46). Plan `space-update-shortcut-tip.md` nach done/ verschoben\n"
    "  (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §642 + Abschluss-Absatz. Thema geschlossen.\n"
    "\n"
    "\n"
    "- **D-645 [E-Mail-Komma"
)
progress = replace_once(progress, CLOSE_ANCHOR, "Push fährt\n  der Nutzer selbst.\n" + CLOSE_PARAGRAPH, "progress Abschluss")
write(PROGRESS, progress)
print("progress: D-642 flipped to RESOLVED device-confirmed, Abschluss paragraph added")
