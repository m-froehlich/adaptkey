# AdaptKey — Plan: Komma auf der E-Mail-Tastatur

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-10): die Runde 1.4.43/679
vom Nutzer bestätigt — „Gut, so gefällt mir das. Bitte abschließen." Umsetzung in zwei Code-Commits
(05dbc32c Erstform, 62447c73 die Ent-Redundanz-Korrektur) + Docs + zwei Bumps je als eigener Commit
vor dem jeweiligen Glance-Build (1.4.41 -> 1.4.42/678 Erstform, 1.4.42 -> 1.4.43/679 Korrektur).
Die vier Platzierungs-Calls stehen in §3, die Geräte-Checkliste in §6.**

Origin: Nutzer-Anfrage (2026-12-10): „Auf der E-Mail-Tastatur fehlt die Möglichkeit ein Komma zu
tippen. Wenn ich mehrere Adressen in ein Feld eingeben will, werden sie per Komma getrennt. Bitte
mach mir einen Vorschlag, wo es am besten unterzubringen ist."

---

## 0. Kurzfassung

- Der Befund ist real: die E-Mail-Unterste Reihe (`emailBottomRow`) hat **kein Komma** — die
  L-02-Komma-Taste der Buchstabenreihe ist dort durch `@` ersetzt, daneben liegt die Bindestrich-
  Taste (`-`, Langdruck `_`). Mehrere Empfänger in einem To-Feld (Gmail & Co trennen per Komma)
  sind damit nicht tippbar.
