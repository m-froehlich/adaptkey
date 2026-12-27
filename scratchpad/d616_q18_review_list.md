# D-616.1 (Q18/en) — Review-Liste: Plain-NOUN Purge, gebündeltes Englisch

Stand: 2026-12-01 · Census + Entscheidungen report-only, **Apply noch nicht gefahren**.
Hausregel: Review-Liste vor jedem Sweep — diese Datei ist das Runden-Artefakt, der Apply
(committed) folgt erst nach dem Nutzer-Go.

## 1. Bevölkerung und Klassen (Census, `scratchpad/d616_q18_census.tsv`)

Population: **8.518 plain-NOUN-Zeilen mit Großbuchstaben** (NOUN-Tag, ohne PROPER_NOUN) aus
`app/src/main/assets/en/dict.tsv` (88.744 Zeilen). Gegenstück de: 114.603 Zeilen (D-610).
Das lowercase plain-NOUN-Band (44.968 Zeilen) ist **Clean-Befund, keine Aktionsklasse**:
0 Mojibake, 133 Unicode-Lehnwörter (façade/protégé/naïve — Q11-Regel: Buchstaben+Apostroph
bestehen, nichts zu tun), 65 Funktionswörter (in/as/by), 32 bewusst kleingeschriebene
Datei-/Einheitswörter (jpg/png/mph — M1-Entscheidung). **Unterm Strich: nichts anzuwenden.**

| Census-Klasse | Zeilen | Regel | Ergebnis |
|---|---|---|---|
| RETAG-shield | 1.950 | Schild: kapitalisierter Wiktionary-Kopf, lowercase fehlt (Russia, Washington, Pacific, Lincoln) | RETAG |
| FAM-RETAG-shield | 1.814 | Familie folgt Basis (Russias → Russia) | RETAG |
| ALLCAPS / FAM-ALLCAPS | 1.522 / 1.350 | Akronym-Präzedenz D-610 (CD/DVD/XML-Klasse: Retag, nie Drop); US, BC, AD, TV, GDP, BBC, IBM + Plurale | RETAG |
| REVIEW-bothcap | 836 | beide Schreibweisen im Schild (`king` + `King`) — **die eigentliche Review-Klasse**; ≥100 vollständig von Hand gerichtet, darunter Band-Default + Kuratliste | 468 KEEP / 368 RETAG |
| FAM-REVIEW-bothcap | 712 | folgt Basis-Entscheidung | 377 KEEP / 335 RETAG |
| MIXEDCASE / FAM-MIXEDCASE | 103 / 57 | Akronym-Präzedenz; nur Einheiten/Lexikales keepen (OKs, pH, QWERTY, McCarthyism, keV/MeV/GeV/TeV) | 14 KEEP / 146 RETAG |
| REVIEW-both | 38 / 15 | je Zeile gerichtet (Mr→RETAG, Congressman/Utopia/Brit/Ninja→KEEP …) | 29 KEEP / 24 RETAG |
| REVIEW-multipos | 46 / 6 | generisierte Wörter keepen (Frisbee, Zoom, Xeroxes, Ubers, Hoovers, Photoshops), Marken-Plurale retaggen | 14 KEEP / 38 RETAG |
| RETAG-cand | 53 | Nationalitäten-/Member-Plurale keepen (Englishmen, Messrs, Illuminati …), Adjektiv-Plural-Rauschen retaggen | 39 KEEP / 14 RETAG |
| ROMAN / FAM-ROMAN | 9 / 8 | römische Ziffern + Plurale (II, IV …) — Designations-Oberflächen | RETAG |
| REVIEW-lowshield | 2 | Tais, Mons | RETAG |
| KEEP-common | 3 | Turkey KEEP; Neros, Ras (Namens-Plural/Title) RETAG | 1 KEEP / 2 RETAG |

**Entscheidungsbilanz: 936 KEEP (bleibt plain NOUN, unverändert) · 7.582 RETAG
(NOUN,OTHER → NOUN,PROPER_NOUN,OTHER, Tag-Ordnung = `PartOfSpeech`-Enum, Lemma-Spalte
byte-identisch) · 0 Drops.** Voller Entscheidungsstand: `scratchpad/d616_q18_decisions.tsv`
(Generierung: `scratchpad/d616_q18_decisions.py`).

## 2. Die KEEP-Kuratlisten (das Herz der Runde)

Vollständige Hand-Richtung des ≥100-Bands (264 Zeilen) + Band-Scans der Bänder 12–49/50–99/<12
nach de-Disziplin (Band-Default + Kuratliste, Stichproben geprüft). Keep-Kriterium: die
Oberfläche ist ein gewöhnliches englisches Wort mit Niederschrift-Gebrauch (der Fold-Surface
bedient das Wort, das es im Dict nur kapitalisiert gibt: National, King, Union, God, Act,
Apple, Fox, Jersey, Cheddar, Riesling, Gouda, Greyhound …). Retag-Default für Namen, Marken,
Titel-Abkürzungen, Länder-/Städte-Masse (China, Russia, US, Canada, Berlin, Mr, St, Dr …).

