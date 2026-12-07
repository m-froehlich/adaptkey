# AdaptKey — Plan: Punkt/Komma — Alt-Popup ohne Verzögerung per Wisch

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 3 von 10, Umsetzung noch nicht begonnen. Läuft vor
`question-mark-and-page-navigation.md` — dessen URL-Diskussion kann dieses Muster als Option zitieren.**

Origin: Nutzer-Anfrage (2026-12-07): "Auf dem Punkt und dem Komma auf der Hauptseite wäre es gut, wenn es ein
Swipe ohne weitere Verzögerung das Alt-Popup aufrufen würde, also unter Umgehung/Ignorierung der Swipe-Geste
für den Page Wechsel. Auf Space haben wir auch schon eine abweichende Swipe-Geste. Das erweitern wir jetzt
auf diese beiden Tasten. Dort soll Swipe nicht die Seite wechseln, sondern eben ohne Verzögerung das Alt
Popup aufrufen. Das ermöglicht, die dort bestens bekannten Alt Belegungen extrem schnell auswählen zu können,
insbesondere bei Ausrufezeichen und Fragezeichen sehr nützlich. Die Deadzone für das alt-Popup muss hierbei
natürlich trotzdem wirken. Man könnte sogar so weit gehen, dass bei ausgeschaltetem Setting für den
Swipe-Page-Change dieses Verhalten auf allen Tasten gilt. Aber ich will auch die Komplexität nicht unnötig
hochschrauben."

---

## 0. Kurzfassung

- Neue per-key Geste: ein Wisch auf den CHAR-Tasten `.` und `,` der Buchstabenseite öffnet deren Alt-Popup
  **sofort** (keine Long-Press-Wartezeit); die Auswahl läuft über die D-614-Hysterese ("Deadzone"), der
  Release commitet die Auswahl, ein Straight-Tap bleibt unverändert.
- Der umgangene D-19-Seitenwechsel gilt nur für genau diese beiden Tasten (Präzedenz: die
  Space-Sprachwische als per-key Override in `KeyGesture.resolve`).
- Die Schwelle ist die per-key Klasse (Space-Welt, 44 dp), nicht die 110 dp-Feld-Schwelle — "ohne Verzögerung"
  heißt auch "ohne großen Weg".
- **Feature-Tip: ja** — neuer FeatureTipId, armiert beim ersten Wisch-Aufruf eines Punkt/Komma-Popups.
- Ein Nutzer-Call vorab (§2.4) zur optionalen Ausweitung; Empfehlung: nicht bauen.

## 1. Befund (Analyse 2026-12-07)

- Popups existieren: Punkt `["!", ".", "?"]` mit vor-selektierter eigener Grundtaste
  (`keyboard/KeyboardLayout.kt:60-64`, D-51-Ordnung), Komma `["/", "-", ",", ":", ";", "_"]` (`:76`, D-499).
  Beides heute reine Long-Press-Popups.
- Wisch-Lage heute: Punkt/Komma sind CHAR-Tasten ohne eigene Wisch-Regel — horizontale Wische fallen durch
  die generische D-19-Flächenregel (`keyboard/KeyGesture.kt:84`), Aufwisch an die Settings-Reihe-Regel
  (`:57-59`); beide erst nach der Feld-Schwelle (110 dp-Welt, `AdaptKeyboardView.kt:979`). Beides kontert
  das gewünschte Sofort-Popup.
- Per-key-Override-Präzedenz: SPACE links/rechts = Sprachwechsel nur auf LETTERS, unterdrückt in
  urlMode/emailMode (`KeyGesture.kt:69-77`); Space ist zudem vom D-380-Smear-Gate ausgenommen
  (`AdaptKeyboardView.kt:1825-1826`) und zeigt G-01-Chevrons (`SpaceSwipeHints`).
- Popup-Selektion: D-614-Hysterese (Default 12 dp, Slider 4-24, Rückweg halbe Schwelle) — die Wisch-Öffnung
  mündet in denselben Selektionspfad wie das Long-Press-Popup.
- Auf CHAR-Tasten gibt es keinen Repeat/`backspaceRepeated`-Konflikt; `longPressFired` ist der einzige
  Konkurrent und entfällt, weil das Popup ja per Wisch kommt.

## 2. Umsetzung

1. `KeyGesture`: neue Aktion `OPEN_ALT_POPUP` für die CHAR-Tasten `.`/`,` auf LETTERS, eingerankt vor der
   UP-Settings-Reihe-Regel (`:57-59`) und der D-19-Regel (`:84`) — genau diese beiden Tasten umgehen
   Seitenwechsel und Settings-Reihe. Symbol-/URL-/E-Mail-Flächen bleiben unverändert (dort hat der Punkt
   ohnehin TLD-/eigene Popups mit eigener Mechanik).
2. Erkennung in `AdaptKeyboardView`: für die beiden Tasten genügt der per-key Weg (Space-Klasse, benannte
   Konstante neben `spaceSwipeThresholdPx = dp(44f)`, `:980`), keine Feld-Schwelle. Wisch-Richtung beliebig
   (das Popup öffnet an der Taste, D-44-zentriert); unter der Schwelle bleibt alles wie heute (Tap-Tod-Zone).
3. Popup-Öffnung über denselben Pfad wie das Long-Press-Popup der beiden Keys, inkl. D-614-Hysterese und
   Release-Commit; die D-380-Smear-Schutz-Frage (Space-Ausnahme-Präzedenz `:1825-1826`) für die beiden
   Tasten im Chip entscheiden (Empfehlung: wie Space behandeln — die Wische sind bewusst).
4. **Nutzer-Call:** bei ausgeschaltetem Seitenwechsel-Wisch (G-03-Schalter) die Popup-Wisch auf alle
   CHAR-Tasten ausweiten? **Empfehlung: nein** — bewusst nicht bauen ("nicht unnötig hochschrauben"), nur
   als abgelehnt dokumentieren, außer der Nutzer will es ausdrücklich.
5. **Tip:** neuer `FeatureTipId` (z. B. `ALT_SWIPE`), armiert in der Wisch-Öffnungsstelle beim ersten
   Triggern; Text-Satz über alle 32 Locale-Ordner via Scratchpad-Skript (D-559-Präzedenz, byteweise
   CRLF-erhaltend). Der Kanal (`done/feature-tips.md`) deckt Store-Flag, Budget, Takeover, Reset-Button und
   Backup-Ausschluss automatisch (Präfix-Filter, `resetAll()` iteriert den Katalog); der Tip-Injektor hängt
   an der ordentlichen Pipeline, überdeckt den Popup-Moment also nie.

## 3. Tests

- `KeyGesture`-Pins: `.`/`,`-Wisch → `OPEN_ALT_POPUP` auf LETTERS; Aufwisch auf `.` schlägt die
  Settings-Reihe; Space-Regeln unverändert; Symbol-/URL-Flächen unverändert.
- FeatureTips-Tests: neuer Id einmalig armiert, Budget 2, `resetAll()` deckt ihn.
- `UiLocaleConsistencyTest` grün (neue Strings in allen 32 Locale-Ordnern). Vollsuite je Variante.
- Gerät: Wisch über Punkt → Popup sofort, `?`/`!` ohne Wartezeit wählbar; Seitenwechsel auf allen anderen
  Tasten unverändert; D-614-Hysterese spürbar; Tip erscheint genau einmal.

## 4. Docs, Nummern, Commits, Version

- Topics-Zeile D-632 im Einführungs-Commit gebucht; History § + Progress D-632 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Geste + Tip eine Runde, ein Bump).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
