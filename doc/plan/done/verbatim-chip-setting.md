# AdaptKey — Plan: Verbatim-Chip Setting + Chip-Commit mit Leerzeichen (S-06: dokumentieren, abschaltbar, sauber annehmen)

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-03): Code + Unit-Tests
grün (2.117 je Variante), 1.4.24/versionCode 660 ohne weiteren Bump (Nutzer-Vorgabe), Titel in
allen 32 Locales auf den nackten Chip-Namen gekürzt (Nutzer-Fund: gekürzte Titelzeile); Plan
nach done/ verschoben.**

Origin: Nutzer-Anfrage (2026-12-03) — zwei Hälften in einer Runde:

1. Der S-06-Verbatim-Chip („keep as typed", in doppelten Anführungszeichen gepinnt ganz links)
   sei dem Nutzer „bis heute ein Rätsel" gewesen und koste Platz. Ein **Setting allein dokumentiert
   die Funktion**: „Wenn in den Settings steht ‚Zeige ‚wie getippt'-Vorschlag als erstes, wenn das
   Wort still korrigiert werden soll', dann lernt man schon dadurch, was es ist."
2. Der Chip-Tap **fügt kein Leerzeichen an** — „bei einer Chip-Annahme" aber gehört das dazu.
   „Das sollte doch sinnvoll und richtig sein, oder?" — Ja, mit demselben Kontext-Guard wie
   NORMAL/COMPOUND, nicht blind.

---

## 0. Kurzfassung

- **A — Setting (D-618):** neuer Boolean `SuggestionConfig.showVerbatimChip` (Default **an**,
  Key `d618_verbatim_chip`), Switch in `res/xml/settings_preferences.xml` neben
  `d353_autocorrect_aggressiveness`. Aus ⇒ `displayed()` erzeugt **nur den Verbatim-Chip nicht**;
  der Replacement-Preview-Chip bleibt gepinnt stehen (er zeigt, was der Commit ohnehin anwenden
  würde, und bleibt explizit annehmbar; D-364-Dedupe unverändert). Nutzer-Entscheid 2026-12-03:
  Replacement bleibt sichtbar, Default AN.
- **B — Chip-Annahme-Semantik (D-618):** der `Kind.VERBATIM`-Tap committed ab jetzt
  **Wort + kontextsensitivem Leerzeichen** über denselben `suggestionTrailingSpace`-Guard wie
  NORMAL/COMPOUND, plus denselben Nach-Schritten (`pendingSuggestionSpace` D-29,
  `suppressNextReclaimSpaceReset` D-123, `armShiftForNextWord`).

---

## 1. Befund (Analyse 2026-12-03)

- Spec `doc/books/AdaptKey-Spec.md:1364-1383` (S-06 + D-364): das Paar „Verbatim-Chip +
  Replacement" erscheint genau dann, wenn `PendingPreview.resolve()` einen vom Eingabetoken
  verschiedenen Preview liefert — Quellen: stiller Autocorrect/Diacritik-Ersatz (D-557 gate't den
  in Fremd-Kontext auf die Nur-Großschreibung) und die Nur-Großschreibungs-Änderung (D-111/D-112);
  D-558s Competitor-Gate zieht die Nur-Großschreibungs-Vorschau zurück, wenn ein glaubwürdiges
  kleingeschriebenes Nachbarwort existiert. Kein Pending-Unterschied ⇒ kein Chip.
- `SuggestionController.kt:172` (`pendingReplacement = pendingAutocorrect?.takeIf { it != input }`)
  und `:228-258` (`displayed()`: Verbatim-Chip + Replacement vor die stabilisierten Chips).
- Der Verbatim-Tap `AdaptKeyService.kt:8895-8908` macht `finishComposingText` +
  `declineAutocorrect` + `learnWord` + `closeHyphenChainOnTap` + `clearSuggestions` — **kein**
  Leerzeichen. NORMAL (`:8920`, `:8966`, `:8984`, `:8989-8990`) und COMPOUND (`:9004-9023`)
  committen `word + trailingSpace` mit `suggestionTrailingSpace` (`:9213-9219`: kein Space bei
  Whitespace/`-`/space-eating Interpunktion unmittelbar dahinter).
- Kein Unit-Harness für die Service-Oberfläche (D-612/D-614/D-617-Präzedenz) — Teil B wird aus
  denselben erprobten Bausteinen gebaut, Absicherung über die Controller-Tests.

---

## 2. Teil A — Setting End-to-End

1. `SuggestionConfig.kt`: Feld `showVerbatimChip: Boolean = true` (KDoc mit D-618/S-06).
2. `SettingsStore.kt`: `KEY_SHOW_VERBATIM_CHIP = "d618_verbatim_chip"` (Namensbild wie
   `"d615_layout_follows_explicit_language_switch"`), `DEF_SHOW_VERBATIM_CHIP = true`,
   Read-Zeile in `load()` (Z. ~298), Aufnahme in `EXPORT_SETTINGS_KEY_ORDER` (Z. 475-520,
   neben `KEY_MAX_SUGGESTIONS`).
3. `SettingsMapper.kt`: `RawSettings.showVerbatimChip` (Default aus `SuggestionConfig()`),
   Mapping in `toSuggestionConfig()` (Z. 222-229). `AdaptSettings` trägt es über
   `suggestionConfig` — kein eigenes Feld, keine Service-Verkabelung
   (`AdaptKeyService.kt:999/1618` ziehen `config = settings.suggestionConfig` automatisch).
4. `SuggestionController.displayed()`: um `config.showVerbatimChip` gate'te Verbatim-Zeile,
   Replacement-Chip unverändert. KDoc (Klassenkopf S-06-Bullet + `displayed()`) ergänzen.
5. `settings_preferences.xml`: `SwitchPreferenceCompat` (`android:key="d618_verbatim_chip"`,
   `defaultValue="true"`) direkt hinter den `d353_autocorrect_aggressiveness`-Block (Z. 164-168),
   XML-Kommentar mit D-618.

## 3. Teil B — Verbatim-Tap wie eine Chip-Annahme

`AdaptKeyService.kt`, `Kind.VERBATIM`-Branch:

- Vor `finishComposingText()`: `val trailingSpace = suggestionTrailingSpace(ic)` (derselbe
  Zeitpunkt wie NORMAL/COMPOUND — der Guard liest Composing+Dokument, bevor etwas ändert).
- Nach dem Finish: `if (trailingSpace.isNotEmpty()) ic.commitText(trailingSpace, 1)`.
- Danach die Chip-Annahme-Nach-Schritte: `pendingSuggestionSpace = trailingSpace.isNotEmpty()`
  (D-29: sofortiges Satzzeichen frisst unseren Space), `suppressNextReclaimSpaceReset = true`
  (D-123-Echo-Guard gegen `reclaimWordAtCaret`), `armShiftForNextWord(ic)`.
- Unverändert: `declineAutocorrect()`, `learnWord(typed)` (S-06-Lernsignal), D-617s
  `closeHyphenChainOnTap(typed, openHyphenChain)`, `clearSuggestions()`. Kein eigenes
  Undo-Fenster (wie NORMAL — nur COMPOUND armt eines, D-289s Ausnahme).

## 4. UI-Texte (alle 33 `values*`-Ordner, Anker `d353_autocorrect_aggressiveness_summary`)

- Base (EN): Title `\"As typed\" chip on silent correction`; Summary zeigt + erklärt (Tap =
  behalten mit Leerzeichen, Wort wird gelernt).
- DE (Nutzer-Wortlaut als Kern): Title `„Wie getippt“-Vorschlag bei stiller Korrektur`;
  Summary `Zeigt den „wie getippt“-Vorschlag als erstes, wenn das Wort still korrigiert werden
  soll - Antippen behält deine Eingabe (ein Leerzeichen wird angefügt) und lernt das Wort.`
- Restliche Locales im selben Rutsch (Skript/Stil je Datei respektiert; Cyrillic für ru/sr/uk;
  keine geraden Apostrophe — nur typographische).

## 5. Tests

- `SuggestionControllerTest` +3: Setting aus ⇒ kein `VERBATIM`, Replacement zuerst
  („jetzt"-Form); Setting aus ⇒ D-364-Dedupe greift weiter (Replacement dupliziert nicht als
  ordinary Chip); Setting an ⇒ Bestands-S-06-Pins unverändert grün (Bestand deckt ab).
- `SettingsMapperTest` +1: `showVerbatimChip` wird 1:1 durchgereicht (Stil der Z. 90-104).
- Vollsuite je Variante als Runden-Gate.

## 6. Docs, Nummer, Commits, Version

- Topics D-618-Zeile (dieser Plan ist die Runde; Kennung `← Plan verbatim-chip-setting.md`) im
  einführenden Commit; History §625, Progress D-618-Eintrag, Spec S-06-Addendum (Setting +
  Leerzeichen-Semantik) im Docs-Commit; Plan nach Abschluss nach `doc/plan/done/`.
- Feature-Bump als eigener Commit NACH grünem Build, aber VOR dem Release-Build
  (`rules/version-bump.md`): 1.4.23 -> 1.4.24, versionCode 659 -> 660.

## 7. Abnahme (Gerät)

1. Settings: der neue Switch steht in „Korrektur & Vorschläge", Default AN; AUS ⇒ der
   Anführungszeichen-Chip verschwindet, der Replacement-Chip bleibt, Leiste rückt normal.
2. „dakne“ tippen (MEDIUM): Chip-Paar erscheint; Verbatim-Chip antippen ⇒ Text = „dakne␣“
   (Wort wörtlich + ein Leerzeichen), kein Autocorrect, Wort gelernt; sofortiges „,“ frisst den
   Space (D-29).
3. Wort mitten in bereits getipptem Text wiederholen ⇒ Verbatim-Tap fügt **keinen** Space ein.
4. „mut“-Kontext (D-558): kein Verbatim-Chip (Bestand, unverändert); Setting AUS ändert daran
   nichts.

Abgenommen (2026-12-03, 1.4.24/660): bestätigt - „Das ist bestätigt.“; einziger Fund die zu
lange, in der Liste gekürzte Titelzeile → Titel in allen 32 Locales auf den nackten Chip-Namen
gekürzt (DE „wie getippt“-Vorschlag, Commit 13fb300f), Summaries unverändert ausführlich.
