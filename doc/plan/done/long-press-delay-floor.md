# AdaptKey — Plan: Long-Press-Verzögerung nach unten erweitern (Konfliktcheck Wisch)

**Status: ABGESCHLOSSEN (2026-12-10, device-confirmed auf 1.4.40/676: "Passt alles. Bitte abschließen.").
Umsetzung als Reihenfolge-Chip 6 von 11: Analyse-Kern §1a gepinnt — der Movement-Cancel des anstehenden
Long-Press-Timers existiert (fünf Regel-Klassen mit je eigener Distanz, `AdaptKeyboardView.kt:2059-2116`),
der Schutz des Wischs ist die Toleranz-Kette (Slop, Tasten-Grenzen, 44-dp-Klasse), nicht das Delay; keine
echte Konkurrenz. Untergrenze 150 → 80 ms (Konstante + Slider in `settings_keys.xml` + d32-Summary mit
Bereichsangabe in allen 32 Locales), Kalibrier-Profile unverändert, Vollsuite je Variante grün (2.383,
0 Fehler), Abschluss-Bump als eigener Commit vor dem Device-Glance-Build.**

Origin: Nutzer-Anfrage (2026-12-07): "Die Long-Press-Verzögerung kann man heute schon einstellen. Aber der
Minimalwert ist für extreme Schnell-Tipper immernoch nicht kurz genug. Ich will hier gerne den Wertebereich
nach unten erweitern. Dabei muss man aber beachten, dass ein zu kurzes Delay sich mit dem Swipe (Page Change)
beißen könnte. Das sollten wir sauber prüfen und danach entscheiden."

---

## 0. Kurzfassung

- Analyse zuerst: unter welcher Bedingung überlebt ein beginnender Wisch ein sehr kurzes Delay? Die
  entscheidende Größe ist die Smear-Toleranz (D-108/D-380): bricht die anstehende Long-Press-Auslösung ab,
  sobald der Finger jenseits der Toleranz bewegt ist, liegt die sichere Untergrenze bei der Zeit, in der ein
  Wisch-Anlauf diese Toleranz verlassen hat — typischerweise deutlich unter 150 ms. Der Chip muss diese
  Abbruch-Semantik im Code pinnen (Analyse-Kern).
- Danach Entscheidung mit dem Nutzer: neue Untergrenze (Empfehlung 80 ms, Slider-Schritte 10 ms) — oder
  bewusst nicht senken, falls die Analyse echte Konkurrenz zeigt.
- Kein Feature-Tip.

## 1. Befund (Analyse 2026-12-07)

- Heute: Key `d32_longpress_delay_ms` (`settings/SettingsStore.kt:67`), Default 320 ms (`:174`), Bereich
  **150–600 ms** (`settings/SettingsMapper.kt:133-136`, Clamp `:370`), Read `:279`; angewandt über
  `view.longPressDelayMs` (`AdaptKeyService.kt:1676`); View-Default 0,8 × System-Timeout
  (`keyboard/AdaptKeyboardView.kt:870`); Auslösung via `longPressHandler.postDelayed(runnable,
  longPressDelayMs)` (`:2352`). Kalibrier-Profile remappen unverändert
  (`keyboard/CalibrationProfile.kt:26`: Default 320 / Profile 500 / 220).
- Wisch-Klassifikation passiert am Release über Weg-Distanz; ein bereits gefeuertes Long-Press unterdrückt
  die Wisch-Klassifikation (`longPressFired`, `:2019`). Deshalb beißt sich ein zu kurzes Delay mit jedem
  Wisch, der an der Starttaste verweilt — der Konflikt ist real, aber vermutlich durch die
  Bewegungs-Toleranz geschützt, nicht durch das Delay selbst.
- Analyse-Kern für den Chip: die genaue Abbruch-Bedingung des anstehenden Timers bei Bewegung — gibt es
  einen Movement-Cancel, und ab wie vielen dp (D-108 In-Key-Smear, D-380-Gate `swipeDirectionIfFarEnough`,
  `:3183-3207`)? Falls es KEINEN Timer-Cancel gibt, wäre das selbst der erste Fix (Cancel bei Bewegung
  jenseits der Toleranz), und erst dann ist die Untergrenze senkbar.

## 1a. Analysen-Befund (2026-12-10, Chip-Umsetzung): die Abbruch-Semantik im heutigen Code

