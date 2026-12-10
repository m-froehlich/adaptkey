# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-642 docs pass: History §642 appended at the tail, the Progress D-642 entry inserted in the
# batch position (after D-640, before D-645), the plan header flipped to IMPLEMENTIERT with the
# device acceptance pending (the plan STAYS in doc/plan/ - the move rides the user's confirmation).
# Both books verified LF-only before and after; byte-precise anchors, each asserted unique.

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

ROOT = Path(".")
HISTORY = ROOT / "doc/books/AdaptKey-History.md"
PROGRESS = ROOT / "doc/books/AdaptKey-Progress.md"
PLAN = ROOT / "doc/plan/space-update-shortcut-tip.md"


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


# ---------------------------------------------------------------- History: append §642 at the tail
history = read(HISTORY)

HISTORY_SECTION = (
    "## §642 - the space-update shortcut gets its tip: armed at the marker's first visible\n"
    "switch-on, teaching the space long-press into the language packs\n"
    "\n"
    "Chip 11 of 11 of the eleven-task batch - the deliberately tiny one appended on the user's wish\n"
    "(\"nachschieben\"; chip 10 = the LLM casus, plan `llm-casus-next-word.md`, is held back for the finale\n"
    "and is NOT this topic; plan `space-update-shortcut-tip.md`, origin request 2026-12-07: \"Wenn das\n"
    "erste Mal die Meldung auf der Space-Taste kommt, dass ein Update des Wörterbuches bereitsteht,\n"
    "sollte es einen Tip-of-the-day geben, dass man via Long-Press auf Space zur Sprachverwaltung\n"
    "springen kann.\"). One feature tip in the existing generic channel (`feature-tips.md`,\n"
    "`feature-tips-rollout.md`): id + arming site + chip text are the whole round, no mechanism code.\n"
    "\n"
    "Re-localization before touching anything (2026-12-10, against 1.4.45/681 with the perf PRs\n"
    "integrated): the D-593 marker predicate lives in exactly one writer - `updateSpaceLabel()`'s\n"
    "`LanguagePackCatalog.updateAvailableFor()` push (installed + catalog newer + D-334 suppression,\n"
    "the exact `LanguagePacksActivity.buildRow()` predicate), re-evaluated at every label refresh point\n"
    "(`onCreateInputView`, each fresh field's `onStartInputView`, both language changes, the\n"
    "language-store reload), and the marker draws only on the letters surface's labelled space key\n"
    "(`SpaceUpdateMarker.visible`, D-594). The PR 30 caution shaped the seam: arming hangs on the value\n"
    "recomputation, never on a rebuild side effect - PR 30's equality guards on the row-affecting view\n"
    "setters can skip redundant rebuilds and invalidations, never a fresh check of the just-pushed\n"
    "values.\n"
    "\n"
    "Implementation (fb89ea7f): the `SPACE_UPDATE_SHORTCUT` entry (the trigger is the first visible\n"
    "marker event, not the catalog's mere knowledge of a pending update), and `updateSpaceLabel()`\n"
    "calling the new `maybeArmSpaceUpdateTip()` right after its `spaceUpdateAvailable` push in the same\n"
    "refresh, gated behind `SpaceUpdateMarker.visible()` fed with the very values just pushed - exactly\n"
    "the condition the view's draw evaluates, so the arming moment is the genuine visible transition\n"
    "(the first frame the user actually sees the amber fill), never a refresh whose view state hides\n"
    "the marker (symbol pages, URL/email mode); the D-334-suppressed branch never arms (the predicate\n"
    "is false there by construction). Existing installs arm at their NEXT pending-update display -\n"
    "documented intent, no retroactive arming; a discarded arming (another tip active) leaves the store\n"
    "flag unwritten and the next marker-visible refresh tries again (self-healing from the arming\n"
    "semantics, D-561's write-at-arming time). The generic channel covers the rest automatically - the\n"
    "store flag `feature_tip_shown_space_update_shortcut`, the backup exclusion, `resetAll()`, the\n"
    "commit budget of 2, the takeover injection; no new diagnostic lines (the seam's gated \"featureTip\n"
    "armed\" line already exists, release-logcat silence per the PR 28 convention).\n"
    "\n"
    "Strings and tests: `d642_tip_space_update_chip`, the DE text verbatim from the plan - the user's\n"
    "own wording (\"Ein Wörterbuch-Update wartet: Lange auf die Leertaste drücken öffnet direkt die\n"
    "Sprachverwaltung.\"), base EN by hand in `values/`, the 31 translations via\n"
    "`scratchpad/d642_strings.py` (byte-level CRLF-preserving insertion before the closing resources\n"
    "tag, the D-559/D-619/D-632 precedent; drafts per the standing D-478 rule; 32 files, exactly +1\n"
    "line per locale, CRLF counts unchanged). `FeatureTipsTest` +1 (the tip arms exactly once like\n"
    "every event tip; the rejected arm while another tip is active returns false and never marks shown\n"
    "- the self-healing contract; the budget's two commits end it, the trigger re-arms) and the\n"
    "structural store-key pin extended; `UiLocaleConsistencyTest` green (32 locale folders); no service\n"
    "harness for the trigger site (D-619/D-632 precedent). Full suite green per variant (2,394 each,\n"
    "0 failures, +1 over the pre-round 2,393). The concluding bump 1.4.45 -> 1.4.46 (681 -> 682) rides\n"
    "its own commit before the device-glance build (rules/version-bump.md); the plan's header flips to\n"
    "IMPLEMENTIERT with the device acceptance pending and the plan stays in doc/plan/ until the user\n"
    "confirms - then the git mv to done/ with the ABGESCHLOSSEN header. Push rides the user's explicit\n"
    "instruction.\n"
)

