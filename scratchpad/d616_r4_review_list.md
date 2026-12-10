# D-616.4 (Q06/en) — Review-Liste: Lemma-Spalten-Reparatur, gebündeltes Englisch

Stand: 2026-12-03 · Census + Befund report-only, **Apply/Buchung noch nicht gefahren**.
Hausregel: Review-Liste vor jedem Sweep — diese Datei ist das Runden-Artefakt. Der Buchungs-
Commit folgt erst nach dem Nutzer-Go (Abhängigkeit erfüllt: Runde 3 = 66df8d14 steht im Log,
Runde-2-Close-out = 708c88f2 obendrauf; HEAD = 708c88f2).

## 1. Census: die Spalte ist strukturell sauber — die Reparatur ist ein verifizierter No-Op

`app/src/main/assets/en/dict.tsv` (88.744 Zeilen, **43.395 Lemma-Links** — 43.437 minus Runde 3s
42 Unlinks, Differenz exakt aufgeklärt):

| Prüfung (`dictionaries/lemma_check.py`) | Ergebnis |
|---|---|
| Selbst-Links | **0** |
| Zyklen | **0** |
| Chains (Lemma eines Lemmas) | **0** |
| **LEMMA CHECK** | **PASS** |

`dictionaries/lemma_repair.py` Dry-Run über die gesamte Spalte: `cycles found 0 (strong 0,
weak 0, dropped 0); rows with a lemma-column change: 0` — **kein Apply-Inhalt**.

Der Zustand ist nicht Zufall, sondern hergeleitet:

1. **D-468 (Lemma-Reparatur: 31 Pakete, §484, v1.2.44) hat en bereits geflattet** — 2026-09-17,
   als eine von den 31 Pack-Reparaturen: „English's bundled `en/dict.tsv` (**2,496 rows
   changed, 0 cycles — chains only**)". Die Ketten-Klasse ist also seit D-468 flach; en bucht
   Q06 trotzdem erst jetzt, weil das Ledger (D-597) die Klasse je Sprache erst mit der
   eigenen Runde bucht und en's Runde (dieser Plan) nie lief.
2. **Runde 3 (66df8d14) hat keine strukturellen Defekte eingeführt** — der Vor-R3-Bestand
   (`git show 66df8d14^:…`) ist ebenfalls 0/0/0 PASS bei 43.437 Links. R3 schrieb/entfernte
   nur Spalte 4 von 57 Zeilen; jedes R-Ziel war zur Apply-Zeit eine unverlinkte Root —
   0 Chains danach beweist es.
3. Seit D-468 wurde **nie ein neuer Link geschrieben** (R1: Lemma-Spalte bewusst kein Schild;
   R3: nur umschreiben/entfernen) — es gibt keinen Zustand, der Zyklen/Ketten neu erzeugen
   konnte.

**Q06/en bucht deshalb als verifizierter No-Op nach Guide-7c-Regel 4 („the procedure counts,
not the yield")**: das Klassenverfahren (Check + Repair über die gesamte Spalte, Invarianten
0/0/0, word/freq/POS byte-identisch) wird frisch über den *aktuellen* Bestand inklusive R3s
57 umgeschriebener Link-Zellen ausgeführt und bestätigt; die Ernte-Null steht in der
Klassen-Doku, nicht in der Zelle. Gleiche Logik, mit der ms Q03/Q04 source-limited bucht.

## 2. word/frequency/POS byte-identisch (die Q06-Invariante)

Da der Repair-Dry-Run 0 Änderungen meldet, wird **nichts geschrieben**: das Asset bleibt
byte-identisch, nachweisbar über sha256 vor/nach dem (Nicht-)Apply — Sollwert ist R3s
BUILD-VERIFY-Record **ac8d18e155f95b4cb9f9a89ef93f4f5f379bf7eff8c4fe6658092c097e283d17**,
der heute exakt reproduziert wird (`build_en_dict.py`: BUILD VERIFY PASS, 88.744 rows).
`git diff` auf `app/src/main/assets/en/dict.tsv` bleibt leer; die Evaluation-Test-Erwartung
Vorher = Nachher ist damit trivial erfüllt.

## 3. Suspects-Subscan (Screening-Band, dokumentierte Keeps — kein Q06-Handle)

`lemma_check.py --suspects` (Form ≥50× häufiger als Basis, ≥500): **10 Treffer**, alle
morphologisch echte Paradigmen mit Frequenz-Asymmetrie (Partizip/Gerundium/suppletiver
Plural): according←accord, data←datum, species←specie, ground←grind (R3-K-Kopfzeilen-Lesung,
roh-bestätigt), parties←partie, politics←politic, headquarters←headquarter, entitled←entitle,
clothing←clothe, situated←situate.

**Keine Aktion, bewusst:** das Suspects-Band ist laut D-468s eigener Begründung (§484) außer
Halbweite — Frequenz-Tie-Breaking „würde die exakte suppletive-Paradigm-Judgement-Call
(`is`←`be`) unter anderem Namen still wiedereinführen". Ein Link-Ändern für einen dieser
Fälle wäre ohnehin Q07-Klassen-Einzelarbeit (Q07/en = `n` seit §621). Als dokumentierte
Keeps vermerkt, nicht verschwiegen.

## 4. R3s benanntes Residual (2.343 Prefix-OK-Links nicht roh-bestätigt) — Adressierung

