# AdaptKey — Plan: Lernkern der Touch-Zonen vereinfachen

**Status: ERLEDIGT, vom Nutzer am 2026-12-31 abgeschlossen. Umgesetzt in 1.6.52 (M1 in 1.6.50), M6 in 1.6.63. Das Lernen ist am Gerät im Hochformat
bestätigt (seltener vertippt, keine Zone geschrumpft). Der neue Deckel, Querformat und Gesteneingabe sind am Gerät noch nicht geprüft.**

Thema: D-712 (Touch Learning Core). Löst die Lernregel aus D-649 (Touch Zone Learning Rethink), D-159 (Robust Zone
Weighting) und die Streuungs-Obergrenze aus D-656 (Touch-Zone Seed Gaps) ab. Lässt aus D-475 (Clean Learning Fix) nur das
Lernen aus fertigen Wörtern offen.

Origin: Der Nutzer hatte schon länger den Eindruck, dass ein guter Seed die beste Ausgangslage ist und das Lernen ihn eher
verschlechtert, und bat um eine grundsätzliche Prüfung samt der Frage, ob die Begrenzungen noch nötig sind.

---

## 0. Kurzfassung

- **Befund:** Das Lernen lässt häufig getippte Tasten schrumpfen. Seltene Nachbarn bleiben groß und nehmen ihnen Fläche weg.
- **M1:** Das Diagnose-Log zeigt die gelernten Rohwerte, damit der Zustand vor und nach dem Umbau messbar ist.
- **M2:** Gelernt wird nur noch, **wo** der Nutzer eine Taste trifft. Wie breit die Zone ist, bestimmt allein der Seed.
- **M3:** Rückfeder und Randgewichtung entfallen. Dafür verblasst Altes: Es zählen etwa die letzten 300 Taps je Taste.
- **M4:** Gelernt wird im Verhältnis zur Tastengröße, getrennt nach Hoch- und Querformat und nur auf der Buchstabenseite.
- **M5:** Die Zonen starten einmalig neu vom Seed des gewählten Tippstils.
- **M6:** Die Deckel bleiben zunächst. Der allgemeine Deckel wird erst nach der Messung am Gerät gelockert (seitlich 0,5 seit 1.6.63).
- Keine neue Einstellung.

---

## 1. Befund

### 1.1 Die Zonen des Nutzers

Bildschirmfoto vom 2026-12-30, Version 1.6.47, Seed „linker Zeigefinger“. Streuung in halben Tastenbreiten und -höhen,
aus dem Bild abgelesen (Genauigkeit etwa ±0,03):

| Taste | getippt | waagerecht heute | Seed | senkrecht heute | Seed |
|---|---|---|---|---|---|
| `e` | sehr oft | 0,30 | 0,51 | 0,29 | 0,45 |
| `a` | oft | 0,36 | 0,55 | 0,26 | 0,45 |
| `i` | oft | 0,51 | 1,25 | 0,25 | 0,45 |
| `n` | sehr oft | 0,56 | 1,25 | 0,26 | 0,45 |
| `j` | selten | 1,05 | 1,22 | 0,41 | 0,45 |
| `q` | sehr selten | 0,56 | 0,55 | 0,44 | 0,45 |
| `8` | selten | 1,16 | 1,25 | 0,45 | 0,45 |

Je häufiger eine Taste getippt wird, desto kleiner ist sie. Mit diesen Werten nachgerechnet, welcher Anteil der sichtbaren
Tastenfläche an Nachbarn geht:

| Taste | heute | mit der Streuung des Seeds, Versatz unverändert |
|---|---|---|
| `h` | 26 % an `j`, 5 % an `z` | 9 % an `j` |
| `t` | 25 % an `z`, 3 % an `5` | 10 % an `z` |
| `n` | 17 % an `m`, 5 % an `j`, 1 % an `k` | 7 % an `m` |
| `i` | 18 % an `o`, 5 % an `8` | 8 % an `o` |
| `c` | 19 % an `v`, 1 % an `x` | 8 % an `v` |
| `e` | 6 % an `3`, 6 % an `r` | 7 % an `r` |

**Rohwerte aus dem Log (M1, 2026-12-30, rund 6.000 Taps):** `e` 0,285 nach 669 Taps, `n` 0,527 nach 355, `i` 0,494 nach 412; `3` 0,516 nach 26.
Ab der Tastaturmitte liegen die gelernten Versätze der Buchstaben zwischen -0,34 und -0,56 und damit jenseits des Deckels von 0,3. Sie sind
aber noch von der Rückfeder zum Seed (-0,4 bis -0,5) hin verzerrt; über M6 entscheiden deshalb erst die Werte nach dem Umbau.

