# AdaptKey — Plan: Doppel-Shift-Case-Runde (Learning-Migration + zwei Tips)

**Status: ABGESCHLOSSEN (2026-12-27 auf Nutzer-Anweisung nach `done/` verschoben) — IMPLEMENTIERT
(2026-12-10, Reihenfolge-Chip 12 der erweiterten Runde; Chip 10/D-641 bleibt
bewusst für den Schlussakt geparkt): M1-Migration als `CaseLearningMigration` (Recase atomar +
D-639-`user_edited`-Stamp, Override direkt gelernt per Nutzer-Call, Rückweg löscht ohne
Blacklist-Eintrag, weder-noch dokumentiert nicht-lernend, Writer-Ordnung über `awaitWritesTouching`
+ eine Write-Task), M2-Tips als `CASE_CHANGE`/`RECLAIM_CASE` mit der `DoubleShiftTipPolicy`-Unterdrückung,
Strings in allen 32 Locale-Ordnern (bytewise CRLF-erhaltend), Tests +8 (`CaseLearningMigrationRoboTest`
+6, `FeatureTipsTest` +2 + erweiterter Store-Key-Pin), Vollsuite je Variante grün (2.402, 0 Fehler).
Abschluss-Bump 1.4.47/683 als eigener Commit nach der grünen Suite, vor dem Device-Glance-Build
(Release-Variante - das Zertifikat muss zur installierten App passen). Die Geräteläufe (Wort
tippen/committen -> Doppel-Shift -> Folge-Wort-Chips respektieren den neuen Case; Gelernt-Editor zeigt
die neue Schreibweise (Flag-Schutz); Pack-Update frisst die recaste Zeile nicht; gebündeltes Wort ->
Doppel-Shift erzeugt den Override; Rückweg (Override -> Stock-Case) löscht den Override; Tips je Regel
einmalig; Reclaim-Tip nur ohne vorherige Case-Demonstration) sind im Gerätezyklus 2026-12-11
bestätigt und werden in den Folge-Runden als gerätebestätigt zitiert (History §645, Progress D-650).**

Origin: Nutzer-Anfrage (2026-12-10), zwei Teile über dieselbe Funktion (die nachträgliche Case-Änderung per
Doppel-Shift):

1. **D-646 — Learning-Migration:** „Wenn ich ein Wort nachträglich mit doppel Shift im Case anpasse, müssen
   die Learnings und Bigramme angepasst werden. Heißt: Unlearn auf dem vorherigen Case und Learn auf dem
   neuen."
2. **D-647 — Zwei Tips:** „Wenn ich nachträglich mit Doppel-Shift den Case ändere, soll ein entsprechender
   Tip of the Day angezeigt werden. Ein weiterer Tip of the Day soll genau darauf aufmerksam machen: Wenn ich
   ein Wort nachträglich reclaime, soll der Tip sagen, dass man mit Doppel-Shift den Case ändern kann. Macht
   man das direkt, wird der Tip über die Aktion unterdrückt."

---

## 0. Kurzfassung

- **D-646:** die nachträgliche Case-Änderung migriert die Lern-Daten mit. Für einen gelernten Eintrag ist
  das der atomare `recase`-Pfad (der existiert bereits aus dem Gelernt-Editor, D-292/D-293 — kein
  Unlearn+Learn-Zweischritt, der Freq/History verlieren würde; der Nutzer-Wortlaut „Unlearn alt + Learn neu"
  ist genau das, was recase semantisch leistet). Für ein gebündeltes Wort ist der alte Case gar nicht
  gelernt — der neue Case wird als **bewusster Override** gelernt (D-264/D-439/D-606-Territorium; Designfrage
  an den Nutzer: direkt lernen oder über den D-606-Bestätigungs-Chip? Empfehlung: direkt — Doppel-Shift ist
  stärkere, explizitere Intent als das stille Tippen, für das D-606 die Bestätigung erfand). In der
  Gegenrichtung (Override → zurück auf den gebündelten Case) wird der Override-Entry gelöscht.
  Bigramm-/Trigramm-Zeilen wandern NICHT (Fold-Keys, gleicher wkey beider Cases) — sie zeigen künftig
  automatisch die neue Surface, weil `canonicalWordFor` (gelernt ?: gebündelt) die recaste Zeile liest. Das
  D-639-Provenienz-Flag (`user_edited`) fährt bei jedem dieser Rewrites mit — die Doppel-Shift-Entscheidung
  ist explicit user intent und darf vom Stock-Purge nie gefressen werden.
- **D-647:** zwei neue Tips auf dem generischen FeatureTips-Kanal: (A) armiert beim ersten abgeschlossenen
  nachträglichen Case-Wechsel — erklärt den Trick und was er kann; (B) armiert beim ersten nachträglichen
  Reclaim — lehrt „Doppel-Shift ändert den Case des zurückgeholten Wortes". Unterdrückungsregel laut Nutzer:
  vollführt der Nutzer den Case-Wechsel direkt, unterdrückt die Aktion den Lehrtip — konkret: ist der
  Case-Wechsel (Tip A) schon demonstriert, armiert Tip B nie.
- Kein Setting; eine Runde, ein gemeinsamer Abschluss-Bump.

## 1. Befund (Analyse 2026-12-10; Chip re-lokalisiert vor dem Anfassen)

- Die nachträgliche Doppel-Shift-Case-Änderung existiert (die f33/f34-Caps-Tricks des Feature-Katalogs,
  D-338/D-339-Linie) und ändert heute **nur den Text** — die Lern-Daten bleiben stehen (das ist die vom
  Nutzer gemeldete Lücke; der Chip verifiziert den heutigen Pfad und seine Aufrufstellen).
