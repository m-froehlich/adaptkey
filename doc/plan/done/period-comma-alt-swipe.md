# AdaptKey — Plan: Punkt/Komma — Alt-Popup ohne Verzögerung per Wisch

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-07): die Runde 1.4.30/666 vom
Nutzer auf dem Gerät bestätigt — "Super gut. Funktioniert genau so wie es soll."; Code + Tests grün
(2.155 je Variante, +7 Pins gegenüber dem 1.4.29-Stand). Reihenfolge-Chip 3 von 11 des Batch vom
2026-12-07. Umsetzung in zwei Code-Commits (90e96f95 Geste + Schwelle, d2bf1881 Tip + Strings) + Docs +
Abschluss-Bump 1.4.29 -> 1.4.30 (665 -> 666). Nachfassen (2026-12-08): der Slow-Smear-Longpress
korrigiert (§7, das Feld-Feedback übersteuert die §5-Punkt-4-Entscheidung), Follow-up-Bump 1.4.30 ->
1.4.31 (666 -> 667), auf 1.4.31/667 vom Gerät bestätigt — "Funktioniert perfekt. Gerne abschließen."
Die Umsetzungs-Entscheidungen stehen in §5, die Geräte-Checkliste in §6.**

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

## 5. Umsetzung dokumentiert (2026-12-07)

Die Befund-Zeilenangaben wurden vor dem Anfassen re-lokalisiert und bestätigt (Policy im Paket
`gesture`, KeyGesture.kt-Regeln :57-59/:84, AdaptKeyboardView-Schwellen bei :996-998, D-380-Gate im
ACTION_MOVE, Popup-Pfad `openPopup` inkl. D-614). §2.1-§2.3 und §2.5 sind wie geplant umgesetzt, mit
diesen dokumentierten Entscheidungen:

1. **Schwellen-Klasse: die Chip-2-Klasse wiederverwendet, kein Parallelbau** (die Chip-Vorgabe
   "prüfe, ob dein per-key Weg dieselbe neue Klasse nutzen kann" beantwortet): die D-631-44-dp-Klasse
   ist zur gemeinsamen per-key-Klasse verallgemeinert - `wordDeleteSwipeThresholdPx` heißt jetzt
   `perKeySwipeThresholdPx` (View-Konstante und `SwipeThreshold`-Parameter), und
   `SwipeThreshold.requiredTravelPx` erkennt den Alt-Popup-Wisch über dieselbe Prädikat-Funktion, die
   auch die Policy benutzt (`KeyGesture.isAltPopupSwipeKey` - Policy und Schwelle können nicht
   auseinanderlaufen; dafür hat die Schwelle `char`/`surface`/`urlMode`/`emailMode` dazu bekommen).
   LEFT/RIGHT/UP reiten die 44-dp-Welt, DOWN behält die Feld-Distanz, URL/E-Mail/Symbols bleiben in
   ihren alten Klassen.
2. **Regel-Rang (§2.1):** die OPEN_ALT_POPUP-Regel sitzt hinter der G-03-DOWN-Prüfung (der
   Abwärts-Wisch bleibt der globale Escape Hatch und wischt die Tastatur weg - genau wie überall) und
   vor der §48-UP-Regel (Aufwisch auf `.` schlägt die Settings-Reihe, Plan §3-Pin) und der D-19-Regel.
   NONE trägt nichts. Eine zweite CHAR-Ebene braucht die Policy: `resolve()` hat den `char`-Parameter
   bekommen (default null, alle alten Call-Sites kompilieren unverändert).
