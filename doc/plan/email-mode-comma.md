# AdaptKey — Plan: Komma auf der E-Mail-Tastatur

**Status: OFFEN — Vorschlag steht (2026-12-10); Nutzer-Call zur Platzierung ausstehend (§3).
Umsetzung noch nicht begonnen.**

Origin: Nutzer-Anfrage (2026-12-10): „Auf der E-Mail-Tastatur fehlt die Möglichkeit ein Komma zu
tippen. Wenn ich mehrere Adressen in ein Feld eingeben will, werden sie per Komma getrennt. Bitte
mach mir einen Vorschlag, wo es am besten unterzubringen ist."

---

## 0. Kurzfassung

- Der Befund ist real: die E-Mail-Unterste Reihe (`emailBottomRow`) hat **kein Komma** — die
  L-02-Komma-Taste der Buchstabenreihe ist dort durch `@` ersetzt, daneben liegt die Bindestrich-
  Taste (`-`, Langdruck `_`). Mehrere Empfänger in einem To-Feld (Gmail & Co trennen per Komma)
  sind damit nicht tippbar.
- Empfehlung: **das Komma übernimmt den Platz der Bindestrich-Taste** und trägt das reduzierte
  Popup `[- _]` — Tap tippt `,`, Langdruck committet `-` direkt (genau wie heute auf der Nachbar-
  Taste `@`), ein Slide rechts gibt `_`. Bindestrich und Unterstrich verlieren damit **nichts**
  (gleiche Taste, gleiche Gesten wie heute), das Komma wird zur Voll-Taste.
- Die Alternative als nacktes Komma (ohne Popup) ist die Schlicht-Variante desselben Platzes —
  `_` verläuft dann einen Slide (im `@`-Popup). Der D-633-Muster-Platz (linke Ecke der `@`-Taste,
  wie das URL-`?`) ist nur Zweitwahl: dort kostet das Komma je Empfänger einen Langdruck+Slide.
