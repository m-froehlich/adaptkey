# AdaptKey — Plan: Alt-Hinweise versteckbar (Ecksymbole) — neues Setting

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 5 von 10, Umsetzung noch nicht begonnen.
Fachlich unabhängig; das im Fragezeichen-Plan (`question-mark-and-page-navigation.md`) neue `?`-Ecksymbol
respektiert dieses Setting automatisch.**

Origin: Nutzer-Anfrage (2026-12-07): "Es soll ein neues Setting geben, um die eingeblendeten Alt-Belegungen
(rechtes und linkes Ecksymbol) zu verstecken. Selbstverständlich ist die Funktion davon unbeeinflusst.
Default: anzeigen."

---

## 0. Kurzfassung

- Neuer Boolean, Default **AN** (anzeigen): zeichnet bei AUS die Ecksymbol-Hinweise beider Seiten nicht mehr.
  Popups, Long-Press, D-614-Hysterese, Wisch-Funktionen — alles unberührt. Reine Anzeige-Gate in der View,
  genau die Stelle, die das Datenmodell ohnehin von der Zeichnung trennt.
- Ein bewusster Nutzer-Call: das D-98-"mehr Alternativen"-Dreieck ist kein Belegungs-Symbol, sondern ein
  Funktionsindikator. **Empfehlung: bleibt auch bei AUS sichtbar** (sonst verliert der Nutzer den Hinweis
  auf verdeckte weitere Alternativen ganz). Wenn der Nutzer es anders will: derselbe Schalter, eine Zeile
  mehr.
- Kein Feature-Tip (der Switch dokumentiert sich selbst — D-618-Präzedenz-Denke).

## 1. Befund (Analyse 2026-12-07)

- Ecken-Zeichnung: rechts `keyboard/AdaptKeyboardView.kt:1459` (`rect.right - dp(6f)`, `rect.top + dp(14f)`),
  links `:1481` (`rect.left + dp(6f)`); D-98-Dreieck eck-bewusst, füllt nur freie Slots (`:1469-1476`);
  Shift-Uppercasing je Eck über `cornerHintDisplayTextFor` (`:1601-1606`).
- Einziger heutiger Gate: `suppressHint` für `KeyCode.SYMBOL`-Tasten (`:1455-1457`). Kein Setting für die
  Hinweis-Sichtbarkeit (`settings/SettingsStore.kt:37-144` hat keinen; Kommentar ":37 must match
  res/xml/settings_preferences.xml").
- Die Glyphen sind immer im Datenmodell vorhanden (`keyboard/KeyboardLayout.kt:14-15`: "only the drawing is
  gated by the view") — das Setting gehört genau an diese Zeichnungs-Gate, nicht in die Layout-Daten.

## 2. Umsetzung (Präzedenz: `done/verbatim-chip-setting.md` §2)

1. View-Setting (Feld `showAltHints = true` auf der View/Config-Klasse) + Service-Verkabelung nach dem
   Muster der bestehenden View-Settings (`view.proportions`, `view.longPressDelayMs`).
2. Gate an beiden Ecken-Zeichnungen (`:1459`, `:1481`); das D-98-Dreieck bleibt laut Empfehlung unberührt;
   `cornerHintDisplayTextFor` bleibt (Datenpfad, D-284-Uppercasing unberührt).
3. `SettingsStore`: Key `d636_alt_hints_visible` (Namensschema `<id>_<snake>`), `DEF_… = true`, Load-Zeile,
   Aufnahme in `EXPORT_SETTINGS_KEY_ORDER` (Backup).
4. `SettingsMapper`/`RawSettings`-Passthrough; `res/xml/settings_preferences.xml`: `SwitchPreferenceCompat`
  in der passenden Tastatur-Kategorie, XML-Kommentar mit D-636.
5. Strings Title/Summary in allen 32 Locale-Ordnern (`UiLocaleConsistencyTest` grün); DE-Wortlaut des
   Nutzers als Kern — z. B. Title "Alt-Belegungen anzeigen", Summary "Versteckt die eingeblendeten
   Alternativen an den Tastenecken (rechtes und linkes Symbol). Die Funktion bleibt unverändert -
   Langdruck und Wisch arbeiten wie gewohnt."

## 3. Tests

- View-Level-Pin: Gate AUS zeichnet keine Eck-Glyphen, AN unverändert (Robolectric/Unit je nach
  Testbarkeit der Draw-Pfade — sonst Flag-Pin am View-Zustand).
- `SettingsMapperTest`-Passthrough; Vollsuite je Variante.

## 4. Docs, Nummern, Commits, Version

- Topics-Zeile D-636 im Einführungs-Commit gebucht; History § + Progress D-636 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: AUS → keine Ecksymbole, Long-Press/D-614/Wisch-Popups unverändert; AN → wie heute; Backup
  exportiert/importiert den Schalter.
