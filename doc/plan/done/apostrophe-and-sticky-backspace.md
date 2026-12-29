# AdaptKey — Plan: Enger Apostroph-Seed und wachsende Backspace-Klebezone

**Status: ABGESCHLOSSEN (2026-12-29). Umgesetzt in 1.6.34, erster Eindruck am Gerät gut, vom Nutzer abgeschlossen.
Ob es sich bewährt, zeigt der Alltag; Startwerte bei Bedarf nachstellen.**

Thema: D-702 (Apostrophe Seed and Growing Sticky Zone). Baut auf D-361 (Sticky-Shift Window), D-649 (Touch Zone
Learning Rethink) und D-656 (Touch-Zone Seed Gaps) auf.

Origin: Nutzer-Beobachtung (2026-12-29): beim Tippen erscheint `'` statt `l`, und beim Korrigieren wird dann das Zeichen
davor gelöscht, was ohne Pause „ewig so weiter gehen würde“. Enger Seed und wachsende Klebezone sind Vorschläge des Nutzers.

---

## 0. Kurzfassung

- **Befund:** Der Nutzer hat beide Male `l` getroffen. Den ersten Tap gab das Touch-Modell an `'`, den zweiten die
  Klebezone an Backspace.
- **M1:** `'` bekommt in jedem Tippstil einen engen Seed ohne seitliche Verschiebung.
- **M2:** Die Klebezone ist nach dem ersten Backspace null und wächst erst mit einer schnellen Folge bis zum Maximum.
- **M3:** Umgedeutete Taps werden nicht gelernt; ein sofort korrigierter Fehltreffer wird verlernt.
- **M4:** Das Log zeigt, wenn die Klebezone einen Tap umgedeutet hat.
- Keine neue Einstellung.

---

## 1. Befund

Log vom 2026-12-29, Wort „selbst“. Die `l`-Taste reicht von x 866,6 bis 960,2 und von y 309,3 bis 437,9.

| Tap (x / y) | liegt auf | gewertet als |
|---|---|---|
| 870,4 / 424,6 | `l`, Ecke unten links | `'` |
| 952,0 / 538,3 | Backspace | Backspace, löscht `'` |
| 878,9 / 380,8 | `l`, etwas unter der Mitte | Backspace, löscht `e` |
| 886,4 / 367,7 | `l` | `l`, nach einer Pause |

### 1.1 `l` wird zu `'`

- Der Tap lag 150 px links der Mitte von `'`. Geometrisch wäre er `l`; entschieden hat also `OffsetModel.resolve`.
- `PatternSeed.shapeFor` macht den Seed mit der Entfernung zur Ausgangsposition breiter. Für den linken Zeigefinger hat
  `'` am rechten Rand eine waagerechte Streuung von 1,25 halben Tastenbreiten und ist zusätzlich nach links verschoben.
- `l` wird oft getippt und kann eng werden, `'` bleibt breit. Nachgerechnet gewinnt `'` den Tap, sobald die gelernte
  Streuung von `l` bei etwa 11/15 px liegt. **Schluss aus der Rechnung, nicht gemessen:** die gelernten Werte des
  Geräts stehen nicht im Log.
- Die Annahme hinter dem breiten Seed passt nicht zu `'`: Die Taste wird bewusst angetippt, nicht im Schreibfluss.

### 1.2 `l` wird zu Backspace

- `resolveKey` prüft die Klebezone vor dem Touch-Modell. Innerhalb des Doppeltipp-Delays (Standard 400 ms) gehören die
  nahen 45 % jeder Nachbartaste zu Backspace (`BACKSPACE_STICKY_ZONE_FRACTION`).
- Der Tap kam gut 200 ms nach dem ersten Backspace und lag 0,8 px innerhalb dieser Zone.
- `beginPress` startet das Zeitfenster bei jedem Tap neu, der als Backspace gilt, auch bei einem umgedeuteten. Wer zügig
  weiter auf den unteren Teil von `l` tippt, löscht also immer weiter.

