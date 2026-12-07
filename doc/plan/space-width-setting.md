# AdaptKey — Plan: Space-Breiten-Setting (c01_space_weight) — Zweck klären, Setting entfernen?

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 7 von 10; kurzer Nutzer-Call vor der Umsetzung.**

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

## 1. Befund (Analyse 2026-12-07)

- Key `c01_space_weight` (`settings/SettingsStore.kt:38`), gespeichert in Hundertsteln (`WEIGHT_SCALE = 100`,
  `:147`), Default 320 → 3.2f (`:150`), Read `:261`; Clamp [1.0, 6.0] (`settings/SettingsMapper.kt:181-184`,
  `:208`) → `AdaptSettings.keyProportions`; View bekommt `view.proportions = s.keyProportions`
  (`AdaptKeyService.kt:1661`).
- Verbrauch: `KeyProportions.spaceWeight` (`keyboard/KeyProportions.kt:37`, Default 3.2f) in
  `lettersBottomRow` (`keyboard/KeyboardLayout.kt:363`) und `urlBottomRow` (`:405`); E-Mail fest
  `EMAIL_SPACE_WEIGHT = 1.8f` (`:124`, `:429`); Breiten berechnen sich aus den Gewichts-Summen in
  `layoutKeys` (`keyboard/AdaptKeyboardView.kt:1296`).
- Randbefunde: D-57 (Seitenwechsel-Breiten-Retune) und D-222 (URL-Space wieder voll) sind eingearbeitet
  und bleiben unberührt. Ein gespeicherter Nutzer-Wert ≠ Default auf Bestandsgeräten fällt beim Entfernen
  still an den Default (bekannter unknown-key-Fallthrough); alter Backup-Export mit dem Key lädt ohne
  Fehler — prüfen, dokumentieren.

## 2. Umsetzung (nach dem Call)

1. `res/xml/settings_preferences.xml`: Slider-Zeile entfernen; Strings `c01_space_weight_title/summary` aus
   allen 32 Locale-Ordnern entfernen (`UiLocaleConsistencyTest` deckt die Parität).
2. `SettingsStore`: Key/DEF/Read-Zeile entfernen, `EXPORT_SETTINGS_KEY_ORDER`-Eintrag entfernen;
   `SettingsMapper`: Feld/Clamp entfernen; `KeyProportions.spaceWeight` wird Konstante (3.2f) — das Feld
   kann entfallen, wenn keine zweite Quelle mehr existiert (Layout-Tests verifizieren).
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
