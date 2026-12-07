# AdaptKey — Plan: Backspace-Wortlösch-Wisch (G-02) wirkt nicht — analysieren und beheben

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-07): die Runde 1.4.29/665 vom
Nutzer auf dem Gerät bestätigt — "Das funktioniert ganz wunderbar. Das können wir abschließen."; Code +
Tests grün (2.148 je Variante, +6 Pins). Reihenfolge-Chip 2 von 10 des Batch vom 2026-12-07. Befund am
2026-12-07 gegen den Code re-verifiziert (das §1-Addendum): der Schwellen-Killer bestätigt, der
Repeat-Verdacht überholt — die Release-Suppression war seit v1.0.93 strukturell tot (jedes Hold-Release
feuerte ein Extra-Einzellöschen) und wurde über `backspaceHoldFired` restauriert; D-340/D-380 bleiben
wörtlich.**

Origin: Nutzer-Anfrage (2026-12-07): "Es gibt bereits eine Funktion, dass Swipe left auf Backspace das ganze
letzte Wort löschen soll. Das funktioniert nicht. Wir müssen das analysieren und beheben."
(G-02, in der Gesten-Familie als f10 beworben — D-625/D-626.)

---

## 0. Kurzfassung

- Die Geste ist policy-seitig korrekt verdrahtet; die Runde muss den realen Killer unter den Guard-Bedingungen
  finden. Zwei Hauptverdächtige: (a) die riesige Feld-Wisch-Schwelle (≥ 110 dp / 3 Tastenbreiten), die auf
  der untersten Reihe kaum erreichbar ist, und (b) die D-07-Beschleunigungs-Wiederholung, die jeden Wisch
  tötet, der die Taste länger als die Long-Press-Verzögerung berührt (`backspaceRepeated` unterdrückt die
  Wisch-Klassifikation beim Release).
- Vorgehen: Diagnose-Zeilen am Release-Pfad (X-01-Stil, geschützt) → Geräte-Log des Nutzers → Fix je Befund
  → erst danach ist das Versprechen des GESTURE_WORD_DELETE-Tips ehrlich einlösbar.
- **Kein neuer Feature-Tip:** der Wortlösch-Tip existiert bereits (D-626-Gesten-Queue, f10) — diese Runde
  macht ihn funktionierend.

## 1. Befund (Analyse 2026-12-07)

### Re-Verifikation und Umsetzung (Chip 2, 2026-12-07)

Re-lokalisiert, bevor etwas angefasst wurde: die Policy liegt in `app/src/main/kotlin/de/froehlichmedia/adaptkey/gesture/KeyGesture.kt`
(Paket `gesture`, nicht `keyboard`), und der Repeat armt nach `BackspaceRepeat.INITIAL_DELAY_MS` = 400 ms
(nutzerkonfigurierbar 200-800 ms) — nicht nach der Long-Press-Verzögerung. Beide Hauptverdächtigen bestätigt;
die Nachverfolgung zu Verdacht 2 überholte den Plan: die im §2.3 angenommene Release-Suppression
(`backspaceRepeated` am Release-Gate) ist seit v1.0.93 strukturell tot — `cancelBackspaceRepeat()`
(D-414-followup, 6deca473) resettet das Flag am Anfang jedes ACTION_UP, bevor das Gate es liest. Folge:
jedes Hold-Release feuerte ein Extra-Einzellöschen (D-07-Bruch), und die §2.3-"Freigabe" hatte nichts zum
Freigeben. Fix-Reihenfolge je §2, vier Commits: X-01-Instrumentierung (eigener Commit, kein Verhalten);
§2.2 Schwellen-Klasse (pure `gesture/SwipeThreshold`, Wortlösch-Wisch in die 44-dp-Welt neben
`spaceSwipeThresholdPx`, breitenunabhängig, D-508-skaliert, +6 Pins; Beispielmaß 93,5 px → 44 px auf einer
360-px-Tastatur); D-07-Suppression über `backspaceHoldFired` restauriert (überlebt den Cancel-Reset bewusst,
Reset nur in beginPress; D-539-Stranded-Drop mitrestauriert); §2.3 Stroke-Cancel am MOVE-Gate (nach dem
ersten Tick nur noch eine Bewegung, die die Taste verlässt UND die Wisch-Distanz räumt — die D-380-Leiste;
D-340s Slide-off bleibt wörtlich erhalten). Vollsuite je Commit grün (2.148 je Variante, +6).

