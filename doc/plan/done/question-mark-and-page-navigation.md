# AdaptKey — Plan: Fragezeichen (URL- und Sonderzeichenseite) + Math-Seite nur noch automatisch

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-08): die Runde 1.4.32/668 vom
Nutzer geprüft — „Fast perfekt" mit einer Korrektur (das `!` selbst raus aus seinem Alt-Popup, §3-
Nachbesserung f69dfb9c), und der Nachfolge-Build 1.4.33/669 — mit der Korrektur sowie den gemergten
GitHub-PRs #23/#32 samt Test-Heap-Bump — bestätigt: „Alles perfekt. Bitte schließe den Punkt ab."
Reihenfolge-Chip 4 von 11 des Batch vom 2026-12-07. Umsetzung in drei Code-Commits (7827e418 D-634,
f73098c7 D-635 + 0ac5571d Strings, 665c3edb D-633) + Docs + Abschluss-Bump 1.4.31 -> 1.4.32 (667 -> 668)
und Follow-up-Bump 1.4.32 -> 1.4.33 (668 -> 669). Die drei Calls sind beantwortet - §2 Call 1: ? als
LINKE Ecke der /-Taste mit Popup-Zelle ? ganz vorne (Nutzer, Abweichung von der Empfehlung; das rechte
Ecksymbol bleibt das D-98-Dreieck - die View-Regel füllt jetzt jede freie rechte Ecke); §4 Call 2:
Long-Press auf !?# BLEIBT als der eine manuelle Weg auf die Math-Seite (Abweichung von der Empfehlung),
Wisch nach oben gestrichen, und der ?123-Button wird durch ABC ersetzt statt entfällt (direkter Rückweg,
Abweichung vom Plan-Text); §4 Call 3: kein Setting (Empfehlung gefolgt). Die Umsetzungs-Entscheidungen
stehen in §2/§4, die Geräte-Checkliste in §6. Läuft nach `period-comma-alt-swipe.md` und
`alt-hints-visibility.md`-Verwandtschaft ist informativ (neue Ecksymbole respektieren das D-636-Setting
automatisch).**

Origin: Nutzer-Anfrage (2026-12-07), drei Teile:

1. **D-633 — URL-Tastatur ohne "?":** "Die URL-Tastatur hat keine Möglichkeit, ein Fragezeichen einzugeben.
   Ich schlage vor, es auf die Slash-Taste links neben Space zu legen oder auf den Punkt. Lass uns darüber
   sprechen, was hier sinnvoller ist."
2. **D-634 — Sonderzeichenseite ohne "?":** "Ich schlage vor, es als Primär-Alt (rechtes Ecksymbol) auf die
   Taste des Ausrufezeichens zu legen."
3. **D-635 — Math-Seite aus der manuellen Navigation:** "Ich will diskutieren, ob vielleicht die Math-Page
   gar nicht mehr explizit angesprungen werden kann. Derzeit springt man mit swipe left auf die Math-Page
   oder mit dem '!?#' Button auf die Special Character Page und von dort über '?123' auf die Math Page. Von
   dort aus kommt man über 'ABC' zurück auf die Hauptseite. Die Math Page braucht man tatsächlich einzig, um
   in entsprechend markierten Eingabefeldern Zahlen oder Datum einzugeben. Deshalb würde ich gerne die
   Bedienung vereinfachen und den Seitenwechsel nur zwischen Haupt- und Special-Page ermöglichen. Die
   Math-Page bliebe dann genau wie die URL-Page nur automatisch ausgewählt. Bitte bewerte das mit mir.
   Evtl. ist dafür auch ein Setting gut. Ich will es aber auch nicht überkomplex machen."

---

## 0. Kurzfassung

- D-634 ist konkret und unstrittig — Umsetzung direkt mit der Runde. D-633 und D-635 sind Design-Entscheidungen
  mit klaren Optionen und Empfehlungen (§2/§4): Calls an den Nutzer, dann bauen.
- Empfehlungen vorab: D-633 → `?` als Primär-Alt auf der `/`-Taste; D-635 → ja, das vereinfacht real, und
  **kein** Setting in der ersten Runde (nur falls die Geräterunde widerspricht, als eigene Runde nachziehen).
- Tips: keine neuen für D-633/D-634 (Ecksymbole bzw. das D-636-Setting erklären sich selbst); für D-635
  prüfen, ob der D-626-Seitenwechsel-Gestentip den Zyklus benennt und seinen String angepasst werden muss
  (String-Pflege statt neuem Tip).

