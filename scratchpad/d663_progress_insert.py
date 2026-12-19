# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-663 docs: insert the Progress entry above the D-661 entry in the CP1252-encoded
# AdaptKey-Progress.md (byte-preserving, the established book form). Run from the repo
# root: python scratchpad/d663_progress_insert.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")

ANCHOR = "- **D-661 [Feature Overview Categories - die "

ENTRY = """- **D-663 [Import Survives Picker Process Death] - IMPLEMENTIERT (2026-12-19, §698) - NOT yet device-confirmed:
  GitHub issue #40 - die Sprache, deren Zeilen-Import-Tippe die Picker-Anfrage auslöste, überlebt die
  Recreation, die ein Process Death (oder "Hintergrundprozesse nicht beibehalten") mitten im SAF-Picker
  anrichtet; das frisch gewählte Archiv wird importiert statt still verworfen.**
  Report (issue #40, ccristianemi): Motorola E14, rumänisches Pack geladen, IMPORT getippt, Archiv gewählt -
  "the picker closes without anything happening": kein Toast, kein Busy-Zustand, kein Install. Der Fehler ist
  total und still, was ihn präzise lokalisiert: jeder Fehler INNENHALB von importPack toast (fehlgeschlagen,
  Sprach-Mismatch, bereits aktuell, älter als installiert) - der Import hat demonstrabel nie begonnen. Der
  einzige Pfad, der exakt das gemeldete Nichts produziert, ist der still scheiternde RESULT_OK-Guard des
  Picker-Callbacks (`resultCode == RESULT_OK && uri != null && entry != null`, kein Else): pendingImportEntry
  war ein nacktes Instanz-Feld, gesetzt vom Import-Button, nie gesichert. Der SAF-Picker ist eine eigene App;
  solange sie vorn ist, ist AdaptKey nur ein cached Prozess, und das E14 (Android 14 Go, ~2 GB RAM) killt
  cached Prozesse aggressiv - die neu erzeugte Instanz bekam das Ergebnis beliefert und verlor es an
  entry == null. Labor-Reproduktion ohne echten RAM-Druck: Entwickleroption "Hintergrundprozesse nicht
  beibehalten".
  Umsetzung (cafdc436): onSaveInstanceState trägt pendingImportEntrys Language-Code, onCreate löst ihn über
  LanguagePackCatalog.entryFor zurück, BEVOR der Callback je feuern kann. Die Ordnungsgarantie ist
  konstruktiv, nicht empirisch: das Framework liefert ein Activity-Ergebnis nur zwischen onStart und
  onResume, und die lifecycle-aware Registration schiebt alles Frühere in das nächste ON_START - beides
  streng nach dem onCreate-Body. highlightLanguage braucht kein Gegenstück (der Launch-Intent wird bei der
  Recreation neu zugestellt, onCreate leitet ihn unverändert frisch ab); der Callback und der stille
  RESULT_OK-Guard bleiben byte-identisch (ein Ergebnis ohne Zuordnung bleibt der dokumentierte No-Op), und
  Tier3ModelActivity braucht nichts - sein Picker trägt keinen Pending-Zeilen-Zustand.
  Tests: `ImportStateRestorationRoboTest` +3 - der Code fährt im Saved Instance State; der gemeldete Flow
  komplett (Import tippen, saveInstanceState, destroy, recreate über Robolectrics dokumentierten
  Restore-Pfad setup(outState) - das blanke setup() macht create(null) und überspringt den Restore still,
  die Lektion des ersten Testlaufs - dann das Ergebnis über die öffentliche dispatchResult der Registry mit
  dem erfassten Request-Code) startet den Import auf der neu erzeugten Instanz (Busy deaktiviert jede
  Taste, der erste beobachtbare Schritt, den der alte Code nie erreichte); und der No-State-No-Op bleibt
  gepinnt. Volle Suite grün je Variante (2.574, 0 Fehler, +3 gegen 2.571); assembleRelease grün.
  Abschluss-Bump 1.5.49 -> 1.5.50 (734 -> 735) fährt als eigener Abschluss-Commit vor dem Device-Glance-Build
  (rules/version-bump.md). Geräteläufe: Repro-Stellung mit "Hintergrundprozesse nicht beibehalten" (oder
  natürlich auf dem E14): Romanian-Import -> Picker -> Archiv wählen -> Import-Toast und die Zeile kippt auf
  installiert; ohne Kill unverändert; Picker-Abbruch bleibt still. Push fährt der Nutzer.

"""

raw = PATH.read_bytes()
entry_bytes = ENTRY.encode("cp1252")
anchor_bytes = ANCHOR.encode("cp1252")
if entry_bytes[:80] in raw:
    print("entry already inserted, skipping")
else:
    idx = raw.index(anchor_bytes)
    # Match the file's own line-ending style ahead of the anchor.
    eol = b"\r\n" if raw[idx - 2:idx] == b"\r\n" else b"\n"
    block = entry_bytes.replace(b"\n", eol)
    PATH.write_bytes(raw[:idx] + block + raw[idx:])
    print("inserted D-663 entry above D-661")
