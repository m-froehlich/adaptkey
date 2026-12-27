# D-616.2 — Q07/en Intake-Log (Individuelle Datenfixes)

**Runde 2 des Plans `english-ledger-catch-up.md` — Q07/en (Individuelle Datenfixes, weight 1, core).**
Dieses Log sammelt die EN-Nutzungsfunde des Nutzers; die Auswertung (Triage) macht die Runde.
Stand beim Anlegen (2026-12-01): en = 31 (Q18 gebucht, Commit 4a2e668e), Basis-Hinweis nur noch
`missing Q07`; `BUNDLED_ENGLISH_QUALITY` = 31, `BUNDLED_ENGLISH_CORE_MISSING` = {Q07}.

## Was ein Fund ist (Guide Q07)

Q07 bucht genau diese drei Fix-Klassen — **eine Buchung pro Sprache**, Fixes akkumulieren:

1. **Fehlendes Wort** — getippt, aber das Wörterbuch kennt es nicht (kein Kandidat/Junk-Chip).
2. **Frequenz-Kollision** — ein Wort heilt eine echte Kollision (Autokorrektur springt aufs falsche
   Ziel, D-330/D-473 dich/dir-, D-480 wer-, D-545 jetzt-Präzedenz). Frequenz wird nur nach dem
   QWERTY-Nachbarn-Check gegen `CorrectionConfidence`'s Live-Ratio-Mathematik gesetzt
   (die 50x–70x-Marge der bestätigt-schlechten Fälle).
3. **Confirmed-noise Einzeleintrag** — eine Zeile, die nachweislich falsch korrigiert
   (D-466/§481: „zum gluck" → „Gluck" statt „Glück") — raus damit, der Mechanismus bleibt unangetastet.

**Nicht-Funde** (kommen nicht ins Log): reine Vorlieben ohne Fehlverhalten, Stilfragen,
DE-Tippfehler in EN-Feldern ohne Wörterbuchbeteiligung, alles, was kein Datenproblem ist.

## Schema je Fund

| Datum | Getippt | Bekommen (was die Tastatur lief) | Erwartet | Kontext (App-Feld, Satz) |
|---|---|---|---|---|
| YYYY-MM-DD | *(exakt, was du eingetippt hast)* | *(Chip/Autokorrektur/nichts — exakt, was passiert ist)* | *(was hätte passieren sollen)* | *(z. B. „Signal-Chat, Suche", ganzer Satz)* |

*(Platzhalterzeile — echte Funde darunter, fortlaufend F-01, F-02, …)*

**Präzedenz-Beispiel (Hausregel-Verweis, Format-Demo — kein echter Fund):** D-610 (Plain-Noun
Noise Purge (de), §617) — die Fundklasse kam aus der alltäglichen DE-Nutzung: kapitalisierte
gewöhnliche Nomen (National, King, God …) tauchten als falsche Chips auf. Jede Fundklasse wurde
per Census klassifiziert, die Review-Liste chip-approved, erst dann gebissen — nie „nach Gefühl".
Je Einzelfix gilt die §481-Präzedenz (D-466, „zum gluck" → „Gluck"): **erst der Wegwerf-Diagnosetest
gegen die echten Zahlen, dann die Datenänderung.** Hausregel: Review-Liste vor jedem Sweep, eine
Wörterbuch-Runde nach der anderen.

## Funde

*(offen — wartet auf die Nutzungsphase des Nutzers; intensive EN-Benutzung, kein Zeitdruck von
dieser Runde aus)*

| # | Datum | Getippt | Bekommen (was die Tastatur lief) | Erwartet | Kontext (App-Feld, Satz) | Triage |
|---|---|---|---|---|---|---|
| — | — | — | — | — | — | — |

## Triage-Regeln für die Auswertungsrunde (nicht Teil des Intakes)

- Je Fix ein **Wegwerf-Diagnosetest** gegen die echten Zahlen (§481-Präzedenz), bevor irgendetwas
  angefasst wird. Werkzeug steht: `scratchpad/d616_r2_diagnose.py` (nur lesend gegen
  `app/src/main/assets/en/dict.tsv`/`bigram.tsv`; baut `CorrectionConfidence`'s Live-Mathematik
  nach — ratioFactor ln(ratio)/ln(500), frequencyFactor ln/ln(25|2000), Caps 0.55/0.72 — und
  vergleicht gegen CAUTIOUS 0.90 / MEDIUM 0.75 / AGGRESSIVE 0.70 auto. Smoke-getestet:
  sue→due 62,3x → 0.665 = bestätigt-schlecht-Band, nie silent. Kostenwert ist
  Levenshtein-Proxy; die verbindliche Messung bleibt der Evaluation-Test).
  Smoke-getestet: `sue --against due` (62,3x → 0.665, bestätigt-schlecht-Band, nie silent).
- Frequenz-Setzungen **nur** nach QWERTY-Nachbarn-Check gegen `CorrectionConfidence`
  (Live-Ratio-Mathematik, 50x–70x-Marge der bestätigt-schlechten Fälle).
- **Q07 bucht nur, wenn individuelle Fixes existieren** — „noch keine Funde" bucht die Klasse nicht.

## Buchungs-Sollstand dieser Runde (Apply erst nach Nutzer-Go)

- Ledger **zuerst**: Q07/en `x` → **en 31 → 32**; `python dictionaries/quality_score.py --check`.
- `LanguagePackCatalog.kt` im selben Commit: `BUNDLED_ENGLISH_QUALITY` 31 → 32,
  `BUNDLED_ENGLISH_CORE_MISSING` {Q07} → `emptySet()` — **der Basis-Hinweis erlischt
  (Minimum-Ziel des Plans)**; `PackQualityLedgerTest`, `DeploymentPinsTest`,
  `EnglishDictionaryQualityEvaluationTest` (Vorher = Nachher) grün.
- **Geparkt laut Nutzer-Vorgabe (alle 5 Runden):** `dictionaries/en/version.txt` bleibt **6**,
  `DictionaryLoader.BUNDLED_DICTIONARY_VERSION` bleibt **6**, kein Reseed, kein APK-Build.
- Gates: `quality_gate.py --lang en`, `confusables_scan.py`, `build_en_dict.py` (Verify),
  volle Suite via gradlew (`JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`).
- Commit ohne Push (`git commit -F scratchpad/<msg>.txt`); Docs: History (nächste §-Nummer,
  Stand §618 → §619), Progress D-616 Ergänzung, Plan-Chips Runde 2. Scratchpad bleibt untracked.