## 1. Befund (Analyse 2026-12-07)

- URL-"Seite" ist keine eigene Fläche: `urlMode` tauscht nur die unterste Reihe
  (`keyboard/AdaptKeyboardView.kt:599-603`; `KeyboardLayout.urlBottomRow()`, `keyboard/KeyboardLayout.kt:
  400-409`): `!?#` · `www.` · `/` (an Komma-Position — also wirklich links neben Space) · Space · `.` · ↵.
  Popups existieren dort: `www.` → Protokoll-Liste (`:97`), `/` → `URL_SLASH_ALTERNATIVES = COMMA_ALTERNATIVES`
  (`:89`), `.` → TLD-Liste (`UrlLocale.periodAlternatives`), kombinierte Taste → Zahl-Ebene.
- Sonderzeichenseite: Seite 2 der SYMBOLS-Fläche (`keyboard/SymbolLayout.catchAllRows()`, `:228-269`); kein
  `?` irgendwo auf der Seite (nur als `?123`-Button-Label). Die `!`-Taste ist erster Char von
  `CATCHALL_NUMBER_SYMBOLS` (`:112`), als nackter `charKey` ohne Alternativen — nur `(`, `)`, `/` bekommen
  Popups (`:293-300`).
- Navigation heute: D-19/D-91-Zyklus links = vorwärts: Buchstaben → Seite 2 → Seite 1 (Zahlen-/Math-Ebene,
  `keyboard/PanelNavigation.kt:107-114`); `!?#`-Taste → Seite 2 (`:77-86`); Seite-2-`?123` → Seite 1;
  kombinierte Taste Long-Press bzw. Up-Wisch → Seite 1 (`onSwitchToSymbols`, `:88-95`;
  `AdaptKeyService.kt:5083-5089`; Up-Wisch SYMBOL → Zahl-Ebene, `KeyGesture.kt:81`); Auto-Öffnung für
  PHONE/NUMBER/DATETIME-Felder → SYMBOLS mit `targetSymbolPage = 1` (`initialSurfaceFor()`,
  `AdaptKeyService.kt:10077-10083`, `:2146`).
- Die Math-Seite (`SymbolLayout.calculatorRows()`, `:158-226`) trägt Ziffern + Rechenzeichen + `sin`/`deg`/
  Währung. Alltags-Ziffern sind daneben auch auf der Buchstabenseite verfügbar: volle Zahlenreihe (D-552)
  und Wisch-hoch (D-554).
- "Nur automatisch"-Präzedenzmuster: URL/E-Mail — keine eigene Fläche, Bottom-Row-Wechsel per Feldtyp
  (`isUrlField`/`isEmailField`, `AdaptKeyService.kt:10097-10123`).

## 2. D-633 — URL-Fragezeichen (Diskussion)

Optionen mit Bewertung:

- **(a) Empfehlung: `?` als Primär-Alt auf der `/`-Taste.** `URL_SLASH_ALTERNATIVES` bekommt `?` vorne (vor
  die heutigen `/`,`-`,`:`,`;`,`_`), rechtes Ecksymbol zeigt `?`, Grundtaste `/` bleibt (Straight-Tap
  unverändert). Muster wie D-634; das D-636-Setting gate't das Symbol automatisch. Die `/`-Taste ist die
  einzige Sinn-tragende Symboltaste der Reihe mit Popup-Reserve — und `?` ist in Adressleisten vor allem
  Query-Syntax, liegt also in der Hand-Nähe der Slash-Taste.
- (b) `?` in das URL-Punkt-Popup (TLD-Liste): semantisch gemischt (TLDs vs. Satzzeichen), popup wächst;
  zweite Wahl.
- (c) D-632-Muster auf URL (Wisch über den URL-Punkt öffnet sein Popup sofort): löst `?` **nicht** (das
  Popup hält TLDs) — nur als Ergänzung denkbar, kein Ersatz.

Call 1: Option (a) ok? Und Reihenfolge im `/`-Popup: `?` ganz vorne oder nach `/` (Empfehlung: `?` vorne,
denn `/` bleibt Straight-Tap)?

## 3. D-634 — `?` auf die Ausrufezeichen-Taste der Sonderzeichenseite

- `catchAllNumberSymbolKey`/Popup-Mechanik der Nachbar-`( ) /`-Tasten übernehmen: Alternativen `["!", "?"]`,
  Grundtaste `!` bleibt vor-selektiert (Straight-Release tippt `!`), `?` als Primär-Alt = rechtes Ecksymbol;
  D-284-Uppercasing unter Shift folgt automatisch (ist für `!`/`?` eh identisch).