### 1.2 Ursachen im Code (`OffsetModel`)

1. **Schrumpfen:** `weightFor` gibt einem Tap am Rand der gelernten Zone wenig Gewicht. Aus so gewichteten Taps berechnet,
   fällt die Streuung immer zu klein aus, und die kleinere Streuung senkt das Gewicht der nächsten Rand-Taps weiter.
2. **Selbstbestätigung:** `record` lernt für die Taste, die gewonnen hat. Geht ein Tap an den breiten Nachbarn, lernt
   dieser davon und die gemeinte Taste erfährt nichts.
3. **Rückfeder gegen Lernen:** Die Feder zieht mit fester Kraft zum Seed, der Lernschritt wird mit der Zahl der Taps immer
   kleiner. Auf Dauer gewinnt die Feder, auch gegen einen echten Versatz.
4. **Pixel statt Verhältnis:** Mittelwert und Streuung werden in Pixeln je Zeichen gespeichert. Hoch- und Querformat,
   verschiedene Tastaturhöhen sowie Zahlenreihe und Ziffernseite teilen sich dieselben Werte.

### 1.3 Simulation

Tastaturmaße des Nutzers, deutsche Texte aus `doc/examples/texts/de`, 60.000 Taps je Lauf, sechs erdachte Tipper (mittig,
zwei Stärken Versatz, wie der Seed, ungenau, Haltungswechsel). Der Nachbau entschied in 20.000 Taps wie die echte Klasse.
Fehlgriffe in Prozent, Mittel über die Tipper:

| Variante | linker Zeigefinger | beide Daumen | rechter Daumen |
|---|---|---|---|
| nur Seed | 8,1 | 4,4 | 5,6 |
| heute | 11,1 | 9,2 | 11,6 |
| **M2 + M3, Deckel wie heute** | **3,4** | **2,8** | **3,6** |
| M2 + M3, allgemeiner Deckel 0,5 | 3,4 | 2,7 | 3,3 |
| M2 + M3, ohne Deckel | 3,9 | 2,7 | 3,8 |

- Trifft der Tipper genau wie der Seed, bleibt der Vorschlag praktisch gleichauf mit ihm (Zeigefinger 1,84 statt 1,77 %,
  Daumen 1,27 statt 1,30 %). Heute sind es 4,9 und 5,1 %.
- Für `e` beim Tipper „wie der Seed“ sagte die Simulation eine Streuung von 0,29 voraus; gemessen sind 0,30.
- **Grenze der Aussage:** Die Tipper sind erdacht. Belastbar ist die Reihenfolge der Varianten, nicht die genaue Zahl.
  Nach einem Haltungswechsel ist ein fester Seed anfangs manchmal besser.

### 1.4 Vergleich mit Gboard