- Store: gelernte Zeilen tragen den Case in der `word`-Spalte; `learned_bigrams`/`learned_trigrams` sind
  reine Fold-Key-Tabellen — derselbe wkey für „word" und „Word". „Die Bigramme anpassen" reduziert sich
  damit exakt auf die recaste Wort-Zeile. `recase` existiert und trägt das D-639-`user_edited`-Flag durch
  alle Whole-Row-Rewrites (Chip-8-Befund).
- Override-Territorium: D-264/D-439 (bewusste Groß-Overrides), D-606 (Bestätigungs-Chip „Groß gelernt" +
  case-sensitives Blacklist für abgelehnte Overrides). Der Stock-Purge-Sweep (D-639, seit 1.4.44 live)
  verschont `user_edited`-Zeilen — der Mechanismus ist da, das Flag muss nur gesetzt werden.
- PendingLearnStore ist fold-keyed (verifizieren) — Pending-Zähler sind vom Case-Wechsel unberührt.
- Tips: der Kanal (done/feature-tips.md, FeatureTipId/FeatureTipStore/maybeArmFeatureTip) deckt Id, Arming,
  Budget, Takeover, Reset, Backup-Ausschluss generisch ab; neue Ids + Arming-Stellen + Strings sind die
  Arbeit (D-619-Präzedenz). Reclaim: D-414/D-251-Familie (manueller Reclaim-Knopf + Wortende-Reclaim) —
  der Arming-Moment ist der erste erfolgreiche Reclaim (der Chip wählt mit Begründung: beide Reclaim-Arten
  oder nur eine).

## 2. D-646 — Learning-Migration (M1)

1. Doppel-Shift-Pfad: nach dem Text-Rewrite die Migrations-Aufrufstelle einbauen (derselbe Commit, aber
   eigenständiger Helper, damit Testbarkeit erhalten bleibt).
2. Gelernter Eintrag vorhanden → `recase`-Semantik (atomar, Freq/last_touched erhalten, `user_edited`
   gesetzt). Kein gelernter Eintrag + gebündeltes Wort → Override lernen (neue gelernte Zeile mit dem neuen
   Case; Designfrage D-606-Bestätigung: siehe §0, Empfehlung direkt lernen). Override vorhanden und neuer
   Case == gebündelter Case → Override-Entry löschen (Rückweg; kein Blacklist-Eintrag — Blacklist ist für
   Ablehnungen, nicht für bewusste Rücknahmen).
3. Sonst (Wort weder gebündelt noch gelernt — z. B. nachträglich case-gänderte Zeichenkette ohne Store-
   Evidenz): nichts lernen (der Fall hat keine Lern-Basis; dokumentieren).
4. Bigramm-/Trigramm-Bestätigungstest: Zeilen bleiben unangetastet und resolven die neue Surface.
5. Nennung im Bücher-Addendum: „Leanings" des Nutzers = Learnings gedeutet; Touch-Zonen sind per-Key und
   case-fremd (bewusst nicht Teil dieser Migration).

## 3. D-647 — Zwei Tips (M2)

1. `FeatureTipId.CASE_CHANGE` — armiert nach dem ersten abgeschlossenen nachträglichen Case-Wechsel
   (nach dem Migration-Teil, nie über dem Aktionsmoment selbst — D-619-Disziplin); Text erklärt den Trick
   in voller Breite (Doppel-Shift nachträglich, Case-Zyklen — Wortlaut mit dem Nutzer abstimmen).
2. `FeatureTipId.RECLAIM_CASE` — armiert beim ersten erfolgreichen nachträglichen Reclaim; Text lehrt
   „Doppel-Shift ändert den Case des zurückgeholten Wortes".
3. Unterdrückungsregel (Nutzer-Vorgabe): wurde der Case-Wechsel bereits direkt demonstriert (Tip A
   gefeuert), armiert Tip B nie — die Demonstration ersetzt die Lehre. Umsetzung über den
   FeatureTipStore-Flag-Read an der Tip-B-Arming-Stelle.
4. Strings in allen 32 Locale-Ordnern via Scratchpad-Skript (byteweise, CRLF-erhaltend).

## 4. Tests

- Store-/Robo-Pins M1: recaste gelernte Zeile (Case flipped, Freq/Flag erhalten), Override-Lernen auf
  gebündeltem Wort, Rückweg löscht Override, Bigramm-/Trigramm-Zeilen unberührt + resolven neue Surface,
  Purge verschont die recaste Zeile (`user_edited`).
- FeatureTipsTest +2 (einmalig, Budget, Unterdrückungsregel), `UiLocaleConsistencyTest` grün.
- Vollsuite je Variante als Runden-Gate.

## 5. Docs, Nummern, Commits, Version

- Topics-Zeilen D-646/D-647 im Einführungs-Commit gebucht; History § + Progress je Teil am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein gemeinsamer Abschluss-Bump als eigener Commit NACH
  grüner Suite (beide Varianten), VOR dem Device-Glance-Build (Zahlen aus `app/build.gradle.kts` ablesen;
  Planungsstand: 1.4.46/682).
- Plan-Verschiebung nach dem etablierten Muster: Geräteabnahme ausstehend → IMPLEMENTIERT-Header, Plan
  bleibt in `doc/plan/`; nach Nutzer-Bestätigung `git mv` nach `done/` mit ABGESCHLOSSEN-Header.
- Gerät: Wort tippen/committen → Doppel-Shift → Folge-Wort-Chips respektieren den neuen Case; Gelernt-
  Editor zeigt die neue Schreibweise (mit Flag-Schutz); Tips je Regel einmalig; Reclaim-Tip nur ohne
  vorherige Case-Demonstration.