- Genau wie vom Nutzer vorschlagen; kein Call nötig — Umsetzung direkt mit der Runde.
- **Nachbesserung (Nutzer, 2026-12-08, Gerätezyklus auf 1.4.32/668 — „Fast perfekt"): das `!` selbst
  fliegt aus dem Alt-Popup** („Das braucht man da nicht. Und es kostet Zeit, wenn man an das Fragezeichen
  ran will.") — die Taste ist jetzt die Single-Direct-Commit-Hint-Form der Nachbarn (`/`→`\`, `-`→`_`):
  das `?` bleibt die rechte Ecke, ein Long-Press committet es direkt, ohne Popup und ohne Auswahl-Weg.
  Der obige Absatz beschreibt den überholten Zwei-Zellen-Stand.

## 4. D-635 — Math-Seite nur noch automatisch (Diskussion, Bewertung)

Bewertung: Der Vorschlag ist konsistent und räumt real Komplexität ab. Alltags-Ziffern kommen aus der
Zahlenreihe (D-552) bzw. Wisch-hoch (D-554); die Math-Seite trägt darüber hinaus nur Rechenzeichen/`sin`/
`deg`/Währung. Mit dem Auto-Öffnen für NUMBER/DATETIME/PHONE-Felder (heute schon `targetSymbolPage = 1`)
bleibt sie genau dafür erreichbar, wofür sie gebaut wurde. Das "nur automatisch"-Muster existiert mit
URL/E-Mail bereits zweimal — die Math-Seite als dritte Instanz ist konsistent, nur eben als Auto-Fläche
statt Bottom-Row.

Konsequenzen, die mit umgesetzt werden müssen:

1. D-19-Zyklus zweiteilig: Buchstaben ↔ Seite 2 (`PanelNavigation.kt:107-114`).
2. Der `?123`-Button auf Seite 2 entfällt (Ziel nicht mehr manuell erreichbar). Seite 1 behält `ABC` — der
   Rückweg aus auto-geöffneten Zahlenfeldern **muss** bleiben.
3. Die kombinierte Taste verliert ihre beiden Seite-1-Pfade (Long-Press `onSwitchToSymbols`,
   Up-Wisch `KeyGesture.kt:81`). Call 2: streichen (Empfehlung — die `!?#`-Taste ist der manuelle Weg) oder
   auf Seite 2 umzielen (Up-Wisch wäre dann Redundanz zum Tap).
4. Auto-Öffnung und Exit-Verhalten (Feldwechsel → LETTERS) bleiben exakt wie heute.
5. Pins/Tests umstellen: D-531-Kaskade, D-554/D-555-Kontexte; Onboarding-/Tip-Texte prüfen — benennt der
   D-626-Seitenwechsel-Gestentip die Math-Seite, wird sein String angepasst (kein neuer Tip).

Call 3: Setting "Math-Seite manuell erreichbar"? Empfehlung: **nein** (Nutzer: "nicht überkomplex") — hart
umstellen; nur falls die Abnahme widerspricht, als eigene Runde überlegen.

## 5. Tests (je umgesetztem Teil)

- PanelNavigation-Pins (Zyklus zweiteilig, Button-Bestand), KeyGesture-Flächenregeln, Popup-Listen-Pins
  (`URL_SLASH_ALTERNATIVES`, `!`-Alternativen), `UiLocaleConsistencyTest` für angepasste Strings; Vollsuite
  je Variante.

## 6. Docs, Nummern, Commits, Version

- Topics-Zeilen D-633/D-634/D-635 sind im Einführungs-Commit gebucht; History § + Progress je umgesetztem
  Teil am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** D-634 und die umgesetzten D-633/D-635-Teile bilden eine
  Runde mit einem gemeinsamen Abschluss-Bump als eigener Commit nach grünem Build (Zahlen aus
  `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: URL-Feld → `?` erreichbar über den neuen Weg (linke Ecke der `/`-Taste, Popup `?` links); Sonderzeichenseite `!` zeigt `?` rechts, Slide committet es; Sonderzeichenseite → `ABC` zurück zu den Buchstaben; kombinierte Taste Long-Press → Math-Seite (der gehaltene manuelle Weg); Aufwisch auf `!?#` tut nichts mehr; Zahlenfeld
  auto-öffnet die Math-Seite; Wisch wechselt nur noch Buchstaben ↔ Sonderzeichen; der Rückweg `ABC` aus der
  Math-Seite funktioniert.