- Policy: `KeyCode.DELETE` + `SwipeDirection.LEFT` → `GestureAction.DELETE_WORD`
  (`app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyGesture.kt:63`); RIGHT bewusst NONE.
- Erkennung: AdaptKeyboardView ACTION_UP (`keyboard/AdaptKeyboardView.kt:2019-2027`) verlangt
  `ownsRelease && !longPressFired && !backspaceRepeated && continuousMotion`, dann `resolveSwipe`
  (`:3217-3239`) → `swipeDirectionIfFarEnough` (`:3183-3207`) verlangt LEFT-Weg ≥
  `max(fieldSwipeThresholdPx = 110 dp, 3 Tastenbreiten) × fieldSwipeScale` (`:979`, `:3194`).
- Ausführung: `AdaptKeyService.handleSwipe` (`AdaptKeyService.kt:5044-5052`) → `deleteWord(ic)`
  (`:5343-5361`, `WordBoundary.wordDeleteLength` — trailing Whitespace + letzte Nicht-Whitespace-Run).
- Hauptverdächtige, in dieser Reihenfolge zu prüfen:
  1. **Schwelle:** 110 dp horizontaler Weg auf der Unterreiste heißt: der Finger muss über die halbe
     Tastatur. Zum Vergleich: die Space-Wisch-Schwelle liegt bei 44 dp (`:980`). Eine per-key Geste an einer
     Feld-Schwelle zu messen ist design-fehlerverdächtig.
  2. **D-07-Interaktion:** der beschleunigende Halt startet nach der Long-Press-Verzögerung (Default
     320 ms); ab dem ersten Repeat-Tick unterdrückt `backspaceRepeated` die Wisch-Klassifikation (`:2019`)
     — wer beim Nach-links-Ziehen auch nur kurz verweilt, verliert die Geste. Move-beyond-Slop bricht den
     Repeat nur VOR dem ersten Tick ab (`:1842-1844`).
  3. Nebenkandidaten: `continuousMotion` (Touch-Slop), D-495/D-528 Multi-Touch-Parking ("parked presses
     never swipe", `:1848-1859`), `longPressFired`, Service-seitig `currentInputConnection == null`
     (`:5045`).

## 2. Umsetzung (je Befund; Reihenfolge = Verdacht)

1. **Diagnose zuerst:** am Release-Entscheid gepunktete X-01-Zeilen (Weg, effektive Schwelle, Flags) —
   Muster der bestehenden Feld-Debug-Runden (D-534/D-150-Stil); der Nutzer zieht einen Wisch-Log auf dem
   Gerät. Eigener Commit, kein Verhalten.
2. **Schwellen-Korrektur (erwarteter Fix):** für `DELETE` eine per-key Schwelle-Klasse wie bei Space
   (44 dp-Welt oder ~0,6 Tastenbreite, benannte Konstante neben `spaceSwipeThresholdPx`), statt der
   Feld-Schwelle. D-380-Smear-Schutz und Touch-Slop bleiben, damit ein verhuschter Backspace-Tap nicht zum
   Wortlöscher wird.
3. **Repeat-Verträglichkeit:** eine genuin gerichtete Bewegung jenseits der Smear-Toleranz beendet den
   D-07-Repeat und gibt die Wisch-Klassifikation frei. Halten-ohne-Bewegung bleibt beschleunigtes
   Einzel-Löschen — beides koexistiert.
4. Rechte-Wisch bleibt NONE; D-248 (Verlernen durch Backspace-Rückkehr) unberührt; G-02 bleibt auch im
   URL/E-Mail-Mode erlaubt (anders als die Space-Sprachwische, `KeyGesture.kt:69-77` — bewusst so lassen).

## 3. Tests

- Reine Logik wo möglich: `KeyGesture`-Pins für die neue Schwellen-Klasse; `WordBoundary` unverändert grün.
- Service-Oberfläche ohne Harness (etablierter Präzedenz) — die Geräterunde mit dem Diagnose-Log ist die
  Abnahme. Vollsuite je Variante grün.

## 4. Docs, Nummern, Commits, Version

- Topics-Zeile D-631 im Einführungs-Commit gebucht; History § + Progress D-631 in der Docs-Runde.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Gerät: Diagnose-Log-Runde zuerst (Nutzer), Fix, dann Abnahme: Wisch links auf Backspace löscht das letzte
  Wort inkl. Zwischenraum; Einzel-Halten löscht weiter beschleunigend; Wisch rechts macht nichts; der
  GESTURE_WORD_DELETE-Tip aus der D-626-Queue beschreibt ab jetzt ein funktionierendes Feature.
