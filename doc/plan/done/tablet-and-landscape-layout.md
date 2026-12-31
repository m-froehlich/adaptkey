# AdaptKey — Plan: Layout für Tablet und Querformat

**Status: FERTIG in 1.6.62; vom Nutzer am 2026-12-31 abgeschlossen. Am Handy im Querformat in der schmalen Form bestätigt, die übrigen Gerätepunkte aus Abschnitt 6 (vor allem geteilt und Tablet) sind ungeprüft.**

Thema: D-716 (Tablet and Landscape Layout).

Origin: Der Nutzer wollte wissen, wie die Tastatur auf einem Tablet reagieren kann, und nannte das Querformat unbenutzbar, weil
die App dort den ganzen Bildschirm einnimmt. Die geteilte Tastatur und der Zahlenblock neben den Buchstaben sind seine Ideen.

---

## 0. Kurzfassung

- **Fundament:** Der Vollbildmodus wird abgeschaltet, die Zeilenhöhe richtet sich nach der Bildschirmhöhe.
- **Schmal** (Zeigefinger): Die Buchstaben liegen am Rand der Tipphand, daneben steht ein Zahlenblock. Die Zahlenreihe entfällt.
- **Geteilt** (zwei Daumen, ein Daumen): zwei Hälften an den Rändern, dazwischen ein Zahlenfeld.
- **Eine neue Einstellung:** „Geteilte Tastatur“ mit Automatisch, Immer und Nie.
- **Unverändert:** das Handy im Hochformat und der Aufbau der Zahlenseite.

---

## 1. Befund

Aus dem Code gelesen, nicht am Gerät geprüft.

1. **Vollbildmodus:** `AdaptKeyService` überschreibt `onEvaluateFullscreenMode()` nicht. Android zeigt deshalb im Querformat ein eigenes
   Textfeld über der Tastatur und verdeckt die App, auch auf Tablets.
2. **Feste Zeilenhöhe:** `BASE_ROW_HEIGHT_DP` ist 54, nur skaliert durch die drei Stufen aus D-681 (Keyboard Height Presets). Mit
   Zahlenreihe und Chip-Leiste sind das 333 dp, ein Handy ist quer aber nur etwa 360 bis 410 dp hoch.
3. **Volle Breite:** `AdaptKeyboardView.layoutKeys` verteilt jede Reihe über die ganze Breite. Auf einem 1280 dp breiten Tablet wird eine
   Buchstabentaste rund 125 dp breit.

### Gemessene Höhen

Mit Chip-Leiste (44 dp) und den Abständen aus D-55, ohne die Navigationsleiste des Systems:

| Gerät | mit Zahlenreihe | mit Zahlenblock oder Zahlenfeld |
|---|---|---|
| Handy quer, 412 dp hoch | 243 dp, 59 % (Zeile 36 dp) | 216 dp, 52 % (Zeile 40 dp) |
| Kleines Handy quer, 360 dp hoch | 243 dp, 68 % | 216 dp, 60 % |
| Tablet quer, 800 dp hoch | 333 dp, 42 % (Zeile 54 dp) | 272 dp, 34 % (Zeile 54 dp) |

Der Zahlenblock macht die Tastatur also niedriger, obwohl die Zeilen auf dem Handy höher sind.

---

## 2. Wann welche Form gilt

Entscheidend ist die nutzbare Breite des Fensters in dp, nicht ob das Gerät ein Tablet ist. So sind auch Foldables und das Handy im
Querformat erfasst.

- **Unter 600 dp:** alles wie heute.
- **Ab 600 dp:**

| Tippmuster | Automatisch | Immer | Nie |
|---|---|---|---|
| Zwei Daumen, nicht gewählt | geteilt | geteilt | schmal, mittig, Block rechts |
| Ein Daumen rechts oder links | geteilt | geteilt | schmal an der Handseite |
| Zeigefinger rechts oder links | schmal an der Handseite | geteilt | schmal an der Handseite |

Ein Daumen bekommt die geteilte Form, weil das Tippmuster für die ganze App gilt: Wer das Handy dreht, nimmt vermutlich beide Hände.
Ein Tablet mit einer Hand zu halten und mit dem Daumen zu bedienen, kommt praktisch nicht vor.

---

## 3. Maßnahmen

### M1: Fundament

- `onEvaluateFullscreenMode()` liefert immer `false`. Die Sonderfälle für den Vollbildmodus in `applyStableWindowLayout` entfallen,
  soweit sie dann unerreichbar sind.
- Die Wahl der Form und alle Maße liegen in einer neuen, Android-freien Klasse, die ohne Gerät testbar ist. Eingaben sind Breite, Höhe,
  Tippmuster, Einstellung und Höhenstufe.
- **Zeilenhöhe** nur in den breiten Formen: höchstens so hoch, dass die Tastatur mit Leiste die halbe Bildschirmhöhe belegt, nie unter
  40 dp und nie über dem Wert der Höhenstufe (D-681).