### 1.3 Lernen

`beginPress` lernt jeden Tap für die Taste, die gewonnen hat. Beide Fehltreffer wurden so zu Trainingsdaten für `'` und
Backspace. `unrecord` gibt es bisher nur für den Glide-Anspruch und die zurückgewiesene Korrektur nach Koordinaten.

---

## 2. Maßnahmen

### M1: Enger Seed für `'`

- `PatternSeed` behandelt die Taste `c:'` in jedem Tippstil gleich: waagerechte Streuung **0,35** halbe Tastenbreiten,
  keine Verschiebung (`meanDx` und `meanDy` 0). Senkrecht bleibt die Streuung des Tippstils ohne den Daumen-Zuschlag für
  obere Reihen. Gilt für QWERTZ, QWERTY und AZERTY (dort rechts von `m`).
- **Wirkt ohne Reset:** `installSeeds` leitet die Anker bei jedem Start neu ab, und die gelernte Varianz ist auf das
  Doppelte des Seeds gedeckelt (`VARIANCE_CEILING_FACTOR`). Eine gelernte Verschiebung nach links bleibt zunächst
  bestehen, ist aber auf 0,3 halbe Tastenbreiten begrenzt.
- **Nachgerechnet:** Mit 0,35 gewinnt `l` den Tap aus 1.1 selbst bei engster `l`-Zone und ungünstigster gelernter
  `'`-Zone. Mit 0,45 würde `'` in diesem Grenzfall noch knapp gewinnen.
- **Preis:** Bei ganz frischem `l` (linker Zeigefinger) gehen etwa die linken 10 px von `'` an `l`; bei trainiertem `l`
  liegt die Grenze ungefähr in der Lücke zwischen beiden Tasten.

### M2: Wachsende Klebezone

Die Logik kommt in eine eigene Klasse ohne Android-Abhängigkeit (Vorschlag: `StickyBackspaceZone` im Paket `keyboard`),
damit sie ohne Gerät testbar ist. Sie führt eine Stufe von 0 bis 4:

| Stufe | Echte Backspace-Taps in Folge | Anteil der Nachbartaste |
|---|---|---|
| 0 | 1 | aus |
| 1 | 2 | 5 % |
| 2 | 3 | 15 % |
| 3 | 4 | 30 % |
| 4 | ab 5 | 45 % |

1. **Folge:** Ein echter Backspace-Tap innerhalb des Doppeltipp-Delays nach dem letzten erhöht die Stufe um eins. Nach
   Ablauf des Delays beginnt der nächste wieder bei Stufe 0. Auch jede andere Taste beendet die Folge.
2. **Stufe 0 ist ganz aus:** Auch die Lücke zwischen den Tasten wird dann nicht Backspace zugeschlagen; das Touch-Modell
   entscheidet wie bei jeder anderen Taste.
3. **Umgedeuteter Tap:** So heißt ein Tap nur, wenn das Touch-Modell allein eine andere Taste gewählt hätte. Er löscht
   und hält das Zeitfenster offen, senkt die Stufe aber um eins. So endet die Löschschleife nach wenigen Taps von
   selbst, während die Hilfe mitten in einer schnellen Serie erhalten bleibt.
4. **Enter:** Für Enter gelten schon ab dem ersten Backspace mindestens **15 %** samt Lücke, denn ein Fehltreffer kann
   dort eine Nachricht abschicken. Dieses Minimum entfällt direkt nach einem umgedeuteten Tap, damit auch bei Enter keine
   Schleife entsteht.
5. **Gedrückthalten** zählt nicht als Folge: Es setzt die Stufe auf 0, hält das Zeitfenster aber wie bisher offen, sodass
   nach dem Loslassen nur der Schutz für Enter wirkt.

Der Schalter „Backspace klebend“ und das gemeinsame Doppeltipp-Delay bleiben. Die Beschreibung des Schalters wird in allen
Sprachen, die sie übersetzen, an das neue Verhalten angepasst.