- **Entschieden per Nutzer-Call (2026-12-10), drei Schärfungen im Dialog:** das Komma kommt als
  Ecke auf die beiden E-Mail-spezifischen Tasten — die `@`-Taste trägt das Komma als **rechte
  Ecke** (Geradeaus-Langdruck-Release committet es, die Vor-Auswahl der D-526-Eckreihe), die
  Minus-Taste **bleibt die Voll-Taste** („Das Minus ist einfach zu wichtig für so viele Adressen.
  Braucht man dauernd. Das Komma eher selten.") und bekommt das Komma als **linke Ecke**; das `+`
  (plus-addressing) wird die **linke Ecke der `@`-Taste** („Dann sind alle Zeichen sichtbar" —
  jede Popup-Zelle hat ihren Ecken-Glyphen).
- Endform der Reihe (nach der Ent-Redundanz-Korrektur, Call 4): `!?#` · `@` (Ecke `,`) · `-`
  (Ecken `+` | `_`) · Space · `.` · ↵ — Gewichte und Finanzierungs-Arithmetik unangetastet. Alle
  vier Zeichen sichtbar und je genau einmal: `+` links auf der Minus-Taste, `,` rechts auf `@`
  (Einzel-Ecke — der Geradeaus-Langdruck-Release committet direkt, kein Popup), `-` als Tap,
  `_` als Release-Default.
- Kein neuer String, kein Tip, kein Setting — die Ecken-Symbole erklären die Wege sichtbar selbst
  (D-636-Setting gate't die Glyphen, die Wege selbst bleiben immer aktiv).
- Ursprüngliche Empfehlung des Plans (Komma übernimmt den Bindestrich-Platz) ist **überholt** — der
  Nutzer-Call hat eine bessere Aufteilung entschieden: nichts verliert seinen Tap, und das Komma
  bekommt mit dem Langdruck auf `@` den schnellstmöglichen Weg (kein Popup, kein Slide).

## 1. Befund (Analyse 2026-12-10)

- Die „E-Mail-Tastatur" ist wie URL nur ein Untere-Reihen-Tausch auf der Buchstabenfläche:
  `emailMode = isEmailField(info)` (`app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt:2370`),
  Reihe gebaut von `KeyboardLayout.emailBottomRow()` (`app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyboardLayout.kt:436-445`):
  `!?#` (1.3) · `@` (1.4) · `-` (1.4) · Space (1.8) · `.` (1.4, TLD-Popup) · ↵ (1.3) — Reihe-Summe 8.6,
  identisch zur gewöhnlichen Reihe; der Platz für den Bindestrich ist aus der Verengerung des Space
  finanziert (3.2 → 1.8, `EMAIL_SPACE_WEIGHT`/`EMAIL_DASH_KEY_WEIGHT`, `KeyboardLayout.kt:131-135`).
- **Alle sechs Buchstaben-Geometrien teilen diese eine Reihe** (KeyboardLayout, Azerty, Greek,
  Jcuken, Serbian, Azerbaijani — jeweils `emailBottomRow`-Aufruf): eine Änderung deckt alle ab.
- Das `@`-Popup war seit D-499 die eigenständige Adress-Liste `EMAIL_AT_ALTERNATIVES = ["-", "_", "+"]`
  (`KeyboardLayout.kt:129`): das `@` selbst fehlte, D-44 fiel auf Index 0 zurück — Langdruck auf `@`
  committete bereits `-` direkt. Der D-499-Nutzer-Satz („`,` `:` `;` sind in einer E-Mail-Adresse
  schlicht Unsinn") zielte auf die *Adresse* — die Spannung dieses Plans ist das *Feld*: ein To-Feld
  trägt viele Adressen, das Komma ist der Standard-Trenner dazwischen (im Autocomplete-Feld beendet
  es den aktuellen Empfänger). Der Nutzer-Call supersediert den D-499-Teil bewusst.
- Gesten in diesem Modus: der D-632-Instant-Popup-Wisch ist für E-Mail **bewusst abgeschaltet**
  (`isAltPopupSwipeKey`, `app/src/main/kotlin/de/froehlichmedia/adaptkey/gesture/KeyGesture.kt:46-55` —
  `!urlMode && !emailMode`), Popups öffnen nur per Langdruck; der Space-Wisch ist der gewöhnliche
  D-19-Seitenwechsel (G-01-Sprachwechsel abgeschaltet, `KeyGesture.kt:115`).
- **Mechanik verifiziert:** `isDualCornerStraddle` (`keyboard/HorizontalLongPressPopup.kt:283-290`)
  erkennt `[leftCorner, extras…, rightCorner]` an `leftHint`/`hint` + Erst-/Letzt-Zelle; die
  D-526-Eckreihe (`:340-430`) zentriert das Eck-Paar über der Taste und reiht Extras **rechts-first**
  außen ein (ein Extra → rechts des rechten Ecks), die **Vor-Auswahl bleibt immer die rechte Ecke**
  (`AdaptKeyboardView.openPopup`, `keyboard/AdaptKeyboardView.kt:3013-3032`: „The pre-selection always
  stays the right-corner cell (the release default)"). Geradeaus-Langdruck auf der Minus-Taste
  committet also weiterhin `_`, Slide links `,`, Slide rechts `+`.
- Die Einzel-Ecken-Form für `@` ist etabliert: Post-D-634-Ausrufezeichen-Taste und Apostroph-Taste
  (`apostropheKey`, `KeyboardLayout.kt:575-580`) — einzelne Ecke, Langdruck committet direkt ohne
  Popup; `hasLongPressAction` (`:470-475`) feuert über `defaultCornerHint != null`.
- Tests, die die Reihe pinnen: `app/src/test/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyboardLayoutTest.kt:665-735`
  (Reihenform, D-499-`@`-Popup **mit der `assertFalse(alternatives.contains(","))`-Nadel**, Bindestrich-
  Einzelform, TLD-Popup, URL-Priorität) plus je eine Gleichheits-Sonde in AzertyLayoutTest:229,
  GreekLayoutTest:136, JcukenLayoutTest:112, SerbianLayoutTest:132, AzerbaijaniLayoutTest:102 — die
  Sonden vergleichen gegen `KeyboardLayout.rows(emailMode = true)` und bleiben bei einer Änderung des
  Shared Builders grün. Die D-499-Nadel dreht sich bewusst um (§3 Call 1).
- Präzedenzen: D-633/D-634 (Platzierungs-Calls mit Optionen + Nutzer-Entscheid, Einzel-Ecke mit
  Direkt-Commit als die vom Nutzer bevorzugte Schnell-Form), D-499 (Nutzer holte Redundanz bewusst
  zurück / entkoppelte Listen bewusst), D-614/D-637 (Popup-Auswahl-Feedback und Verzögerung betreffen
  die neue Eckreihe automatisch mit).

## 2. Varianten (Bewertung vor dem Call — zur Dokumentation, überholt)

- (a) ursprüngliche Empfehlung: Komma übernimmt den Bindestrich-Platz mit reduziertem Popup
  `[- _]` — **vom Call überholt** (der Bindestrich hätte seinen Tap verloren; genau das wertet der
  Nutzer jetzt explizit: das Minus ist zu wichtig für den Tausch).
- (a2) nacktes Komma auf dem Bindestrich-Platz — überholt wie (a).
- (b) D-633-Muster: Komma als linke Ecke der `@`-Taste + erste Popup-Zelle — als alleiniger Weg
  überholt (Langdruck + Slide je Empfänger); die Idee lebt im Endstand weiter: das Komma hängt
  jetzt an BEIDEN E-Mail-Tasten als sichtbare Ecke.
- (c) Komma ins Punkt-/TLD-Popup — abgelehnt (semantischer Mix).
- (d) Space weiter verengen + 0.6-Mini-Komma — abgelehnt (L-02-Inversion).
- (e) Space-Wisch = Komma — abgelehnt (kollidiert mit D-19-Gewohnheit, kein Glyph).
- (f) Auto-`, ` nach Chip-Annahme — bewusst kein Teil der Runde (app-abhängig riskant), Notiz.

## 3. Calls — beantwortet (2026-12-10)

**Call (Platzierung):** Der Nutzer hat die Aufteilung selbst vorgegeben und in drei Schritten
geschärft:

1. „At-Taste bekommt nur noch ein Alt, nämlich das Komma. Das Eck-Symbol zeigt das Komma an.
   `-` und `_` sind bereits redundant auf der Taste daneben. Die Minus-Taste bleibt wie sie ist
   und bekommt das Komma als linkes Eck-Symbol."
2. „Das Minus ist einfach zu wichtig für so viele Adressen. Braucht man dauernd. Das Komma eher
   selten." — Bestätigung: der Bindestrich bleibt Voll-Taste, das Komma bekommt keinen Tap.
   Und: „Das Plus haben wir jetzt nicht berücksichtigt. Das kommt hinter `_` als drittes Alt auf
   die Minus-Taste."
3. „Nein, anders. Das Plus kommt als linkes Eck-Symbol auf At. Dann sind alle Zeichen sichtbar."
   — Zwischenstand: `@` trägt `+` links und `,` rechts, die Minus-Taste `,` links und `_` rechts;
   jede der vier Popup-Zellen ist ein sichtbarer Ecken-Glyph.
4. „Da ist jetzt etwas schief gelaufen. Das Komma ist jetzt redundant auf At und Minus. Ist irgend
   ein Zeichen entfallen, was hier vorher erreichbar war? So wie es jetzt ist, würde ich das Plus
   in die linke Ecke der Minus-Taste stecken und das Komma dafür in die rechte Ecke des At."
   — Ent-Redundanz-Korrektur: das Komma nur noch rechts auf `@`, das `+` als linke Ecke auf die
   Minus-Taste. Die Analyse-Antwort vorab: **kein Zeichen war entfallen** (alle vier vor der Runde
   erreichbaren Zeichen blieben erreichbar — `+` war sogar schneller geworden: ein Slide links
   statt zwei Slides rechts im alten `@`-Popup); die Redundanz war real, der Vorschlag hebt sie.

**Bewertung (Agent, 2026-12-10): zustimmend, zu allen vier Stufen.** Die Aufteilung ist mechanisch
sauber (§1 „Mechanik verifiziert") und semantisch sauber: die Minus-Taste besitzt die Adress-
Interpunktion (`-` Tap, `+`/`_` Ecken), die `@`-Taste die Adresse und ihren Trenner. Die Korrektur
(Stufe 4) hebt die einzige echte Schwäche der ersten Form — das Komma auf zwei Tasten — und macht
den verbleibenden Weg zum schnellstmöglichen: die `@`-Taste wird zur Einzel-Ecken-Taste der
D-634-`!`-Form, der Geradeaus-Langdruck-Release committet das Komma direkt ohne Popup. Konsequenz,
bewusst akzeptiert: das Komma hat nur noch diesen einen Weg (der eigene Satz „Das Komma eher
selten" trägt das). Der D-499-Teil-Call (`,` im `@`-Popup sei Unsinn) wird für das *Feld* bewusst
supersediert; `:` `;` bleiben überall aus der Reihe draußen. Keine offenen Restfragen.

## 4. Umsetzung

- `KeyboardLayout.kt`:
  - `EMAIL_AT_ALTERNATIVES` ist mit der Korrektur ganz entfallen (die Erstform `["+", ","]` kam nie
    über den 1.4.42-Glance hinaus); übrig bleiben `const val EMAIL_COMMA_ALT = ","`,
    `const val EMAIL_PLUS_ALT = "+"` und
    `val EMAIL_DASH_ALTERNATIVES = listOf(EMAIL_PLUS_ALT, "_")` (D-526-Straddle: linke Ecke,
    rechte Ecke).
  - `emailBottomRow()`: `charKey('@', hint = EMAIL_COMMA_ALT, …)` (Einzel-Ecke, Direkt-Commit —
    die D-634-`!`-Form) und `charKey('-', hint = "_", leftHint = EMAIL_PLUS_ALT, alternatives =
    EMAIL_DASH_ALTERNATIVES, …)`.
  - KDocs nachziehen: COMMA_ALTERNATIVES-Block (Verweis statt auf die entsorgte Liste auf die
    Ecken-Daten), emailBottomRow, neuer Datenblock für die drei Konstanten mit der
    D-499→D-645-Archäologie inkl. Ent-Redundanz-Korrektur.
- Tests (`KeyboardLayoutTest`): D-499-`@`-Test → D-645 (`@`-Einzel-Ecke `,`, keine Alternativen,
  `longPressSymbol == ","`); Bindestrich-Test → D-645 (Ecken `+`|`_`, Alternativen `["+", "_"]`,
  `isDualCornerStraddle == true`); Reihenform-/TLD-/URL-Prioritäts-Pins bleiben. Die fünf
  Geometrie-Sonden bleiben unverändert grün. Kein Gesten-Code, keine Strings, kein Setting,
  kein Tip — KeyGesture-/SwipeThreshold-Pins unberührt; RebuildGuard unberührt (keine
  Proportions-Änderung).
- `rules/version-bump.md`: ein Abschluss-Bump als eigener Commit nach grüner Vollsuite je Variante,
  vor dem Geräte-Schnell-Build.

## 5. Docs, Nummern, Commits

- Topics-Zeile D-645 ist im Einführungs-Commit (dcce3e9e) gebucht, nächste freie Nummer D-646.
- History-§ + Progress-Eintrag am Rundenende; Plan nach der Geräte-Abnahme per `git mv` nach
  `done/`, Status-Header anpassen.

## 6. Geräte-Checkliste

- E-Mail-Feld fokussieren → Reihe `!?#` · `@` · `-` · Space · `.` · ↵; `@` zeigt `,` rechts,
  die Minus-Taste zeigt `+` links und `_` rechts (alle vier Zeichen sichtbar, je genau einmal).
- Langdruck auf `@` → Komma direkt, kein Popup (Einzel-Ecken-Form); Tap tippt weiter `@`.
- Langdruck auf der Minus-Taste → Eckreihe `+ _`, Geradeaus-Release tippt `_` (wie vor D-645);
  Slide links tippt `+`; Tap tippt weiter `-`.
- Mehrere Empfänger tippen: `a@b.de` → Langdruck `@` (Geradeaus-Release Komma) → nächsten
  Vorschlag/Adresse.
- Plus-Adresse `user+tag@x.de`: `+` über Slide links auf der Minus-Taste.
- Punkt-Popup unverändert (TLD-Liste + `.net`); `!?#` → Zahl-Ebene unverändert.
- Buchstabenreihe, URL-Reihe und Symbolseiten unangetastet; Wisch-Verhalten im E-Mail-Modus
  unverändert (Seitenwechsel auf Space, kein D-632-Instant-Wisch).
- D-636-Schalter: Ecken-Glyphen aus → Wege funktionieren unverändert weiter.
- Stichprobe auf einer Nicht-Latein-Geometrie (griechisch): dieselbe E-Mail-Reihe.