- `layoutKeys` verteilt die Reihen nicht mehr zwingend über die ganze Breite, sondern in vorgegebene Bereiche.
- Die ausklappbare Extra-Row ist fest 44 dp hoch und wäre damit höher als eine Zeile von 40 dp. Sie übernimmt die Zeilenhöhe, wenn
  diese kleiner ist.

### M2: Touch-Zonen

- **Speicher:** `OffsetModel` trennt heute nach Hoch- und Querformat. Neu wird nach Form getrennt: volle Breite, schmal, geteilt. Die
  Werte des Hochformats gelten für die volle Breite weiter. Die des Querformats entfallen, ihre Geometrie gibt es nicht mehr.
- **Kennungen:** Punkt, Komma und Leertaste gibt es auf derselben Fläche nun doppelt. `resolveRegularKey` sucht die Taste nach
  ihrer Kennung und fände immer die erste. Die Tasten des Zahlenblocks und die zweite Leertaste brauchen eigene Kennungen. Stellen, die
  „die“ Leertaste suchen, müssen beide kennen.
- **Seed:** `PatternSeed` leitet Tastaturbreite und Ruhelage aus allen Zeichentasten ab. Der Zahlenblock zählt dabei nicht mit, sonst
  verschieben sich die Zonen der Buchstaben. Bei erzwungener Teilung mit Zeigefinger gilt der Seed über beide Hälften.
- **Leere Flächen:** Das Modell gibt heute jeden Tap einer Taste. Taps in den toten Streifen und in die freie Fläche neben der
  Tastatur lösen künftig nichts aus.

### M3: Schmal mit Zahlenblock

```
Haus | Hause | Häuser          :  -  /
q w e r t z u i o p            1  2  3
a s d f g h j k l              4  5  6
⇧ y x c v b n m ⌫              7  8  9
!?# , [space]  . ⏎             .  0  ,
```

Die Skizze zeigt die linke Hand. Bei der rechten liegen die Buchstaben am rechten Rand und der Block links davon.

- **Maße:** Buchstaben höchstens 600 dp breit, Abstand 16 dp, Blocktasten 56 dp. Zusammen sind das rund 790 dp. Ist weniger Platz,
  schrumpfen beide; bei 600 dp Breite bleiben 42 dp je Buchstabe und 48 dp je Blocktaste.
- **Punkt links, Komma rechts der 0,** unabhängig von der Sprache.
- **Ziffern** behalten den langen Druck der Zahlenreihe (`KeyboardLayout.numberKey`), damit deren Sonderzeichen erreichbar bleiben.
- **Chip-Leiste** nur über den Buchstaben, samt ihren Knöpfen. Die Chips beginnen links mit dem wahrscheinlichsten; über die
  volle Breite läge er bei der rechten Hand am weitesten weg. Leiste für Autofill und Extra-Row verhalten sich genauso.
- **`:` `-` `/`** nutzen den Platz neben der Leiste. Sie liegen außerhalb der Tastaturansicht und werden eine kleine eigene Ansicht in
  der Zeile der Leiste. Sie schreiben über denselben Weg wie andere Zeichentasten und lernen keine Touch-Zonen.

### M4: Geteilt mit Zahlenfeld

```
Haus            |     Hause     |           Häuser
q w e r t           1 2 3              z u i o p
a s d f g           4 5 6                h j k l
⇧ y x c v           7 8 9               b n m  ⌫
!?# , [space]       . 0 ,         [space]  .   ⏎
```

- **Maße:** jede Hälfte höchstens 300 dp, Blocktasten 56 dp. Schmale Tablets im Hochformat: Hälften etwa 220 dp, Blocktasten 40 dp.
- **Toter Streifen** zwischen Buchstaben und Ziffern, je nach Platz 14 bis 24 dp, damit ein Fehltipp neben `t` keine Ziffer schreibt.
- **Lage des Zahlenfelds:** mittig. Ab etwa 1100 dp Breite liegt es an der rechten Hälfte, weil die Mitte dort rund 88 mm vom Rand
  entfernt und für die Daumen zu weit ist.
- Die Ziffern stehen in geraden Spalten, nur der Abstand zu den Buchstaben ist je Reihe verschieden.
- **Chip-Leiste** über die volle Breite, ohne die Zeile `:` `-` `/`.
- **Teilung der Reihen,** je Layout fest hinterlegt und per Test gegen `RowGeometry` geprüft:

| Layout | Reihe 1 | Reihe 2 | Reihe 3 |
|---|---|---|---|
| QWERTZ | `qwert` / `zuiop` | `asdfg` / `hjkl` | `yxcv` / `bnm` |
| QWERTY | `qwert` / `yuiop` | `asdfg` / `hjkl` | `zxcv` / `bnm` |
| AZERTY | `azert` / `yuiop` | `qsdfg` / `hjklm` | `wxcv` / `bn` |
| Aserbaidschanisch | `püşudb` / `myohxj` | `gısarn` / `əlicğ` | `çfvtk` / `eqzö` |
| Griechisch | `ςερτυ` / `θιοπ` | `ασδφγ` / `ηξκλ` | `ζχψω` / `βνμ` |
| Serbisch | `љњертз` / `уиопшђж` | `асдфг` / `хјклчћ` | `џцвб` / `нм` |
| Russisch | `йцукен` / `гшщзхъ` | `фывап` / `ролджэ` | `ячсми` / `тьбю` |
| Ukrainisch | `йцукен` / `гшщзхї` | `фівап` / `ролджє` | `ґячсм` / `итьбю` |

