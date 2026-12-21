# AdaptKey — Plan: KASROZ als Glide-only-Experimental-Layout (Community-PR-Spezifikation)

**Status: DEFERRED — bewusst auf Halde, kein Arbeitsauftrag (Nutzer-Entscheid 2026-12-21).** Dieses
Dokument wird nicht umgesetzt. Es dient ausschließlich als Akzeptanz-Spezifikation, falls je ein Community-PR
kommt, und als Entscheidungsaufschrieb zum Issue. Auslöser: Issue #17 („Feature Request - Swipe
Typing", jacklollz2) — Nebenbitte „KASROZ-Layout implementieren". Hauptwunsch Glide-Typing ist
umgesetzt (D-516 (Glide Typing (Core)), D-517 (Glide R2 (First Full Release)), released in v1.3.18);
der Melder hat seit dem 2026-11-03 nicht mehr reagiert und 1.3.18 nicht getestet. Entscheidung im
Issue: freundlich abgelehnt mit Verweis auf FUTO Keyboard. Wiedervorlage nur, wenn (a) der Melder
1.3.18 testet und aktiv bleibt, (b) ein glaubhafter PR-Autor aufsteht oder (c) mehrere Nutzer
unabhängig nachfragen.

---

## 1. Entscheidungskontext (warum deferred und nicht umgesetzt)