Bewusste Grenzfälle (dokumentiert, gegen Abruf änderbar):
- **China → RETAG** (Länder-Masse; das Porzellan-Wort `china` hat keine eigene Zeile — die
  D-574-Entscheidung „china bleibt klein" betraf die Kleinbuchstaben-Seite). Chip bleibt,
  Still-Korrektur-Eligibility geht — D-610-Kostenasymmetrie akzeptiert.
- **Titelwörter** (King, Queen, Lord, Lady, Doctor, Sir, Rabbi …) → KEEP; reine
  Namenspräfix-Abkürzungen (Mr, Dr, St, Gen) → RETAG.
- **Demonyne/Member-Wörter** lowercase-Wörterbuch-üblich → KEEP (Afghan, Basque, Mongol,
  Cossack, Quaker, Vandal …); Dynastie-/Orts-Masse → RETAG (Ming, Roma, Ulster …).
- **Generisierte Marken** → KEEP (Frisbee, Xeroxes, Ubers, Hoovers, Photoshops, Jeep, Coke,
  Visa); reine Marken → RETAG (Twitter, Honda, Atari, Xbox, Nickelodeon-Ausnahme: altes
  Filmgerät-Wort → KEEP).
- **Fremd-Artefakte** (`La` 3.314, `Ba`, `Bene`, `Conté`) → RETAG (verlassen die Strafklasse;
  eine echte Funktionswort-Sweep-Klasse ist ein benanntes Residual für eine spätere Runde,
  hier kein Drop ohne Evidenzklasse).

## 3. Bekannte Grenzen (dokumentiert, bewusst akzeptiert)

1. **Naiver Familien-Strip:** `Mars` → Basis `Mar`, `Saints` → `Saint`. Die Familie folgt der
   Basis-Entscheidung — bei `Mars/Mar` ist die Basis falsch, der Fall steht als FAM-Zeile in
   der decisions-Datei und war in den Stichproben sichtbar. Korrektur bei Bedarf per
   Einzeleintrag in den Kuratlisten.
2. **Schild-Rauschen:** das Wiktionary-Schild dokumentiert beide Schreibweisen vieler Wörter
   (`canada→canadas`, `guido→guidos`); deshalb ist bothcap die Review-Klasse statt einer
   Schild-Entscheidung. Stichproben (Seed 616) je Klasse liegen im Census-Ausdruck.
3. **KEIN Lemma-Schild:** die Mischformat-Lemma-Spalte (43.437 Links, kaputte Klasse
   `did→de`, `has→ha`, `his→hi`, `had→get` — Plan §1.1) wird bewusst nicht als Schild benutzt;
   ihre Reparatur ist Runde 3 (Q03/en).

## 4. Apply-Plan (nach Go, ein Commit, kein Push, kein Version-Bump, kein APK)

1. Apply-Skript (`scratchpad/d616_q18_apply.py`): genau die 7.582 RETAG-Zeilen aus
   `d616_q18_decisions.tsv` retaggen (PROPER_NOUN nach Enum-Ordnung einfügen, word/freq/POS-
   Reihenfolge/Lemma byte-identisch), diff-stat protokollieren.
2. Follow-ups: orphaned Lemma-Links (Gate), sibling-bigram hygiene (Gate prüft mit), neue
   cost-1-stille Paare durch Casing-Renames prüfen (`confusables_scan.py`) → curated waiver
   falls welche auftauchen (hier keine Renames → erwartungslos 0).
3. Gates: `quality_gate.py --lang en`, `confusables_scan.py`,
   `EnglishDictionaryQualityEvaluationTest` Vorher = Nachher (Verhaltenneutralität wird
   gemessen), volle Suite (die Pin-Tests siehe Schritt 5).
4. Ledger **zuerst im Commit**: Q18/en `x` (en 27 → 31), `quality_score.py --check`.
5. Kein version.txt-/Reseed-Bump (Nutzer-Vorgabe), aber die beiden gepinnten
   Catalog-Konstanten müssen im selben Commit mitziehen, sonst bleibt `PackQualityLedgerTest`
   rot: `BUNDLED_ENGLISH_QUALITY` 27 → 31, `BUNDLED_ENGLISH_CORE_MISSING` {Q07, Q18} → {Q07}.
6. Docs: History-Sektion, Progress-Eintrag, Plan-Header-Stempel, Chip 1 abhaken. Commit ohne
   Push. Danach Go-Warte für Runde 2 (Q07/en).