3. **Wer führt aus?** Die View konsumiert den OPEN_ALT_POPUP-Befund selbst (beide Wisch-Stellen) - das
   Popup ist View-Mechanik, der Service sieht die Aktion nie (sein handleSwipe-Zweig ist eine
   defensive `false` für die erschöpfende when-Form, dokumentiert). Damit öffnet das Popup
   **mitten im Stroke** (Sobald der Weg die per-key-Distanz räumt: Long-Press-Arm stirbt, Popup öffnet
   über den exakten Long-Press-Pfad inkl. D-451-Open-Haptic, der laufende Touch wird zur
   Popup-Auswahl-Ziehung, der Release commitet über D-614) - und der **Schnipp-Fall** (MOVE-Events
   haben die Linie nie mitten im Stroke geräumt) wird am Release vervollständigt: öffnen, die Zelle
   am Release-Punkt wählen, committen - was derselbe Wisch eine Spur langsamer live getrieben hätte.
   Der Arm-Erstling `OnAltSwipeListener` meldet beide Öffnungsstellen an den Service (Tip-Trigger).
4. **§2.3 D-380-Smear-Frage entschieden wie empfohlen - wie Space behandeln:** die Punkt/Komma-Wische
   sind bewusst; "ein bewegter Finger ist kein Halte-Intent" gilt jetzt auch für sie (die Taste
   verlassen ODER über den Slop hinaus bewegen cancelt den Long-Press-Arm). Ein ruhig gehaltener
   Finger öffnet das Popup weiterhin den gewöhnlichen Long-Press-Weg, und ein Stroke, der die Distanz
   räumt, hat oben schon geöffnet. Der D-380-Smear-Schutz (ein verwischter Hold öffnet weiter den
   Buchstaben-Popup) würde genau diese Wisch-Intents bekämpfen.
   **Vom Feld überholt (2026-12-08, siehe §7): die Punkt/Komma-Tasten zurück in den gewöhnlichen
   D-380-Zweig — mit der Sofort-Wisch öffnen beide Auslöser dasselbe Popup, der Smear-Schutz
   bekämpft also nichts mehr; das langsame Smieren bekommt sein Popup wieder bei der ab Tab-Down
   zählenden Long-Press-Verzögerung, mitten im Zug.**
5. **§2.4 Nutzer-Call (2026-12-07, in der Umsetzungs-Session gestellt und beantwortet):** Ausweitung
   auf alle CHAR-Tasten bei ausgeschaltetem Seitenwechsel-Wisch - **Nein, nur Punkt/Komma** (die
   Empfehlung des Plans gefolgt, bewusst nicht gebaut, hier dokumentiert).
6. **Tip (§2.5):** Id `ALT_SWIPE` (der Plan nannte `ALT_SWIPE` als Beispiel), armiert beim ersten
   Wisch-Öffnen (beide Öffnungsstellen zählen - dieselbe Geste öffnet dasselbe Popup), Arming beim
   ÖFFNEN, nie beim Commit (der Popup-Moment gehört dem Finger, der Takeover kommt mit dem nächsten
   ordentlichen Refresh - D-619-Form); in der Emoji-Suche gecaptured wie die anderen Listener.
   String in allen 32 Locale-Ordnern via `scratchpad/d632_strings.py` (byteweise CRLF-erhaltend,
   D-559/D-619-Präzedenz). Der Kanal (`feature-tips.md`) deckt Store-Flag, Budget, Takeover,
   Reset-Button und Backup-Ausschluss automatisch - der Name-only-Verweis nach der Plan-README-Regel.

## 6. Geräte-Checkliste (die Abnahme fährt der Nutzer)

- **Popup sofort:** auf der Buchstabenseite über `.` oder `,` wischen (kein Halten!) - das Popup
  öffnet sich während des Wischs, ohne Long-Press-Wartezeit.
- **Auswahl ohne Wartezeit:** in der geöffneten Reihe auf `!`/`?` (bzw. `/` `:` `;` `_` `-` beim
  Komma) ziehen und loslassen - das Zeichen committet sofort; die D-614-Totzone wirkt weiter
  (leichtes Zittern wechselt die Zelle nicht).
- **Seitenwechsel unverändert:** horizontaler Wisch über einen Buchstaben (z. B. `a`) wechselt wie
  bisher die Seite; Wisch auf Space bleibt Sprachwechsel; runterwischt blendet weiter aus.