- **KASROZ ist englisch-optimiert, nicht neutral.** FUTO hat das Layout gegen ~160k Wörter des
  *englischen* Lexikons mit englischen Frequenzen optimiert (Blog, „Optimizing a Layout"). Nur-englisch-
  Zielgruppe; für Deutsch und die übrigen AdaptKey-Sprachen unbelegt (FUTO-Anekdoten: bilinguale
  Setups „works fine", slawische Diakritika fehlen komplett — FUTO-Issues #2229/#2313).
- **Andere Tastatur-Gestalt, kein Toggle.** Fünf Reihen statt drei Buchstabenreihen, keine Zahlenreihe,
  Buchstaben (w v x j) in der Unterreihe, zwei Space-Tasten. Ein treuer Port ist ein Redesign
  (Höhen-/Pitch-Budget, Extra-Row), kein Settings-Switch. Der Nutzer kann es nicht selbst validieren
  (nutzt kein Glide — dieselbe Begründung wie bei D-516 ursprünglich).
- **Der Wechsel zu FUTO kostet fast nichts.** Unter Android ist der IME-Wechsel über den
  System-Wechsel-Button etwa so billig wie der Sprachwechsel in AdaptKey. „FUTO für KASROZ-Wisch-Sessions,
  AdaptKey für alles Adaptive" ist die bessere Nutzerantwort als ein halbvalidierter KASROZ-Port.

## 2. Faktengrundlage Layout

Quelle: FUTO-Blog (https://futo.tech/blog/swipe-keyboard, 2026-06-23) und die offizielle Definition
unter Apache-2.0: `futo-org/futo-keyboard-layouts`, `Default/kasroz.yaml`. Name = Home-Row.

| Reihe | Tasten |
|---|---|
| 1 | [Shift] ! g d n m ? [Entf] |
| 2 | [Aktion] k a s r o z |
| 3 | [Space] h e t i u f [Space] — zwei Space-Tasten (Cursor links/rechts) |
| 4 | y c l p b q |
| 5 | [Symbole] [Komma] w v x j [Punkt] [Enter] |

Merkmale: Zahlenreihe fest deaktiviert (FUTO `AlwaysDisabled`), keine Diakritika-Tasten,
`mirrorInOneHanded: true`, Symbol-Ebenen von ClearFlow geerbt.

## 3. Scope: glide-only, abhängige Option

- Abhängige Boolesche Option direkt unter dem Glide-Schalter (`d516_glide_typing` in
  `settings/SettingsStore.kt`): wirksam **nur solange Glide aktiv** ist; Glide aus → Option wirkungslos.
  Tap-Typing bleibt vollständig beim sprachgetriebenen Layout (keine Berührung mit D-615
  (Explicit-Switch Layout Follow) oder der Sprache→Layout-Zuordnung in `keyboard/LayoutRegistry.kt` —
  der Override greift nur im Render-/Glide-Pfad).
- Zahlenreihe in diesem Modus erzwungen aus (konsistent mit FUTOs Design).
- Bezeichnung als experimentell, swipe-only, englisch-tuned (Settings-Label und Doku).

## 4. Lern-Isolation (Pflicht — zwei Sperren, nicht eine)

Der Offset-Store ist zeichenbasiert (`Key.id = "c:<char>"`, `keyboard/Key.kt`) und nicht pro Layout
gekeyt; ohne Isolation kontaminieren QWERTY-gelernte Offsets die KASROZ-Geometrie und umgekehrt.

- **Schreiben sperren:** `offsetModel.record()` (T-03-Lernpfad in `keyboard/AdaptKeyboardView.kt` —
  Tastendruck-Pfad, nicht Stroke-Pfad) im KASROZ-Modus auslassen; Muster existiert in D-474
  (Touch-Zone Learning Freezable). `learnWord()` bei Glide-Commits auslassen: `glide/GlideCommitPolicy.kt`
  liefert `Decision.learn` — im KASROZ-Modus immer false (unbekannte Wischwörter lernen ohnehin nie).
- **Lesen sperren:** D-542 (Glide: Personal Geometry) bypassen — `glideKeyGeometry()` nutzt reine
  geometrische Tastenzentren ohne `cappedMeanOffset`-Verzerrung. Sonst prägen QWERTY-Offsets die
  KASROZ-Idealpfade systematisch falsch ein.
- **Unverändert lassen:** Wörterbuch-Lese-Seite (Frequenz-Prior, gebündelte Bigramme aus dem aktiven
  Sprachpaket) und der gelernte-Kontext-Bonus fürs normale (nicht-KASROZ-) Ranking. Kein globales
  Abschalten des Glide-Lernens — die gelernten Kontexte verbessern das Glide-Ranking (das ist der
  AdaptKey-Vorteil, nicht ein Defekt).

## 5. Layout-Umsetzung

- `keyboard/KasrozLayout.kt` (neu, Muster `keyboard/AzertyLayout.kt`); Row-Strings in
  `keyboard/RowGeometry.kt`; neuer `LayoutKind` + Render-Zweig in `keyboard/AdaptKeyboardView.kt`
  (`rowsFor()`).
- **Go/No-Go zuerst — offene Gestaltfragen:** Höhe/Pitch bei 5 Reihen (kleinerer Pitch wirkt auf den
  Endpunkt-Prefilter und die Längenfenster des Glide-Recognizers); Extra-Row mit dem D-532
  (Glide: Icon + Extra-Row Button) Button im 5-Reihen-Budget; Unterreihe w v x j zwischen Komma/Punkt
  vs. AdaptKey-Helfer (`lettersBottomRow`); zwei Space-Tasten (FUTO-Vorbild, Cursor links/rechts) oder
  AdaptKey-Space; Umlaut-Zugang über `letterHints` (a=ä usw.) statt eigener Tasten.
- **Pflicht, nicht optional:** `KeyboardProximityKasroz` + Eintrag in
  `suggestion/KeyboardProximityRegistry.kt`. Der QWERTY-Fallback des Registries wäre sonst still falsch —
  getippt wird auch im Glide-Modus (Satzzeichen, Korrekturen, Einzelbuchstaben). Aus den Row-Strings
  automatisch ableitbar, also billig.

## 6. Tests & Release (nur bei Umsetzung)

- `KasrozLayoutTest`, `KeyboardProximityKasrozTest` (Vorbilder: Azerty-Varianten); Glide-Tests mit
  KASROZ-Geometrie (`app/src/test/.../glide/`).
- Vor Umsetzung: D-Nummer gemäß `rules/system-prompt.md` vergeben (Themenliste prüfen, Zeile im selben
  Docs-Commit). Changelog-Zeile und Version-Bump nach `rules/version-bump.md`. Grün:
  `:app:assembleRelease :app:testDebugUnitTest`.
- Grundlagen nachlesen: `doc/recipes/AdaptKey-Language-Contribution-Guide.md`, §0 — Geometrie ist
  kompilierter Kotlin-Code, kein Download; ein Layout landet nur über Code-Änderung + Release.

## 7. PR-Checkliste (Akzeptanzkriterien für einen Community-PR)

1. Layout als kompiliertes Kotlin (§5) inkl. Row-Strings, Zahlenreihe erzwungen aus, Glide-only-Gate (§3).
2. Lern-Isolation mit beiden Sperren (§4) — ohne die Lese-Sperre kein Merge.
3. `KeyboardProximityKasroz` + Registry-Eintrag (§5).
4. Tests wie §6, grüner Build.
5. Changelog-Zeile + Version-Bump nach `rules/version-bump.md`.
6. Treue-Entscheid dokumentiert: treuer 5-Reihen-Port (höheres Keyboard) oder angepasste Anordnung auf
   AdaptKey-Reihen — mit Begründung, warum die swipe-relevante Geometrie erhalten bleibt.

## 8. Quellen

- FUTO-Blog: https://futo.tech/blog/swipe-keyboard (2026-06-23) — Herkunft, Optimierungsziel, Name.
- Definition (Apache-2.0): https://github.com/futo-org/futo-keyboard-layouts — `Default/kasroz.yaml`,
  `Default/clearflow.yaml` (Vorgänger).
- FUTO-Tracker (Nutzungsevidenz + Known Issues): #2229 (Zahlenreihe, Lob, bilingual), #2313
  (Diakritika), #2378 (Autocap bei importierten Wörterbüchern auf Nicht-QWERTY), #2365 (Swipe-Quirk),
  #2196 (Long-Press).
- Anfrage: AdaptKey Issue #17 (jacklollz2, 2026-11-01; Owner-Antworten 2026-11-03/18).
