# AdaptKey — Plan: Alt-Hinweise versteckbar (Ecksymbole) — neues Setting

**Status: ABGESCHLOSSEN (2026-12-08, device-confirmed auf 1.4.34/670: "Perfekt. Bitte abschließen.").
Umsetzung als MERGE-FIRST-Runde: der Nutzer-PR 25 rezensiert, in den weitergelaufenen main gemergt und
gegen den Plan geschlossen (§5-Addendum); der Gerätezyklus bestätigte die Funktion mit dem einen
kosmetischen Fund (Titel-Kürzung, D-618-Muster), der Nachfolge-Build schloss ab. Fachlich unabhängig; das
im Fragezeichen-Plan (`question-mark-and-page-navigation.md`) neue `?`-Ecksymbol respektiert dieses
Setting automatisch.**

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

---

## 5. Addendum: Merge-First-Umsetzung über den Nutzer-PR 25 (2026-12-08)

Die Runde lief als MERGE-FIRST-Chip: der Nutzer hatte den Plan eigenständig als offenen GitHub-PR 25
umgesetzt (3 Commits auf Basis des D-632-Stands `2a003c92` - vor D-633/634/635 und vor den Settings-PRs
#23/#32). Der PR wurde vor dem Merge kritisch rezensiert und dann in den weitergelaufenen main gemergt
(e76d90c2, Rezensionsvermerk im Merge-Commit); die Lücken-Schließung folgte als eigener Commit.

**Was der PR brachte (Rezensionsbefund, Substanz korrekt):** beide Ecken-Zeichnungen hinter einem einzigen
Draw-Gate - neues Policy-Objekt `KeyCornerHints.visible(keyCode, showAltHints)`, der alte
SYMBOL-Suppress geht als `keyCode != KeyCode.SYMBOL` in die Policy ein; Default AN an allen vier Stellen
(`AdaptSettings`/`RawSettings`/XML-`defaultValue`/`SettingsStore.DEF_…`); reine Anzeige-Gate - `key.hint`,
`key.leftHint`, `key.alternatives` unberührt (Robolectric-Draw-Test pinnt die Long-Press-Daten und
zeichnet alle drei Flächen mit/ohne Gate), D-614-Hysterese, Popups, Long-Press und Wisch unberührt;
Key in `EXPORT_SETTINGS_KEY_ORDER` (Backup); Strings Title/Summary in allen 32 Locale-Ordnern;
Tests (Policy-Unit, Draw-Pin, Mapper-Passthrough, Store-Load).

**Was wir ergänzen/ausrichten mussten (Lücken + Abweichungen zum Plan, mit Warum):**

- **Settings-Key (Plan §2.3):** der PR nutzte `show_key_hints` - das Namensschema `dNNN_<snake>` verlangt
  `d636_alt_hints_visible`. Umbenannt (Store-Key + Konstanten `KEY_/DEF_ALT_HINTS_VISIBLE`). Umstellung
  ohne Migration: kein Release-/Bump-Stand enthielt den PR (die Gerätezyklen 1.4.32/668 und 1.4.33/669
  kamen aus dem main), ein etwaiger lokaler PR-Sideload hätte im Worst Case nur den einmaligen Reset auf
  Default AN zur Folge. Die Kotlin-Bezeichner zogen in eine Familie nach: `showAltHints` auf
  View/Config/Policy gemäß Plan §2.1, String-Namen `d636_alt_hints_title/summary` nach dem `dNNN_`-Muster
  der jüngeren Features (Werte/Texte des PR unverändert übernommen).
- **Settings-XML (Plan §2.4):** der PR zielte auf die alte flache `settings_preferences.xml`, die es seit
  PR #23 nicht mehr gibt (modify/delete-Konflikt im Merge; die flache Datei bleibt gelöscht). Der Schalter
  steht jetzt in `settings_layout.xml` direkt hinter dem D-555-Emoji-Schalter - die PR-eigene
  Relative-Position, dort wo die Sichtbarkeits-Switches leben. Die Settings-Suche (#32) indiziert den
  neuen Schalter automatisch aus der Screen-XML; Stichwort-Zeilen (EN + DE) nachgetragen.
- **D-98-Dreieck (bewusste Abweichung, GEHALTEN):** der Plan empfiehlt (§0), das Dreieck auch bei AUS
  sichtbar zu lassen (Funktionsindikator). Der PR versteckt es mit - der Draw-Test pinnt: bei AUS gar
  keine Ecke, auch kein "◢". Das ist nicht falsch, sondern die kohärente Entscheidung des eigenen
  Nutzer-PRs ("Aus: aufgeräumtere Tasten") - dokumentiert und gehalten statt umgebaut. Falls die
  Geräteabnahme den verlorenen Hinweis bemängelt: derselbe Schalter, eine Policy-/View-Zeile (der
  Triangle-Zweig aus dem Gate herausgenommen).
- **DE-Wortlaut (Plan §2.5):** der PR-Text ("Langdruck-Zeichen auf Tasten anzeigen" / "Die per Langdruck
  erreichbaren Alternativzeichen in den Tastenecken anzeigen. Aus: aufgeräumtere Tasten; Langdruck
  funktioniert weiterhin.") weicht vom Plan-Beispiel ab, deckt denselben Inhalt ab (Titel, Versteck-Wirkung,
  Funktion bleibt) - gehalten.

**Merge-Vermerk:** der Auto-Merge von `AdaptKeyboardView.kt` traf die richtige Semantik - das PR-Gate
ersetzte die alte `suppressHint`-Zeile, während main's D-633-erweiterte Dreiecks-Regel (die rechte freie
Ecke füllt auch bei belegter linker, URL-`/`-Taste) samt Kommentar im Gate-Block überlebte. Der
Robolectric-Draw-Test läuft auf dem zusammengeführten Stand und deckt über die drei Flächen auch die
D-633-`?`-Ecke und die D-634-`?`-Ecke ab (beide verschwinden bei AUS mit; Long-Press bleibt).

**Nachtrag Gerätezyklus (2026-12-08, 1.4.34/670):** "Das hat perfekt funktioniert. Nur die Beschriftung
(zumindest die Deutsche) ist noch zu lang und wird abgeschnitten. Bitte kürzen." - die Funktion selbst
bestätigt; kosmetischer Fund nach dem D-618-Muster: alle 32 Locale-Titel auf den nackten Feature-Namen
gekürzt (DE "Langdruck-Zeichen", EN "Long-press symbols", jede Sprache behält ihre eigene
Substantiv-Phrase; Summaries bleiben ausführlich), string-text only ohne extra Bump (Sektions-Commit der
offenen Runde per `rules/version-bump.md`), das Nachfolge-APK liest weiter 1.4.34/670. Das Thema bleibt
offen bis zur Bestätigung des Nachfolge-Builds.

Umsetzungsstand: IMPLEMENTIERT, Geräte-Abnahme ausstehend - der PR lief nie in einem Geräte-Build, der
nächste Device-Glance-Build ist der erste. Geräteläufe nach §6.