- **D-614-Hysterese:** im geöffneten Punkt-Popup bleibt die eigene Grundtaste (`.`) vorselektiert,
  bis der Finger eine Zelle deutlich erreicht hat; zurück geht leichter als vorwärts.
- **Tip einmalig:** beim ersten Wisch-Öffnen erscheint der ✨-Chip in der Vorschlagsleiste, danach nie
  wieder (Reset auf der Feature-Übersichtsseite zeigt ihn erneut, falls gewünscht).
- Falls etwas nicht wie beschrieben wirkt: das Log (Einstellungen → Diagnose) zeigt die
  altSwipeOpen-/altSwipeCommit-/swipeGate-Zeilen - Ausschnitt mitschicken, dann entscheidet der Befund.

## 7. Nachfassen nach der Geräteabnahme (2026-12-08): der Slow-Smear-Longpress

Geräte-Feedback einen Tag nach der Abnahme: die Sofort-Wisch funktioniert wunderbar, ABER ein langsames
Smieren (Richtung Backspace, evtl. auch Enter) verzögert das Popup "ewig - scheinbar bis ich still halte
und dann erst nach der Longpress Verzögerung"; "Ich laufe oft da rein." Befund: die §5-Punkt-4-Entscheidung
(wie Space behandeln) ließ das D-380-Gate den Long-Press-Arm beim ersten sub-Distance-Movement töten - das
Popup kam dann erst, wenn der Stroke die 44-dp-per-key-Distanz räumte. Für ein kurzes langsames Smieren
(die Nachbar-Taste liegt innerhalb einer Tastenbreite, schon der Richtungs-Floor des Classify-Schritts
liegt bei 44 dp) heißt das: sehr spät oder nie. Genau das Verhalten, das der Nutzer mit "der Longpress
sollte auch in so einer Situation ab dem Tab Down zählen" beschreibt, war das alte D-380-Verhalten: der
Arm überlebt das Smieren, das Popup öffnet bei der ab ACTION_DOWN zählenden Long-Press-Verzögerung,
mitten im Zug, und der Zug läuft als Popup-Auswahl-Ziehung weiter.

Fix (35ebffe8): die Punkt/Komma-Tasten verlassen die Space-Seite des Gates und nehmen wieder den
gewöhnlichen D-380-else-Zweig - die Begründung des ursprünglichen Calls entfällt dabei konstruktiv: mit
der Sofort-Wisch öffnen BEIDE Auslöser dasselbe Popup, der Smear-Schutz bekämpft also nichts mehr. Der
Regel-Satz nach dem Fix: das Punkt/Komma-Popup öffnet, was zuerst kommt - die per-key-Wisch-Distanz
(instant, mitten im Stroke, der Alt-Block läuft vor dem Gate und returned, die Distanz-Prüfung des Gates
sieht diese Strokes nie) oder die ab Tab-Down zählende Long-Press-Verzögerung (langsames Smieren /
Stillhalten). Unverändert: die Sofort-Wisch selbst, der normale Stillhalt-Long-Press, und für die beiden
Tasten feuert die Gate-Distanz-Prüfung jetzt nur noch bei einem Abwärts-Stroke, der die Taste verlässt und
die Ausblend-Distanz räumt (G-03 bleibt prompt). View-Glue only - keine Pure-Layer-Änderung, nichts zu
pinnen (der etablierte kein-View-Harness-Präzedenz); Suite grün je Variante (2.155, 0 Fehler, unverändert).
Follow-up-Bump 1.4.30 -> 1.4.31 (666 -> 667) als eigener Commit; Geräterunde auf 1.4.31/667.
Gerätezyklus (2026-12-08, 1.4.31/667): "Funktioniert perfekt. Gerne abschließen." - der Repro ist
behoben (das Popup kommt ab dem Aufsetzen, mitten im langsamen Smieren), die Sofort-Wisch bleibt
instant, der Stillhalt-Long-Press und die Umgebung (Seitenwechsel, Sprachwechsel, Ausblenden)
unverändert. Das Thema ist damit geschlossen.
