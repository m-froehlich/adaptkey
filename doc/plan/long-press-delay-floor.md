# AdaptKey — Plan: Long-Press-Verzögerung nach unten erweitern (Konfliktcheck Wisch)

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 6 von 10, Umsetzung noch nicht begonnen. Läuft nach
`period-comma-alt-swipe.md` — mit dessen Sofort-Popup auf Punkt/Komma verliert der dringendste Popup-Weg die
Delay-Abhängigkeit ganz, was die Frage hier entschärft (aber nicht überflüssig macht: Buchstaben-Popups wie
Umlaute bleiben Delay-gebunden).**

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

## 2. Umsetzung

1. Analyse-Abschnitt hier im Plan ergänzen (Code-Befund zur Abbruch-Semantik; falls nötig ein kurzer
   Geräte-Log-Beweis über den bestehenden X-01-Kanal).
2. Falls grün: `MIN_LONGPRESS_DELAY_MS` 150 → 80; Slider-Entries/Schritte in
   `res/xml/settings_preferences.xml` erweitern; Clamp folgt der Konstante; Kalibrier-Profile unverändert;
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