Re-Lokalisierung vor dem Anfassen: die Plan-Anker vom 2026-12-07 sind durch die Perf-PR-Runde (24/26/27/28/
29/30/33), D-631 und die D-632-Gerätekorrektur vom 2026-12-08 verschoben. §1's Semantik-Aussagen bleiben
gültig, die Zeilenangaben nicht mehr:

| Befund | §1 (2026-12-07) | Heute (b5e329ee, 1.4.39/675) |
|---|---|---|
| Key/Default/Read | `settings/SettingsStore.kt:67/:174` | `:69` (`KEY_LONGPRESS_DELAY`), `:191` (`DEF_LONGPRESS_DELAY = 320`), Read `:308` |
| Clamp | `settings/SettingsMapper.kt:133-136/:370` | Konstanten `:150`/`:153`, Clamp `:403` |
| Service-Verdrahtung | `AdaptKeyService.kt:1676` | `:1915` (`view.longPressDelayMs = s.longPressDelayMs`) |
| Timer | `AdaptKeyboardView.kt:2352` | `scheduleLongPress` `:2641`, `postDelayed(runnable, longPressDelayMs)` `:2702` |
| D-380-Gate | `:3183-3207` (Release-Kontext notiert) | ACTION_MOVE-Zweig `:2059-2116`; `swipeDirectionIfFarEnough` `:3553-3591` |
| Slider-XML | `res/xml/settings_preferences.xml` | `res/xml/settings_keys.xml:14-22` (`app:min` `:20`) — Settings-Split PR #23, die flache Datei ist gelöscht; §2.2's Pfadangabe ist damit überholt |

**Der Movement-Cancel existiert — der Cancel ist NICHT der erste Fix.** Der anstehende Timer wird je
ACTION_MOVE-Event bewertet (`AdaptKeyboardView.kt:2059-2116`) und nach fünf Regel-Klassen abgebrochen:

1. **Glide-Claim (D-516/G-09)**: `Decision.CLAIMED` → `cancelPendingLongPress()` (`:2006`). Die Claim-Regel
   (`glide/GlideGestureController.kt:207-231`, Konstanten `:237/:249/:255`): ≥ 2 verschiedene Buchstaben-
   tasten passiert UND Pfad > 1,5 × Ursprungstastenbreite UND ≥ 120 ms — ein Claim ist frühestens bei 120 ms
   möglich, ein echter Glide-Anlauf verlässt die Ursprungstaste aber in den ersten ~20-40 ms und trifft dort
   bereits Regel 4.
2. **D-632 Alt-Popup-Wisch** (Punkt/Komma der Buchstabenseite, nicht URL/E-Mail-Modus):
   `KeyGesture.isAltPopupSwipeKey` + `swipeDirectionIfFarEnough(...) != null` und ≠ DOWN → Cancel + sofortiges
   Popup (`:2069-2076`). Schwelle: die D-631-per-key-Klasse (`gesture/SwipeThreshold.kt:114`,
   `gesture/KeyGesture.kt:46-55`) — 44 dp (`AdaptKeyboardView.kt:1106`) × D-508-Feld-Prozent (0,8-1,6 →
   35,2-70,4 dp), Richtungsfloor `SwipeGesture.classify` mit 44 dp (`gesture/SwipeGesture.kt:28-40`) — OHNE
   zusätzliche Bedingung, die Taste verlassen zu haben.
3. **Space (D-508)**: `movedOutsideKey || movedBeyondSlop` (`:2100-2101`) — Bewegung allein (System-
   Touch-Slop `touchSlopPx` `:945`, typisch ~8 dp) cancelt; betroffen ist nur der D-401-Cursor-Control-/D-595-
   Update-Arm (Space hat kein Popup).
4. **Glide-fähige Buchstabentasten bei Glide AN (D-516/G-09-Matrix)**: `movedOutsideKey` allein cancelt
   (`:2102-2108`) — Verlassen der eigenen Tasten-Grenzen (`pressedKeyRect.contains`, `:3523-3525`), ohne
   Extra-Distanz.
5. **Alle übrigen Tasten (D-380-Regel)**: `movedOutsideKey && swipeDirectionIfFarEnough != null`
   (`:2109-2112`) — Finger aktuell außerhalb der Tasten-Grenzen UND Dominantachse ≥ der gesteigenen
   Required-Distance (per-key 44 dp × D-508-% für G-02 auf Backspace; drei Tastenbreiten × 0,85 für D-19;
   drei Tastenbreiten für die Feldgesten; 44 dp × 1,15 × D-508-% für G-01;
   `SwipeThreshold.requiredTravelPx` `:77-118`).

