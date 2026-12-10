# AdaptKey — Plan: Space-Breiten-Setting (c01_space_weight) — Zweck klären, Setting entfernen?

**Status: ABGESCHLOSSEN (2026-12-10, device-confirmed auf 1.4.41/677: "Funktioniert wunderbar.
Bitte abschließen."). Umsetzung als Reihenfolge-Chip 7 von 11: Befund gepinnt — der Slider steuerte
nie die Space-Breite in Isolation, sondern das Gewichtsverhältnis Space ↔ Komma/Punkt (L-02), das
"Rest-Platz"-Verhalten ist genau der festgezurrte Zustand; Nutzer-Call: 3.2 (Plans-Empfehlung).
Entfernung End-to-End (Slider-Zeile, 32-Locale-Strings, Such-Keywords, Store Key/DEF/Read/
Export-Order, Mapper Feld/Clamp), `KeyProportions.SPACE_WEIGHT = 3.2f` als Konstante — PR-30-
Guard-Verträglichkeit gepinnt, E-Mail fest 1.8 und URL-Reihe unberührt; kein Migrations-Konstrukt
(dokumentierter unknown-key-Fallthrough, Backup-Import-Pin), Vollsuite je Variante grün (2.384,
0 Fehler), Abschluss-Bump als eigener Commit vor dem Release-Glance-Build.**

Origin: Nutzer-Anfrage (2026-12-07): "Es gibt ein Setting für die Breite der Space-Taste. Wofür ist das? Die
Space-Taste sollte einfach immer den Rest-Platz einnehmen, der sich aus der Gesamtbreite minus die
eingestellten Buttons links und rechts davon ergibt. Können wir das Setting entfernen? Oder hat es einen
Zweck, den ich gerade nicht auf dem Schirm habe?"

---

## 0. Kurzfassung

- **Zweck (Befund):** das Setting steuert nicht die Space-Breite in Isolation, sondern das
  **Gewichtsverhältnis** Space ↔ Komma/Punkt (je 1.4) in der untersten Reihe: kleinerer Space-Wert = größere
  Komma-/Punkt-Trefferziele (L-02-Design). Der "Restplatz"-Vorschlag des Nutzers ist genau das Verhalten bei
  festgezurrtem Gewicht — die Frage ist nur, auf welchem Wert.
- **Empfehlung:** Setting entfernen, Space-Gewicht auf den Default 3.2 festzurren (heutiges Standard-Gefühl
  bleibt), Komma/Punkt bleiben 1.4. Der E-Mail-Mode hat mit 1.8 bereits einen eigenen festen Wert (unberührt);
  die URL-Reihe nutzt denselben Wert (durch die Festzurrung unberührt).
- Ablauf: kurzer Call an den Nutzer (Festzurren auf 3.2 ok — oder gewünscht er eine andere feste Aufteilung?),
  dann Entfernen End-to-End (UI, Store, Mapper, Export, Strings) — Präzedenz für radikales Entfernen: D-301.

## 1. Befund (Analyse 2026-12-07, Re-lokalisiert 2026-12-10)

- Key `c01_space_weight` (`settings/SettingsStore.kt:40`), gespeichert in Hundertsteln (`WEIGHT_SCALE = 100`,
  `:164`), Default 320 → 3.2f (`DEF_SPACE_WEIGHT`, `:167`), Read `:290`; Clamp [1.0, 6.0]
  (`settings/SettingsMapper.kt:197-201`, `:225`) → `AdaptSettings.keyProportions`; View bekommt
  `view.proportions = s.keyProportions` (`AdaptKeyService.kt:1900`).
- Verbrauch: `KeyProportions.spaceWeight` (`keyboard/KeyProportions.kt:37`, Default 3.2f) in
  `lettersBottomRow` (`keyboard/KeyboardLayout.kt:361`, Space-Key `:374`) und `urlBottomRow` (`:412`,
  Space-Key `:417`) sowie der Symbol-Seiten-Unterreihe (`keyboard/SymbolLayout.kt:276`); E-Mail fest
  `EMAIL_SPACE_WEIGHT = 1.8f` (`:135`, `:441`); Breiten berechnen sich aus den Gewichts-Summen in
  `layoutKeys` (`keyboard/AdaptKeyboardView.kt:1463`).
- UI heute: der Slider lebt nach der Settings-Aufteilung in `res/xml/settings_layout.xml:87-95`
  (das flache settings_preferences.xml existiert nicht mehr); Strings heißen heute
  `c01_space_title`/`c01_space_summary` (nicht mehr `..._weight_title/summary`) in allen 32 Locale-Ordnern;
  dazu Such-Keywords-Einträge `c01_space_weight|…` in `values/settings_search_keywords.xml` und
  `values-de/settings_search_keywords.xml` (müssen mit raus - der SettingsSearchIndex-Robo-Pin verlangt,
  dass jeder Keyword-Key indiziert ist).
- PR-30-Verträglichkeit: der `proportions`-Setter der View (`AdaptKeyboardView.kt:475-482`) trägt PR-30s
  equality guard (gleiche KeyProportions → kein `rebuildRows`). Das ist mit der Festzurrung verträglich:
  sinkt die Feld-varianz (Space konstant), können zwei Loads, die sich nur um nicht existierende
  Space-Werte unterscheiden, gar nicht mehr auseinanderfallen; jede echte Änderung (Komma, Punkt, ...)
  bleibt ungleich und löst das Rebuild wie heute aus.
- Tests, die den Key pinen: `SettingsHierarchyRoboTest` (`:44` Key-Set, `:73` Defaults),
  `SettingsMapperTest` (`:519-544` Clamp-Pins), `KeyProportionsTest` (`:66-76` L-02-Pin,
  Non-Positive-Reject), sechs Layout-Tests mit `KeyProportions(spaceWeight = 2f)`-Sonde
  (KeyboardLayout/Jcuken/Greek/Azerty/Azerbaijani/Serbian) plus `SymbolLayoutTest:332`.
- Randbefunde: D-57 (Seitenwechsel-Breiten-Retune) und D-222 (URL-Space wieder voll) sind eingearbeitet
  und bleiben unberührt. Ein gespeicherter Nutzer-Wert ≠ Default auf Bestandsgeräten fällt beim Entfernen
  still an den Default (bekannter unknown-key-Fallthrough; der Importer schreibt den Key wörtlich in die
  Prefs - `backup/BackupImporter.kt:105-125` - der neue Build liest ihn nicht mehr, und
  `exportableSettings`' dokumentierter "jeder andere gespeicherte Key"-Fallthrough
  (`settings/SettingsStore.kt:705-708`) schleift ihn als harmlosen Stray-Key im Export weiter); alter
  Backup-Export mit dem Key lädt ohne Fehler - prüfen, dokumentieren. Bewusst KEIN
  Scrub-Konstrukt nach D-556-Muster: der Wert ist wirkungslos, nicht schädlich.

## 2. Umsetzung (nach dem Call)

1. `res/xml/settings_layout.xml`: Slider-Zeile entfernen; Strings `c01_space_title/summary` aus
   allen 32 Locale-Ordnern entfernen (`UiLocaleConsistencyTest` deckt die Parität) und die
   `c01_space_weight`-Keyword-Einträge aus beiden `settings_search_keywords.xml`.
2. `SettingsStore`: Key/DEF/Read-Zeile entfernen, `EXPORT_SETTINGS_KEY_ORDER`-Eintrag entfernen;
   `SettingsMapper`: Feld/Clamp entfernen; `KeyProportions.spaceWeight` wird Konstante (3.2f) - das Feld
   entfällt (nach Store/Mapper-Entfernung existiert keine zweite Quelle mehr; Layout-Tests verifizieren),
   die Layout-Aufrufstellen lesen die Konstante.
3. Bewusst NICHT: ein Migrations-Konstrukt für gespeicherte Fremd-Werte (Fallthrough reicht, dokumentieren).
4. Tests anpassen (Mapper/KeyProportions-Pins); Vollsuite je Variante.

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-638 im Einführungs-Commit gebucht; History § + Progress D-638 (mit der Zweck-Erklärung als
  Befund — die Frage "wofür ist das?" ist damit im Buch beantwortet).
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: unterste Reihe mit dem Default-Gefühl (Space 3.2 vs. Komma/Punkt je 1.4); Settings-Seite ohne die
  Zeile; Backup-Import alter Backups ohne Fehler.