- Shift, `!?#`, Emoji-Taste und Komma gehören nach links; Backspace, Apostroph, Punkt und Enter nach rechts. In den Zeilen für
  Webadressen und E-Mail wird ebenfalls die Leertaste geteilt.
- **Glide-Typing** bleibt an. `GlideRecognizer` vergleicht den Wischweg mit den wirklichen Tastenmitten, und nur Buchstaben zählen.
  Laut Code sollte es über das Zahlenfeld hinweg funktionieren. Zeigt der Gerätetest das Gegenteil, wird es in der geteilten Form
  abgeschaltet, und der Text der Einstellung sagt das.

### M5: Einstellung und übrige Seiten

- **„Geteilte Tastatur“:** Automatisch (Standard), Immer, Nie. Der Text sagt, dass sie nur auf breiten Bildschirmen wirkt. Sie kommt in
  Backup, Feature-Übersicht und alle Sprachen der App.
- **Zahlenreihe (C-09):** Block und Zahlenfeld sind immer da, auch wenn die Zahlenreihe ausgeschaltet ist, denn sie kosten keine Höhe. Das
  Aufklappen der Zahlenreihe per Wischen (D-554) hat dort keine Wirkung.
- **Zahlen- und Sonderzeichenseite:** Tasten und Aufbau bleiben. In der schmalen Form nehmen sie die Fläche von Buchstaben und
  Block ein, in der geteilten liegen sie mittig mit höchstens 790 dp Breite. Mit fünf Reihen dürfen ihre Zeilen auf dem Handy
  bis 36 dp schrumpfen.
- **Emoji- und Zwischenablage-Panel** nehmen die volle Breite und wie heute die Höhe der Tastatur, die sie verdecken.
- **Kalibrierung und Touch-Zonen-Anzeige** zeigen die Form, die gerade gilt.
- **Testfeld in den Einstellungen:** `TryItOutView` wartet im Querformat auf ein Antippen, weil die Tastatur dort alles verdecken
  konnte. Prüfen, ob das noch nötig ist.

---

## 4. Nicht Teil dieses Plans

- Die Zahlenseite selbst. Der Apostroph auf ihrer Komma-Taste ist D-717 und hat einen eigenen Plan.
- Der Rechen-Chip, der bei `12+3.5+2=` auf einem deutschen Gerät 7 anbietet. Er wird vorab eigens behoben, denn die Punkt-Taste im
  Block macht solche Eingaben viel leichter.
- Eine frei verschiebbare Tastatur und ein Einhandmodus für das Hochformat.

---

## 5. Reihenfolge

M1, M2, M3, M4, M5. Das sind Arbeitsschritte; veröffentlicht wird alles zusammen. Nach M3 lohnt ein Zwischenstand für das Handy im
Querformat, weil Fundament und Zahlenblock sich dort schon beurteilen lassen.

---

## 6. Tests

**Unit- und Robolectric-Tests**

- Wahl der Form: alle Tippmuster, alle Werte der Einstellung, Breiten knapp unter und über 600 dp.
- Maße für 800 × 360, 915 × 412, 600 × 960, 800 × 1280 und 1280 × 800 dp: nichts überlappt, nichts ragt hinaus.
- Teilung: Jede Taste jedes Layouts kommt genau einmal vor. Alle Kennungen einer Fläche sind eindeutig.
- Taps in tote Streifen und freie Fläche schreiben nichts, beide Leertasten schreiben ein Leerzeichen.
- Der Seed der Buchstaben ist mit und ohne Zahlenblock gleich.
- Unter 600 dp bleiben alle Tastenrechtecke unverändert.

**Am Gerät oder Emulator**

1. Handy quer: Die App bleibt sichtbar, das Textfeld wird nicht verdeckt.
2. Drehen beim Tippen: Form und Touch-Zonen wechseln, das angefangene Wort bleibt.
3. Schmal, rechte und linke Hand: Lage, Chip-Leiste, Knöpfe der Zwischenablage, `:` `-` `/`.
4. Geteilt: Fehltipps am toten Streifen, Reichweite des Zahlenfelds, Sprachwechsel und Cursorsteuerung auf beiden Leertasten.
5. Glide-Typing über das Zahlenfeld hinweg, besonders bei erzwungener Teilung mit Zeigefinger.
6. Extra-Row, Korrekturlesen, Emoji-Panel, Autofill und langer Druck an den Rändern in beiden Formen.
7. Tablet im Emulator, hoch und quer, dazu ein Foldable beim Auf- und Zuklappen.
8. Geteilter Bildschirm mit zwei Apps.

---

## 7. Dokumentation

`doc/books/AdaptKey-Spec.md`, `doc/books/AdaptKey-Progress.md` und die Feature-Übersicht der App, jeweils mit der Umsetzung.