**Konsequenz für die Untergrenze**: Der Schutz des Wischs vor dem Popup ist die Toleranz-Kette (Slop ~8 dp →
Tasten-Grenzen → 44-dp-Klasse), nicht das Delay. Ein echter Wisch-Anlauf überschreitet die 44-dp-Klasse bei
zügigem Zopfen (~700-2000 dp/s) in ~22-63 ms und cancelt den Timer damit vor jedem plausiblen Delay ≥ 80 ms;
die Grenze liegt bei ~550 dp/s (44 dp in 80 ms) — zähere Anläufe als das können das Popup bei 80 ms noch
erwischen, bei 150 ms war der Spielraum entsprechend größer. Genau das ist §2.2's dokumentierte Absicht
(„der Schutz ist die Toleranz, nicht das Delay"), kein neues Verhalten. feuert der Timer trotz Bewegung
(so ein Fall: Verweilen unter der 44-dp-Klasse), ist `longPressFired` gesetzt (`:2658`) und die Release-
Wisch-Klassifikation gate-et aus (`:2328`); das dabei geöffnete Popup verschlingt den Stroke — Release
committet die erreichte Zelle (`:2296-2301`, D-614-Hysterese). Diese Stör-Klasse ist der akzeptierte
Trade-off des kurzen Delays.

**D-632-Querkontext (Aufgabe 3 des Chips)**: Die D-632-Gerätekorrektur (2026-12-08) gab Punkt/Komma die
exakte D-380-Smear-Hold-Protection zurück (`:2086-2099`): langsames Verwischen hält den Arm am Leben, das
Halte-Popup öffnet bei der Long-Press-Verzögerung ab ACTION_DOWN, mitten im Smear; ein Stroke über die
44-dp-Klasse öffnet sofort und cancelt den Arm selbst. Die gesenkte Untergrenze wirkt auf die
Punkt/Komma-Halte-Popups daher **identisch** wie auf die Buchstaben-Popups: bei 80 ms öffnen sie spürbar
früher — ein konsistentes Verhalten aus derselben Konstante, kein separates Verhalten, nichts anzupassen.
Der D-632-Sofort-Pfad ist delay-unabhängig und bleibt unverändert.

Kalibrier-Profile: 320/500/220 (`settings/CalibrationProfile.kt:54-56`) liegen komplett im neuen Band
80-600 und bleiben unverändert (der `CalibrationProfileTest:71`-Pin läuft weiter grün).

**Urteil: keine echte Konkurrenz** — der Cancel existiert und die Toleranz-Kette schützt den echten Wisch
struktur, nicht zeitlich. §2.2 fährt wie beschlossen fort (80 ms, Schritte 10 ms); kein X-01-Log-Beweis
nötig, der Code-Befund ist eindeutig.

## 2. Umsetzung

1. Analyse-Abschnitt hier im Plan ergänzen (Code-Befund zur Abbruch-Semantik; falls nötig ein kurzer
   Geräte-Log-Beweis über den bestehenden X-01-Kanal).
2. Falls grün: `MIN_LONGPRESS_DELAY_MS` 150 → 80; Slider-Entries/Schritte dort erweitern, wo sie heute
   liegen — `res/xml/settings_keys.xml` (§1a; §1's `settings_preferences.xml`-Pfad ist durch den
   Settings-Split PR #23 überholt); Clamp folgt der Konstante; Kalibrier-Profile unverändert;
   Summary-Text mit Bereichsangabe in allen 32 Locale-Ordnern anpassen.
3. Dokumentierte Absicht: unter ~100 ms kann ein Popup während des Wisch-Anlaufs erscheinen, wenn der
   Finger nicht über die Smear-Toleranz hinaus bewegt ist — der Schutz ist die Toleranz, nicht das Delay.
   Falls der Nutzer bei der Abnahme trotzdem Wisch-Störungen meldet: Untergrenze zurück auf 100/120 ms
   drehen (Konstante, kein zweites Setting).

## 3. Tests

- `SettingsMapperTest`: Clamp-Untergrenze 80 (und ein alter 150-Wert lädt unverändert); View-Default-Logik
  unberührt; Vollsuite je Variante.

## 4. Docs, Nummern, Commits, Version

- Topics-Zeile D-637 im Einführungs-Commit gebucht; History § + Progress D-637 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: Slider zeigt die neue Untergrenze; schnelles Tippen mit Wisch löst weiterhin keine
  Versehen-Popups aus; Umlaut-Popups kommen spürbar früher.