### M3: Lernen

1. Ein umgedeuteter Tap wird nicht gelernt (`NOT_RECORDED_WEIGHT`).
2. Bei der direkten Folge **Zeichen A → genau ein Backspace → Zeichen B** wird der Tap von A mit `unrecord` verlernt, wenn
   B eine andere Taste ist und auf der Tastatur unmittelbar neben A liegt. Beispiel: `'` → Backspace → `l`.
3. Löschen allein verlernt nichts, denn der Nutzer kann es sich anders überlegt haben. Mehrere Backspaces, Gedrückthalten,
   Wischen, Glide, ein Feldwechsel oder mehr als 3 s zwischen A und B verwerfen den Merker.
4. Der gemerkte Tap braucht genau die Argumente des ursprünglichen `record`, samt Gewicht. Wurde er nicht gelernt
   (Lernen aus, Inkognito, mehrdeutig), passiert nichts. Er darf nicht doppelt verlernt werden, falls eine andere Stelle
   ihn bereits zurückgenommen hat.

### M4: Log

Die Zeile `rawTap` nennt bei offenem Zeitfenster die Stufe der Klebezone und bei einem umgedeuteten Tap die Taste, die das
Touch-Modell gewählt hätte. Bisher sieht ein umgedeuteter Tap aus wie ein echter Backspace.

---

## 3. Bewusst nicht enthalten

- **Allgemeine Regel im Touch-Modell**, die einen Tap klar innerhalb einer Taste vor weit entfernten Tasten schützt. Der
  enge Seed behebt den gemeldeten Fall. Fällt im Log ein weiteres Tastenpaar auf, wird sie neu besprochen.
- Seeds anderer Tasten, neue Einstellungen und ein Zurücksetzen gelernter Zonen.

---

## 4. Tests

- **`PatternSeedTest`:** `'` ist in jedem Tippstil eng und nicht verschoben; die Seeds aller anderen Tasten bleiben
  unverändert; `UNKNOWN` liefert weiterhin nichts.
- **`OffsetModelTest`:** Der Tap 870,4 / 424,6 mit der Geometrie aus dem Log ergibt `l`, auch bei engster `l`-Zone und
  breit gelerntem `'`. Ein Tap auf die Mitte von `'` ergibt `'`.
- **Klebezone:** Wachstum über alle Stufen, Rücksetzen nach Pause und nach anderer Taste, Absenken bei umgedeuteten Taps,
  Ende der Löschschleife, Minimum für Enter und dessen Wegfall, Gedrückthalten.
- **Ablauf aus dem Log** an der echten View: `'`, Backspace, 200 ms später 878,9 / 380,8 ergibt `l`.
- **Lernen:** Umgedeutet wird nicht gelernt; `'` → Backspace → `l` verlernt genau einen Tap; `'` → Backspace → `a` und
  `'` → zwei Backspaces → `l` verlernen nichts.

---

## 5. Abnahme am Gerät

1. Im Schreibfluss Wörter mit `l` tippen („selbst“, „alles“, „viel“): kein `'` statt `l`.
2. `'` und `"` bewusst antippen: beide kommen weiterhin zuverlässig.
3. Ein Zeichen löschen und sofort `l` oder `m` tippen: der Buchstabe erscheint.
4. Sieben Zeichen schnell löschen: kein Buchstabe und kein Enter dazwischen.
5. Direkt danach ohne Pause `l` tippen: Es kommt nach höchstens wenigen Taps.

Stufen, Enter-Minimum und Seed-Breite sind Startwerte und werden nach dieser Abnahme bei Bedarf nachgestellt.

---

## 6. Reihenfolge

1. M1 mit Tests.
2. M2 und M4 mit Tests.
3. M3 mit Tests.
4. `doc/books/AdaptKey-Spec.md` (Abschnitt L-04) und die übrigen Bücher nachziehen, Version um eine Patch-Stelle erhöhen,
   danach bauen.