R3 (66df8d14, §620) hat für diese Runde explizit **2.343 Prefix-OK-Links ohne Roh-Bestätigung**
(94,5 % sind roh-bestätigt) als Residual benannt — Dieselben Defekt-Gestalten wie R3s
Mismatch-Klasse (Intermediate-vs-Root, Mints wie `timeses/timesing/timesed→time`,
`knowns→know`, `writtens→write`, Junk-Claims wie `hindered→hind`), volle Liste in
`scratchpad/d616_r3_census.tsv`.

**Einordnung für diese Runde:** das Residual ist **kein struktureller Defekt** — lemma_check
läuft über genau diese Links mit PASS (0 dangling/0 Selbst/0 Zyklen/0 Chains). Es ist
Link-*Qualität* (Q03-Klassen-Material, jede Zeile gegen die Rohdaten zu richten) und bleibt
**offen benannt** für eine spätere Mint-/Q03-Follow-up-Runde — nicht gebucht, nicht still
fallengelassen. Q06s Scopes (Ketten flattening, Zyklen auflösen) berühren es nicht.

## 5. Buchungs-Arithmetik — Korrektur zum Plan-Text (wichtig)

Der Plan-Chip sagt „Q06/en `x` (36 → 38)" — **die ist vor Runde 2s Entscheidung geschrieben**.
Aktuell (post 708c88f2): **en steht bei 35**, weil Q07/en als dokumentierte `n`-Entscheidung
gebucht wurde und ein `n` nichts bucht. Korrekte Arithmetik dieser Runde:

- Ledger: **Q06/en `-` → `x`**, en **35 → 37** (+2, Q06 ist non-core).
- `BUNDLED_ENGLISH_QUALITY` 35 → **37** (Pin-Kopie, `PackQualityLedgerTest`).
- `BUNDLED_ENGLISH_CORE_MISSING` bleibt **leer** (`emptySet()`, kein Edit): Q06 ist non-core;
  die Ableitung (core-Klassen, die de als `x` hat und en weder `x` noch `n`) ist seit §621
  leer — `quality_score.py` druckt für en keinen Basis-Hinweis.
- Plan-Deckel-Buchung damit: 42:44 statt der ursprünglich geplanten 43:44 — wie im
  §621-Close-out dokumentiert und vom Nutzer akzeptiert.

## 6. Gates — heute (Vorher) gemessen, müssen nach der (Nicht-)Änderung identisch bleiben

| Gate | Stand jetzt |
|---|---|
| `quality_gate.py --lang en` | **PASS** (0 Duplikate, 0 orphaned links, Denylist/Kontraktionen/Colloquial-Floors clean, Bigram-Hygiene clean) |
| `confusables_scan.py … qwerty` | 7 AUTO-APPLY-Paare (ij, iz, ae, iy, ne — Junk-2-Buchstaben-Zeilen vs. echte Wörter), **alle** in `EnglishRules.bundledConfusablesBlacklist()` (von LanguageRulesTest D-586 gepinnt) → **0 stille Paare außerhalb der Blacklist** |
| `build_en_dict.py` | **BUILD VERIFY PASS**, sha256 ac8d18e1… (R3-Record reproduziert) |
| `quality_score.py --check` | ledger OK (18 Klassen, 32 Sprachspalten) |
| `EnglishDictionaryQualityEvaluationTest` Vorher = Nachher | trivial erfüllt — Asset unverändert |

## 7. Apply-/Buchungs-Plan (nach Go, ein Commit, kein Push, kein Bump, kein APK)

1. **Lemma-Spalten-Reparatur**: Repair-Dry-Run-Ergebnis (0 Änderungen) ist der Apply — es
   wird nichts geschrieben; byte-Identität per sha256-Vergleich (Sollwert ac8d18e1…) und
   leerem `git diff` auf dem Asset dokumentiert.
2. **Ledger FIRST im Commit**: Q06/en `x` (en-Spalte über den Header-Namen lokalisieren,
   nicht über Spaltenzählen), `quality_score.py --check` grün; **im selben Commit**
   `LanguagePackCatalog.kt`: `BUNDLED_ENGLISH_QUALITY` 35 → **37** + Kommentar (v6 · Q37,
   D-616.4-Zeile), `BUNDLED_ENGLISH_CORE_MISSING` bleibt `emptySet()` (Kommentar unverändert
   lassen — Q06 ist non-core und steht nicht darin).
3. Gates erneut: `quality_gate.py --lang en`, `confusables_scan.py` (identisch zur Tabelle
   oben), `build_en_dict.py` (gleicher sha256), `quality_score.py --check`.
4. Fokus-Tests: `PackQualityLedgerTest`, `DeploymentPinsTest`,
   `EnglishDictionaryQualityEvaluationTest`; danach volle Suite via gradlew
   (`JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`).
5. **Nutzer-Vorgabe (alle Runden):** `dictionaries/en/version.txt` bleibt **6**,
   `DictionaryLoader.BUNDLED_DICTIONARY_VERSION` bleibt **6**, kein Reseed, kein APK-Build.
6. Docs: History **§622** (nächste freie Nummer, Stand §621), Progress D-616 Runden-4-Zusatz,
   Plan-Status-Header + Runde-4-Chips stempeln (Chips mit korrigierter Arithmetik 35 → 37
   und dem No-Op-Befund).
7. Commit ohne Push (`git commit -F scratchpad/d616_r4_commit_msg.txt`); scratchpad bleibt
   untracked.