Google hat das mit echten Nutzern untersucht („Spatial model personalization in Gboard“, 2022,
https://arxiv.org/pdf/2209.11311): Persönliche Mittelpunkte verbesserten Fehler und Tempo leicht, aber gesichert.
Persönliche Streuung brachte kaum etwas und wurde nicht übernommen. Es zählen nur die letzten rund 800 Taps insgesamt.

---

## 2. Maßnahmen

### M1: Rohwerte im Diagnose-Log

- Beim Einschalten der Touch-Zonen-Anzeige (⋮-Menü der Extra-Row, „Tippzonen“) schreibt die View je Taste eine Zeile ins Log, sofern es
  eingeschaltet ist: Anzahl, gelernter Versatz **vor** dem Deckel, verwendeter Versatz nach dem Deckel, Streuung.
- Alle Werte in halben Tastenbreiten und -höhen, damit sie vor und nach dem Umbau vergleichbar sind.
- M1 kommt in einem **eigenen Build vor** dem Umbau. So lassen sich die heutigen Werte noch sichern (M5 verwirft sie).

### M2: Feste Streuung aus dem Seed

- `resolve` und `rankedCandidates` nehmen die Streuung immer aus dem Seed der aktuellen Geometrie, ohne Seed aus dem
  geometrischen Standardwert. `m2Dx`/`m2Dy`, `VARIANCE_FLOOR_FRACTION`, `VARIANCE_CEILING_FACTOR` und
  `SEED_SPREAD_SPRING_GAIN` entfallen.
- Der enge Seed des Apostrophs aus D-702 (Apostrophe Seed and Growing Sticky Zone) bleibt und wirkt damit dauerhaft.

### M3: Neue Lernregel für den Versatz

- Jeder Tap zählt gleich viel. Der Versatz rückt je Tap um `1 / (min(n, 300) + 25)` des Abstands zum Treffpunkt nach. `n`
  ist die Zahl der Taps dieser Taste und beginnt mit den 25 des Seeds.
- Anfangs bewegt ein Tap die Zone also um 1/50 des Abstands, später nie um weniger als 1/325. Dadurch verblassen alte Taps
  von selbst, auch nach einer schlechten Tippphase oder einem Haltungswechsel.
- `weightFor`, `MIN_SAMPLE_WEIGHT`, `applySeedSpring`, `CENTER_GATE_FRACTION` und `SEED_SPRING_GAIN` entfallen.
- **Zurücknehmen:** `record` gibt den angewandten Schritt zurück, `unrecord` rechnet damit den Tap heraus:
  `alt = (neu - schritt * abweichung) / (1 - schritt)`. Direkt danach ist das exakt, nach weiteren Taps eine gute Näherung.
  Umgesetzt mit einem Objekt `LearnedTap` statt eines Gewichts; für nicht gelernte Taps ist es `null`.
- **Unverändert:** Mehrdeutige Taps an der Leertaste, umgedeutete Backspace-Taps und Inkognito-Felder lernen nicht; ein
  sofort korrigierter Fehltreffer wird verlernt; der Schalter „Lernen“ bleibt.

### M4: Verhältniswerte und getrennte Lagen

- Gespeichert werden je Taste nur `n` und der Versatz in Anteilen der halben Breite und Höhe. Erst beim Auswerten entstehen
  Pixel. Damit stimmen die Zonen bei jeder Tastaturhöhe und Tastengröße.
- Es gibt zwei getrennte Sätze: Buchstabenseite im Hochformat und im Querformat.
- Die Symbol- und Ziffernseiten lernen nicht mehr und werten rein nach Tastenmitte und -größe aus. Heute lernen sie in
  dieselben Ziffern- und Satzzeichentasten hinein wie die Buchstabenseite.
- Der Seed selbst wird nicht mehr gespeichert. Eine Taste ohne Daten steht auf ihrem Seed; `fillMissingSeedStats` entfällt.
- Ebenfalls entfallen die ungenutzten Teile `merge`, `sizeCount`, `meanSize` und `meanContactArea`.

### M5: Übergang

- Das neue Format bekommt einen eigenen Schlüssel in `OffsetStore`. Der alte wird beim ersten Speichern entfernt.
- **Alte Werte werden nicht übernommen.** Sie sind zur Rückfeder hin verzerrt, stammen teils von falsch zugeordneten Taps
  und verraten weder Format noch Seite. Der gewählte Tippstil bleibt.
- Der Neustart kostet wenig: Eine Taste hat einen echten Versatz nach 100 Taps zu zwei Dritteln gelernt, nach 200 zu vier
  Fünfteln.
- Das ändert bewusst die bisherige Linie „Gelerntes wird bei einem Update nie verworfen“ und gehört in die Release Notes.

### M6: Deckel

| Deckel | jetzt | nach der Messung |
|---|---|---|
| Unterste Reihe zur Leertaste, Enter ↔ Backspace, `m` ↔ Backspace (0,25) | bleibt | bleibt; ein Fehlgriff ist dort teurer |
| Buchstaben und Ziffern zum Nachbarn (0,3) | bleibt | 0,5, wenn das Log Rohwerte klar jenseits von 0,3 zeigt |
| Allgemein (0,5) | bleibt | bleibt als Sicherung |

Ganz ohne Deckel schnitt die Simulation bei ungenauen Tippern schlechter ab. Eine Sicherung bleibt also sinnvoll.

**Entschieden am 2026-12-31 nach dem Log des Nutzers:** Seitlich gilt 0,5, denn `t`, `i`, `o`, `p`, `l`, `m` und `n` liegen bei -0,41 bis -0,63. Zur nächsten
Reihe bleibt es bei 0,3, dort liegt nur `e` knapp darüber (0,31).

### M7: Anzeige

- Die Ellipse zeigt die feste Streuung des Seeds, der Punkt den gelernten Versatz, der Ring den Seed.
- Die Verbindungslinie der Rückfeder entfällt.
- `CalibrationActivity` zeigt den Hinweis „noch nichts gelernt“ bisher bei null Taps. Künftig richtet er sich danach, ob ein
  Tippstil gewählt ist.

---

## 3. Betroffene Stellen

- `touch/OffsetModel.kt`, `touch/OffsetStore.kt`, `touch/PatternSeed.kt` (liefert Seeds statt Statistiken)
- `keyboard/AdaptKeyboardView.kt`: Lernen in `beginPress`, `installSeedAnchors`, `drawTouchModel`, `glideKeyGeometry`
- `settings/CalibrationActivity.kt`: Vorschau, Stilwechsel, Reset, Assistent
- `AdaptKeyService.kt`: Laden, Speichern, Zurücknehmen einer abgelehnten Korrektur
- `touch/AmbiguityBands.kt`, `suggestion/RawCoordinateCorrection.kt`: nutzen das Modell. Die Abstände in
  `RawCoordinateCorrection` ändern sich mit der Streuung, deshalb deren Tests gezielt prüfen.

---

## 4. Bewusst nicht enthalten

- **Lernen aus fertigen Wörtern** (D-475): brachte in der Simulation nur 0,2 bis 0,4 Prozentpunkte zusätzlich, greift aber
  tief in den Schreibablauf ein. Neu bewerten, wenn dieser Plan sich im Alltag bewährt hat.
- **Ein gemeinsamer Versatz für alle Tasten:** ohne Wörter als Lehrer lief er bei ungenauen Tippern in der Simulation davon.
- Neue Seed-Werte, neue Einstellungen, Erkennung der Handhaltung.

---

## 5. Tests

- **Lernregel:** erster Schritt 1/50, kleinster Schritt 1/325; gleichmäßiger Versatz wird erreicht; nach einem
  Haltungswechsel folgt die Zone.
- **Kein Schrumpfen:** Die Streuung ist nach beliebig vielen Taps gleich dem Seed.
- **Zurücknehmen:** direkt danach exakt, für nicht gelernte Taps wirkungslos.
- **Verhältniswerte:** gleiche Zone bei Tastaturhöhe 85 und 115 %; Hoch- und Querformat beeinflussen sich nicht; die
  Ziffernseite ändert die Zahlenreihe nicht.
- **Übergang:** Ein alter Datensatz führt zum Seed des gespeicherten Tippstils; der Stil bleibt; der alte Schlüssel ist weg.
- **Fälle aus früheren Meldungen:** Der `l`-Tap aus D-702 ergibt weiter `l`; die Tests der Deckel bleiben grün.
- **Simulation als fester Test:** kleiner Lauf mit festem Zufallswert und Laufzeit von wenigen Sekunden. Prüft für jeden
  Tippstil: Trifft der Tipper wie der Seed, ist das Lernen höchstens 0,3 Prozentpunkte schlechter als der reine Seed; bei
  deutlichem Versatz ist es klar besser. Jeder zweite Fehltreffer wird dabei sofort korrigiert und verlernt. Damit fällt ein Rückschritt künftig sofort auf.

---

## 6. Abnahme am Gerät

1. **Vor dem Umbau:** Build mit M1, Log einschalten, „Tippzonen“ einschalten, Log sofort sichern. Es reicht nur
   60 Sekunden zurück.
2. **Direkt nach dem Umbau:** Alle Zonen stehen auf dem Seed; `e` ist so groß wie `3`.
3. **Nach einigen Tagen:** `e`, `n`, `i` sind nicht geschrumpft. `h` statt `j`, `t` statt `z` und `n` statt `m` kommen
   zuverlässig.
4. **Log erneut sichern:** Zeigen viele Tasten der rechten Hälfte Rohwerte klar jenseits von 0,3, folgt die Lockerung aus M6.
5. Querformat, andere Tastaturhöhe, Ziffernseite und Gesteneingabe kurz prüfen.

---

## 7. Reihenfolge

1. M1, Version um eine Patch-Stelle erhöhen, Build für die Vorher-Messung.
2. M2 bis M5 und M7 zusammen mit Tests, denn sie teilen sich Datenmodell und Speicherformat.
3. `doc/books/AdaptKey-Spec.md` (Abschnitte T-03, T-06, §43, §48) und die übrigen Bücher nachziehen, Version erhöhen, bauen.
4. Abnahme, danach Entscheidung über M6.
