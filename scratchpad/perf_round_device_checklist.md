# Geräte-Test-Checklisten für 1.4.39 (versionCode 675) — Perf-Runde PR 29/30/33

**ABGESCHLOSSEN** (2026-12-10, Gerät 1.4.39/675: „Sieht alles gut aus. Können wir abhaken." — alle Blöcke A/B/C bestätigt).

Stand: 2026-12-10, Build `app/build/outputs/apk/release/AdaptKey.apk`, sha256 da6a30b3…
Jede Nummer: Ausführen → Soll-Ergebnis. Wenn etwas abweicht: Log-Ausschnitt (Einstellungen → Diagnose → Teilen) mitschicken und die Nummer nennen.

## Vorbereitung (einmal)

1. APK installieren, dann in den Android-Systemeinstellungen unter „Apps → AdaptKey" prüfen: **Version 1.4.39**. 
2. Einstellungen → Diagnose: **Aufzeichnung einschalten** (die Timing-Zeilen der Runde — editorReads, pipeline commit, plan= — sind nur damit sichtbar; seit 1.4.38 schreibt der Release-Build ohne den Toggle nichts).

## A — PR 29 „Weniger blockierende Editor-Lesevorgänge" (Reclaim/Echo-Pfad)

1. Drei Wörter normal tippen (jeweils mit Leerzeichen committet): Nach jedem Wort leert sich die Leiste und zeigt die nächsten Wortprognosen — kein Haken, kein Verzug.
2. Schnell 8–10 Wörter tippen, **dann sofort** mit dem Finger mittig in das zuletzt getippte Wort tippen: Das Wort wird als Ganzes übernommen (Reclaim-Chip/Wort wird komponiert), der Cursor sitzt an der Tipp-Stelle.
3. Mitten in ein existierendes Wort tippen („Hallo" → Cursor hinter „Ha", „llo" steht noch da): Der Rest wird übernommen, Mid-Word-Korrektur wirkt (Farbe/Split-Chip wie gewohnt).
4. Absichtlich Tippfehler tippen (z. B. „Viele" → „vilei"): Autokorrektur greift wie gewohnt; **direkt danach Backspace** (A-07): der getippte Originaltext steht wieder, kein Doppel-Learn (später unter C.4 gegenprüfen).
5. Cursor-Griff in ein langes Textfeld (z. B. Notizen-App) schnell hin- und herziehen (das Gemini-Feld-Szenario): kein Flackern, kein Zeichensalat, keine hängende Leiste.
6. Cursor-Steuer-Geste (über die Leertaste nach oben): Kreuz/Cursor-Sprung funktioniert, danach sauberes Weitertippen.
7. Tippen, dann **exakt auf die Cursor-Position selbst** tippen (dieselbe Stelle, die gerade getippt hat): nichts springt, Weitertippen landet an derselben Stelle. (Das ist die eine bewusst akzeptierte Rennkante des neuen Ledger — hier würde eine Störung zuerst sichtbar.)
8. Text markieren (lange drücken → Griffe ziehen): Leiste zeigt nichts Verwirrendes, nach dem Lösen tippt es an der Markierung weiter.

## B — PR 30 „Ruhigere Seiten/Emoji-Wechsel + konstantes Tastatur-Fenster"

1. Tastatur in 3–4 verschiedenen Apps öffnen/schließen (Messenger, Browser, Notizen): kein Flackern, **kein leere-Streifen-Fehler** über der Tastatur, unterer Rand bleibt sauber über der Gesten-Navigationsleiste.
2. **Extra-Zeile** (über der Vorschlagsleiste nach oben wischen): öffnen und schließen — **Neu, bewusst:** die App darüber springt EINMAL auf die Endposition statt frameweise mitzuziehen (Gboard-Stil). Prüfen, ob dir das so passt. Alle Extra-Zeilen-Tasten funktionieren (Emoji, Einstellungen, Zugangsdaten, URL-Modus, Touch-Zonen-Anzeige, Glide-Schalter).
3. Seitenwechsel: Buchstaben ↔ Symbole ↔ zweite Symbolseite (und zurück), mehrfach hintereinander: flüssig, keine beschriftungslosen/falschen Tasten. Punkt/Komma-Sofort-Wisch (D-632) unverändert.
4. **Emoji-Panel**: alle Tabs durchklicken (Recent + jede Kategorie) — Wechsel flüssig, Zellen korrekt. Emoji antippen → wird eingefügt, Recent-Tab aktualisiert sich. **Während das Panel gerade eine Kategorie aufbaut schnell auf eine Zelle tippen** → es geht nie das falsche Emoji raus.
5. Emoji-Suche (Lupen-Tab): betreten, suchen, Ergebnis wählen, über den Rahmen-Button zurück.
6. Vorschlagsleiste im Wechselspiel: normale Vorschläge, „Gelernt"-Chip (Drag in den Mülleimer), Blacklist-Bestätigungs-Chip (ablehnen = nach unten ziehen), Lade-Punkte — alles bedienbar, kein „toter" Chip.
7. **Skin-Durchgang (wichtig wegen der Merge-Adaption)**: Original AdaptKey ↔ Gboard-Stil umschalten, dazu System-Hell/Dunkel umschalten. Prüfen pro Skin: Vorschlagsleisten-**Chip-Farben** (Verbatim blau, Gelernt grün, Bestätigungs-Chips kräftig rot, Feature-Tip violett, normale Vorschläge gut lesbar), Tastatur/Extra-Zeile/Emoji-Panel färben mit, Kontrast der Android-Navigationsleisten-Icons passt zu hellem/dunklem Skin.
8. Clipboard: Text in einer anderen App kopieren → Paste-Chip erscheint; Peek-Button daneben öffnet den Zwischenablage-Modus; Mülltonnen-Button leert die Chips.
9. Kurzer Login-Feld-Check (Passwort-Feld): gefülltes Feld wird nicht reclaimet; URL-Feld zeigt URL-Tastatur.

## C — PR 33 „Async-Pipeline: Hintergrund-Kandidaten, vorberechnete Commits, Lern-Writer"

1. **Hauptcheck**: mehrere Absätze zügig tippen — Autokorrektur trifft weiterhin exakt (das ist die vorberechnete Commit-Entscheidung), keine „verschluckten" oder doppelt eingefügten Wörter.
2. Autokorrektur-Eingriff + sofort Backspace: Originaltext wiederhergestellt (A-07 intakt, auch direkt nach schneller Tippefolge).
3. Groß-/Kleinschreibung: „abt" wird zu „Abt" (§6-Nomen, C-28 an); nach A-07-Revert erneut „abt" tippen → bleibt klein (Revert-Pfad läuft bewusst synchron).
4. **Kontakt-Namen (D-191 an)**: einen Kontakt-Namen tippen, den das Wörterbuch nicht kennt → wird erkannt/als bekannt behandelt, taucht aber **nie** unter Einstellungen → Gelernte Wörter auf und wird nicht als Kontext gelernt.
5. **Bindestrich-Komposit**: „Trogata-" tippen, dann „Team" (Chip ODER getippt) → „Trogata-Team" steht, wird als Komposit gelernt/geprüft wie gehabt; kein erfundenes „Trogata-bitte" durch einen späteren Chip-Tap (D-617).
6. Split: „Testcwort"-artige Tippung → Split-Vorschlag/Auto-Split wie gewohnt; Doppel-Shift-Case-Lock (G-05) committet wörtlich, ungeachtet aller Korrektur.
7. Blacklist: „Gelernt"-Wort in den Müll ziehen → wiederholt falsch tippen → Bestätigungs-Chip erscheint → bestätigen → Wort bleibt dauerhaft weg.
8. **Chip-Tap-Gefühl (neues, bewusstes Verhalten)**: ersten Buchstaben des nächsten Wortes tippen und **sofort** auf einen Wort-Chip der noch alten Leiste tippen → es wird nichts Falsches committet (der Tap wird in diesem Winkelchen ignoriert, die aktuelle Leiste ist in Millisekunden da). Gefühlt prüfen: wirkt das natürlich oder zäh?
9. Halten-Backspace (beschleunigt) und Wort-Lösch-Wisch nach links (D-631) — unverändert, beim Loslassen kein Extra-Zeichen.
10. Sprache umschalten (G-01-Wisch) mitten im Text: Layout/Hints/Apostrophe-Taste (bei Englisch auf QWERTZ) korrekt, ein Rebuild, kein Flackern.

## Diagnose (optional, mit eingeschalteter Aufzeichnung)

Die neuen Zeilen im Diagnose-Log, falls etwas untersucht werden soll: `handleKey: … editorReads=… fullExtracts=…` (je Taste), `pipeline key: … bgMs=… latencyMs=…` (je Tastenschlag, Hintergrund-Suche), `pipeline commit: plan=HIT/WAITED/MISS/QUEUED mainMs=… planWaitMs=…` und `finalizeAndCommit: timing … wordEditorReads=… bgBestCorrectionMs=…` (je Wort-Commit), `settingsReload/applySettings/setSurface/insets:` (Einstellungs-/Ansichts-Vorgänge).

## Abschluss

Alle Punkte grün → Rückmeldung genügt („alles bestätigt" + Punkt-Nummern der Auffälligkeiten), ich schließe die Runde in den Büchern ab und du pushst. Auffälligkeiten → Nummer + Log-Ausschnitt, dann entscheidet der Befund.