assert history.endswith("\n"), "history tail is not newline-terminated"
history = history + "\n" + HISTORY_SECTION
write(HISTORY, history)
print("history: §642 appended")

# ---------------------------------------------------------------- Progress: insert the D-642 entry
progress = read(PROGRESS)

ENTRY = (
    "- **D-642 [Space-Update-Shortcut-Tip: beim ersten sichtbaren Einschalten des Space-Update-Markers\n"
    "(D-593/D-594) armiert, lehrt den D-595-Kürzel - Langdruck auf Space öffnet bei anstehendem Update\n"
    "direkt die Sprachpakete mit hervorgehobener aktiver Sprache; Bestandsinstallationen armieren bei\n"
    "der nächsten anstehenden-Update-Anzeige, verworfene Armierung heilt beim nächsten\n"
    "Marker-Refresh] - IMPLEMENTIERT (2026-12-10, Reihenfolge-Chip 11 von 11; Chip 10 = D-641 ist\n"
    "bewusst für den Schlussakt zurückgestellt, nicht Teil dieses Themas); Geräte-Abnahme ausstehend,\n"
    "Plan `space-update-shortcut-tip.md` bleibt in doc/plan/.**\n"
    "  Nutzer-Anfrage (2026-12-07): \"Wenn das erste Mal die Meldung auf der Space-Taste kommt, dass ein\n"
    "  Update des Wörterbuches bereitsteht, sollte es einen Tip-of-the-day geben, dass man via\n"
    "  Long-Press auf Space zur Sprachverwaltung springen kann.\" Ein Feature-Tip im bestehenden\n"
    "  generischen Kanal (`feature-tips.md`, `feature-tips-rollout.md`) - FeatureTipId + Arming-Stelle\n"
    "  + Text sind die ganze Runde, kein Mechanismus-Code.\n"
    "  Re-Lokalisierung vor dem Anfassen (2026-12-10, gegen 1.4.45/681 mit den integrierten\n"
    "  Perf-PRs): das D-593-Prädikat hat genau einen Schreiber - den\n"
    "  `LanguagePackCatalog.updateAvailableFor()`-Push in `updateSpaceLabel()` (installiert + Katalog\n"
    "  neuer + D-334-Unterdrückung, das exakte `LanguagePacksActivity.buildRow()`-Prädikat), neu\n"
    "  bewertet an jedem Label-Refresh-Punkt (erster Frame, jedes frische Feld, beide Sprachwechsel,\n"
    "  Store-Reload); gezeichnet wird der Marker nur auf der Buchstabenseite der beschrifteten\n"
    "  Leertaste (`SpaceUpdateMarker.visible`, D-594). Die PR-30-Aufpassung prägte die Naht: die\n"
    "  Armierung hängt an der Wert-Neuberechnung, nie an einem Rebuild-Nebeneffekt - PR 30s\n"
    "  Gleichheits-Guards an den zeilenwirkenden View-Settern können redundante Rebuilds und\n"
    "  Invalidierungen überspringen, nie diese frische Prüfung der gerade geschobenen Werte.\n"
    "  Umsetzung (fb89ea7f): der `FeatureTipId`-Eintrag `SPACE_UPDATE_SHORTCUT` (Trigger ist das erste\n"
    "  sichtbare Marker-Ereignis, nicht die bloße Katalog-Kenntnis) und `updateSpaceLabel()` ruft den\n"
    "  neuen Helfer `maybeArmSpaceUpdateTip()` direkt nach seinem `spaceUpdateAvailable`-Push im\n"
    "  selben Refresh auf, hinter `SpaceUpdateMarker.visible()` mit genau den soeben geschobenen\n"
    "  Werten - exakt die Bedingung, die die Zeichenroutine der View auswertet, der Arming-Moment ist\n"
    "  also der echte sichtbare Übergang (der erste Frame, in dem der Nutzer die Ambra-Füllung\n"
    "  tatsächlich sieht), nie ein Refresh, dessen View-Zustand den Marker verdeckt (Symbolseiten,\n"
    "  URL-/E-Mail-Mode); der D-334-unterdrückte Zweig armiert nie (das Prädikat ist dort per\n"
    "  Konstruktion false). Bestandsinstallationen armieren bei ihrer NÄCHSTEN\n"
    "  anstehenden-Update-Anzeige - dokumentierte Absicht, keine rückwirkende Armierung; eine\n"
    "  verworfene Armierung (anderer Tip aktiv) lässt das Store-Flag ungeschrieben, der nächste\n"
    "  Marker-sichtbare Refresh versucht es wieder (Selbstheilung aus der Arming-Semantik, D-561s\n"
    "  Schreibzeitpunkt beim Arming). Der Kanal deckt den Rest automatisch: Store-Flag\n"
    "  `feature_tip_shown_space_update_shortcut`, Backup-Ausschluss, `resetAll()`, Commit-Budget 2,\n"
    "  Takeover-Injektion; keine neuen Diagnose-Zeilen (die gehastete \"featureTip armed\"-Zeile des\n"
    "  Seams existiert bereits, Release-logcat-Stille nach der PR-28-Konvention).\n"
    "  Strings + Tests: `d642_tip_space_update_chip`, DE-Wortlaut wörtlich aus dem Plan (der\n"
    "  Nutzer-Kern: \"Ein Wörterbuch-Update wartet: Lange auf die Leertaste drücken öffnet direkt die\n"
    "  Sprachverwaltung.\"), Base-EN von Hand in `values/`, die 31 Übersetzungen via\n"
    "  scratchpad/d642_strings.py (bytewise CRLF-erhaltend vor dem schließenden resources-Tag,\n"
    "  D-559/D-619/D-632-Präzedenz; Entwürfe nach der D-478-Regel; 32 Dateien, je genau +1 Zeile,\n"
    "  CRLF-Zahlen unverändert). `FeatureTipsTest` +1 (armiert genau einmal wie jeder Ereignis-Tip;\n"
    "  die verwerfende Armierung bei aktivem anderen Tip liefert false und markiert nie als gezeigt -\n"
    "  der Selbstheilungs-Vertrag; die zwei Budget-Commits beenden, der Trigger armiert wieder) und\n"
    "  der strukturelle Store-Key-Pin erweitert; `UiLocaleConsistencyTest` grün (32 Locale-Ordner);\n"
    "  kein Service-Harness für die Trigger-Stelle (D-619/D-632-Präzedenz). Vollsuite je Variante\n"
    "  grün (2.394, 0 Fehler, +1 gegen den Vorrundenstand 2.393). Abschluss-Bump 1.4.45 -> 1.4.46\n"
    "  (681 -> 682) als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build\n"
    "  (rules/version-bump.md). Geräteläufe: gehostetes neueres Sprachpaket (D-580-Ablauf) -> die\n"
    "  Ambra-Anzeige erscheint zum ersten Mal -> der Tip steht einmal in der Leiste; Langdruck auf\n"
    "  Space öffnet die Sprachpakete mit hervorgehobener aktiver Sprache; nach zwei Wort-Commits ist\n"
    "  der Tip weg; Reset im Feature-Katalog armiert bei der nächsten Marker-Anzeige neu. Push fährt\n"
    "  der Nutzer selbst.\n"
    "\n"
    "\n"
)

ANCHOR = "\n\n\n- **D-645 [E-Mail-Komma"
progress = replace_once(progress, ANCHOR, "\n\n\n" + ENTRY + "- **D-645 [E-Mail-Komma", "progress D-642 insertion")
write(PROGRESS, progress)
print("progress: D-642 entry inserted (after D-640, before D-645)")

# ---------------------------------------------------------------- Plan: header to IMPLEMENTIERT
plan = read(PLAN)

OLD_HEADER = (
    "**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 11 von 11 (auf Nutzer-Wunsch angehängt: „nachschieben\",\n"
    "nur geplant, nicht direkt umgesetzt); winzig und unabhängig, kann auf Nutzer-Call vorgezogen werden.\n"
    "Umsetzung noch nicht begonnen.**"
)

NEW_HEADER = (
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

plan = replace_once(plan, OLD_HEADER, NEW_HEADER, "plan header")
write(PLAN, plan)
print("plan: header flipped to IMPLEMENTIERT, Geräte-Abnahme ausstehend (stays in doc/plan/)")
