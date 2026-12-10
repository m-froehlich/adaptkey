# D-636 scratch drafts (apply after suite): plan addendum + History/Progress entries

## Plan addendum (appended to alt-hints-visibility.md)

---

## 5. Addendum: Merge-First-Umsetzung über den Nutzer-PR 25 (2026-12-08)

Die Runde lief als MERGE-FIRST-Chip: der Nutzer hatte den Plan eigenständig als offenen GitHub-PR 25
umgesetzt (3 Commits auf Basis des D-632-Stands `2a003c92` - vor D-633/634/635 und vor den Settings-PRs
#23/#32). Der PR wurde vor dem Merge kritisch rezensiert und dann in den weitergelaufenen main gemergt
(Merge-Commit mit Rezensionsvermerk); die Lücken-Schließung folgte als eigener Commit.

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

Umsetzungsstand: IMPLEMENTIERT, Geräte-Abnahme ausstehend - der PR lief nie in einem Geräte-Build, der
nächste Device-Glance-Build ist der erste. Geräteläufe nach §6.