- Kein neuer String, kein Tip, kein Setting — die Taste erklärt sich sichtbar selbst (Vorbild
  D-633/D-634: „keine neuen Tips" für sichtbare Änderungen).
- **Ein Nutzer-Call** (§3): Empfehlung (a) mit Popup, oder (a2) nacktes Komma, oder (b) Ecke der
  `@`-Taste — dann bauen.

## 1. Befund (Analyse 2026-12-10)

- Die „E-Mail-Tastatur" ist wie URL nur ein Untere-Reihen-Tausch auf der Buchstabenfläche:
  `emailMode = isEmailField(info)` (`app/src/main/kotlin/de/froehlichmedia/adaptkey/AdaptKeyService.kt:2370`),
  Reihe gebaut von `KeyboardLayout.emailBottomRow()` (`app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyboardLayout.kt:436-445`):
  `!?#` (1.3) · `@` (1.4) · `-` (1.4) · Space (1.8) · `.` (1.4, TLD-Popup) · ↵ (1.3) — Reihe-Summe 8.6,
  identisch zur gewöhnlichen Reihe; der Platz für den Bindestrich ist aus der Verengerung des Space
  finanziert (3.2 → 1.8, `EMAIL_SPACE_WEIGHT`/`EMAIL_DASH_KEY_WEIGHT`, `KeyboardLayout.kt:131-135`).
- **Alle sechs Buchstaben-Geometrien teilen diese eine Reihe** (KeyboardLayout, Azerty, Greek,
  Jcuken, Serbian, Azerbaijani — jeweils `emailBottomRow`-Aufruf): eine Änderung deckt alle ab.
- Das `@`-Popup ist seit D-499 die eigenständige Adress-Liste `EMAIL_AT_ALTERNATIVES = ["-", "_", "+"]`
  (`KeyboardLayout.kt:129`): das `@` selbst fehlt, D-44 fällt auf Index 0 zurück — **Langdruck auf `@`
  committet heute bereits `-` direkt**, `_` ist der erste Slide, `+` der zweite. Der D-499-Nutzer-Satz
  („`,` `:` `;` sind in einer E-Mail-Adresse schlicht Unsinn") zielte auf die *Adresse* — die Spannung
  dieses Plans ist das *Feld*: ein To-Feld trägt viele Adressen, das Komma ist der Standard-Trenner
  dazwischen (im Autocomplete-Feld beendet es den aktuellen Empfänger).
- Gesten in diesem Modus: der D-632-Instant-Popup-Wisch ist für E-Mail **bewusst abgeschaltet**
  (`isAltPopupSwipeKey`, `app/src/main/kotlin/de/froehlichmedia/adaptkey/gesture/KeyGesture.kt:46-55` —
  `!urlMode && !emailMode`), Popups öffnen nur per Langdruck; der Space-Wisch ist der gewöhnliche
  D-19-Seitenwechsel (G-01-Sprachwechsel abgeschaltet, `KeyGesture.kt:115`).
- Tests, die die Reihe pinnen: `app/src/test/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyboardLayoutTest.kt:665-735`
  (Reihenform, `@`-Popup ohne `,`/`:`/`;`, Bindestrich-Einzelform, TLD-Popup, URL-Priorität) plus je
  eine Gleichheits-Sonde in AzertyLayoutTest:229, GreekLayoutTest:136, JcukenLayoutTest:112,
  SerbianLayoutTest:132, AzerbaijaniLayoutTest:102 — die Sonden vergleichen gegen
  `KeyboardLayout.rows(emailMode = true)` und bleiben bei einer Änderung des Shared Builders grün.
- Präzedenzen für die Platzierung: D-633 (URL-`?`: Optionen + Nutzer-Call, entschieden als linke
  Ecke der `/`-Taste mit vorderster Popup-Zelle), D-634-Nachbesserung („Und es kostet Zeit, wenn
  man an das Fragezeichen ran will" — der Nutzer bewertet Zeit-zum-Zeichen höher als
  Platzersparnis), D-499 (Nutzer holte das `/` bewusst als Redundanz zurück).

## 2. Varianten mit Bewertung

- **(a) Empfehlung: Komma übernimmt den Bindestrich-Platz, mit reduziertem Popup `[- _]`.**
  Die Taste bleibt geometrisch exakt die heutige (Gewicht 1.4, gleiche Finanzierungs-Arithmetik,
  Reihen-Summe unverändert): Tap `,`; Langdruck committet `-` direkt (Popup ohne `,`-Zelle, D-44
  fällt auf Index 0 — dasselbe Verhalten wie heute auf `@`, direkt daneben); Slide rechts `_`.
  Das `@`-Popup bleibt unverändert `[- _ +]`. **Nichts wird schlimmer, das Komma wird zur
  Voll-Taste** — und der Bindestrich behält seinen Langdruck am selben Ort wie heute (die Taste
  ist dieselbe Position), der Unterstrich seinen ersten Slide. Die Taste zeigt das D-98-Dreieck
  (freie Ecke, Sichtbarkeit des Popups — Mechanik existiert mit der hint-losen `www.`-Taste).
- (a2) Derselbe Platz, **nacktes Komma** (keine Alternativen): minimalste Änderung, aber `_`
  verliert seinen Direkt-Langdruck und liegt nur noch als Slide im `@`-Popup; der Bindestrich
  wandert als Langdruck auf `@`. Zweitwahl, falls der Nutzer keine zweite Popup-Taste in der
  Reihe will.
- (b) D-633-Muster: **Komma als linke Ecke der `@`-Taste** + erste Popup-Zelle (Reihenfolge
  `[", ", "-", "_", "+"]`, vor-selektiert bleibt `-` zentriert). Nichts verschiebt sich, der
  Bindestrich bleibt Voll-Taste — aber das Komma kostet je Empfänger Langdruck + Slide, und
  die Zelle „verbraucht" die linke Popup-Geometrie, die der Nutzer bei URL-`?` bewusst gewählt
  hat (dort ist `?` seltener als hier das Komma). Drittewahl.
- (c) Komma ins Punkt-/TLD-Popup: semantischer Mix (TLDs vs. Trennzeichen), das locale-gewachsene
  Popup wächst weiter — abgelehnt.
- (d) Space weiter verengen (1.8 → 1.2) und ein 0.6-Mini-Komma einschieben: Fehlschlag-Falle im
  wichtigsten Tastenfeld der Reihe, invertiert L-02 (Komma soll breit sein, damit *nicht* das
  Space versehentlich tippt) — abgelehnt.
- (e) Space-Wisch = Komma im E-Mail-Modus: versteckt (kein Glyph), kollidiert mit dem
  D-19-Seitenwechsel-Gewohnheits-Wisch auf der Space-Taste — abgelehnt.
- (f) Zukunftsidee, **bewusst nicht Teil dieser Runde**: nach Akzeptieren eines Kontakt-/Chip-
  Vorschlags im E-Mail-Feld automatisch `", "` anhängen — Apps verwalten ihre Trenner selbst
  (Chips), das Verhalten wäre app-abhängig riskant; nur als Notiz.

## 3. Call an den Nutzer

**Call: Variante (a) — Komma auf dem Bindestrich-Platz mit Popup `[- _]`?** Empfehlung: ja.
Alternativen: (a2) nacktes Komma ohne Popup, (b) linke Ecke der `@`-Taste (D-633-Muster), oder
eine eigene Idee. Die Reihenfolge im neuen Popup ist Teil des Calls (Empfehlung `-` vorne, weil
Langdruck dann `-` direkt committet — der häufigere der beiden Zeichen in Adressen).

## 4. Umsetzungsskizze (nach dem Call)

- `KeyboardLayout.emailBottomRow()`: `charKey('-', hint = "_", …)` → `charKey(',', alternatives = EMAIL_COMMA_ALTERNATIVES, weight = EMAIL_DASH_KEY_WEIGHT)`
  (Konstante umbenennen oder Kommentar anpassen — die Finanzierungs-Arithmetik 1.4 + 1.8 = 3.2
  bleibt exakt); KDoc der Reihe, von `EMAIL_AT_ALTERNATIVES` und des D-158-Dash-Funding-Blocks
  nachziehen; ggf. `EMAIL_COMMA_ALTERNATIVES = listOf("-", "_")` als eigene, dokumentierte Liste
  (bewusst nicht `COMMA_ALTERNATIVES` — die D-499-Entkopplung nicht rückgängig machen).
- Tests: die drei D-158-Pins in `KeyboardLayoutTest` umschreiben (Reihenform erwartet `,` an
  Position 2; neuer Pin: Popup `[- _]` ohne `,`-Zelle und ohne `@`; Bindestrich-Pin wandert in
  die `@`-Popup-Prüfung); die fünf Geometrie-Sonden bleiben unverändert grün; KeyGesture-/
  SwipeThreshold-Pins sind unberührt (kein Gestenwechsel).
- Kein Service-Code, keine Strings, kein Setting, kein Tip; `rules/version-bump.md` lesen und
  befolgen — ein implementierender Abschluss-Bump als eigener Commit nach grüner Vollsuite.

## 5. Docs, Nummern, Commits

- Topics-Zeile D-645 ist im Einführungs-Commit (dieser Plan) gebucht, nächste freie Nummer D-646.
- History-§ + Progress-Eintrag am Rundenende; Plan nach Abschluss per `git mv` nach `done/`,
  Status-Header anpassen.

## 6. Geräte-Checkliste (nach Umsetzung)

- E-Mail-Feld fokussieren → Reihe `!?#` · `@` · `,` · Space · `.` · ↵; Komma ist Voll-Taste.
- Komma-Langdruck → `-` direkt (ohne Popup-Weg); Slide rechts → `_`.
- `@`-Langdruck unverändert: `-` direkt, Slide `_`, `+`.
- Punkt-Popup unverändert (TLD-Liste + `.net`); `!?#` → Zahl-Ebene unverändert.
- Buchstabenreihe, URL-Reihe und Symbolseiten unangetastet; Sprachwechsel-/Wisch-Verhalten im
  E-Mail-Modus unverändert.
- Stichprobe auf einer Nicht-Latein-Geometrie (griechisch): dieselbe E-Mail-Reihe.
