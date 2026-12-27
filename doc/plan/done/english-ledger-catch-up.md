# AdaptKey — Plan: English Ledger Catch-Up (en)

**Status: ABGESCHLOSSEN (2026-12-27 auf Nutzer-Anweisung nach `done/` verschoben; alle fünf Runden
geschlossen, ausgeliefert mit v1.4.24 am 2026-12-03) — Runde 5 (Q04/en) IMPLEMENTED 2026-12-03, Commit ohne Push (§623): die
Paradigma-Vervollständigung ist gefahren — Scope zuerst bestätigt (complete-existing-lemmas-only,
§322/D-322; korrigierte Arithmetik **37 → 42**, der Chip „38 → 43" stammte von vor Runde 2s
`n`-Entscheidung). Die Ratio-Sanity je Guide Q03/Q04 reproduziert D-422s §368-Records exakt
(0,4071/0,4841/0,0667 — kein Bug); vom Merge-Replay sind 1.436 Formen absent, **333 in-scope**
(3-Spalten-Lemmata; die 1.103 Form-an-Form-Kandidaten scheiden per Scope aus und würden Runde 4s
verifiziert flache Spalte re-verketten). Review-Liste `scratchpad/d616_r5_review_list.md`,
Nutzer-Go 2026-12-03: **76 MINT / 247 SKIP** in 11 dokumentierten Klassen (59 NOUN,OTHER inkl.
17 Akronym-Plurale, 9 VERB, 8 Komparative; Skips u. a. 105 Non-Wörter, 59 D-568-Funktionswort-
Re-Mints — die Census-Spitze ist §568s Entfernungsklasse, PINNED_TOP_25 blockt —, 10
Confusables-Konflikte mit mane→mans als Ernstfall — Drop statt Waiver —, 4 Veto-Victims,
PROMs/OOPs-Casing-Fallen, united/commons als D-570-Rücknahme + Q07-Notiz). Apply assert-geprüft:
88.744 → **88.820** (append-only, 0 Case-Dupes/dangling/Selbst-Links/Chains; der erste Durchlauf
mintete bare-NOUN — das D-444-Gate fing es, Re-Apply mit NOUN,OTHER). Gates grün, BUILD VERIFY
sha256 6ec7e333..., Suite grün. Ledger FIRST: **Q04/en `x`, en 37 → 42**;
`BUNDLED_ENGLISH_QUALITY` **42**, CORE_MISSING bleibt leer (Q04 non-core). **Abschluss-Reseed
vom Park geholt (Nutzer-Entscheidung 2026-12-03)**: version.txt/BUNDLED_DICTIONARY_VERSION
**6 → 7** + App 1.4.22/658 als eigener Bump-Commit (D-610-Präzedenz) nach diesem Commit.
**Plan am dokumentierten Ende: en 42 : de 44** — die strukturelle Restdifferenz ist Q17/en =
`n` (nie buchbar), kompensiert durch en's Q05 (2); näher geht es strukturell nicht. Runde 4 (Q06/en) IMPLEMENTED 2026-12-03, Commit ohne Push (§622): die
Lemma-Spalten-Reparatur ist ein **verifizierter No-Op** — lemma_check.py/lemma_repair.py über
die gesamte Spalte (88.744 Zeilen / **43.395 Links** = 43.437 minus Runde 3s 42 Unlinks):
0 Selbst-Links, 0 Zyklen, 0 Chains, Repair-Dry-Run 0 Änderungen. Herleitung des flachen
Zustands: D-468 (Lemma-Reparatur: 31 Pakete, §484) hat en 2026-09-17 bereits geflattet
(„2.496 rows changed, 0 cycles — chains only"); kein neuer Link seit D-468, und der Vor-R3-
Bestand misst ebenfalls 0/0/0 — Runde 3s 57 Link-Edits landeten auf flachen Roots. Buchung
nach Guide-7c-Regel 4 (das Verfahren zählt, nicht die Ernte): Q06/en `x` → en 35 → **37**
(die Chip-Arithmetik „36 → 38" war vor Runde 2s `n`-Entscheidung geschrieben — ein `n` bucht
nichts); `BUNDLED_ENGLISH_QUALITY` **37** im selben Commit (Pin-Kopie),
`BUNDLED_ENGLISH_CORE_MISSING` bleibt leer (Q06 non-core). word/freq/POS byte-identisch
durch Nicht-Schreiben: sha256 ac8d18e1... exakt reproduziert, git diff am Asset leer.
Suspects-Band (10 Treffer) als dokumentierte Keeps; Runde-3-Residual (2.343 Prefix-OK-Links
nicht roh-bestätigt) adressiert und **offen benannt** für eine spätere Mint-Runde. Gates
grün (quality_gate, Confusables 0 außerhalb der Blacklist, build_en_dict VERIFY, Evaluation
Vorher = Nachher trivial), Suite grün (4.226, 0 Fehler); Review-Liste
`scratchpad/d616_r4_review_list.md`, Nutzer-Go 2026-12-03. Runde 2 (Q07/en) geschlossen durch dokumentierte Nutzer-Entscheidung
(2026-12-03, §621): das EN-Paket wird nur selten genutzt, die Nutzungsphase kann die
individuellen Funde der Klasse (fehlende Wörter, Frequenz-Kollisionen, confirmed-noise) nie
liefern — Q07/en wird **`n` statt `x`** gebucht (regelkonform: das Ledger erlaubt `-` → `n`
als dokumentierte Entscheidung; Präzedenz Q17/en = `n`; ein `x` ohne echte Funde kam nie in
Frage, Guide Q07). Der **Basis-Hinweis erlischt** (`BUNDLED_ENGLISH_CORE_MISSING` → leer,
Pin-Kopien), en bleibt **35** (ein `n` bucht nichts), Plan-Deckel bis auf Weiteres **42:44**
statt 43:44; das Intake-Log bleibt liegen, `n` → `x` bleibt unter den Append-only-Regeln
offen für künftige Funde. Runde 3 (Q03/en) IMPLEMENTED 2026-12-03, Commit ohne Push (§620):
Census über alle 43.437 Lemma-Links — Mischformat dokumentiert (45.307 × 3 / 43.437 × 4, 0
dangling, 0 Selbst-Links, 0 Zyklen, 0 Chains) und die M12-Audit-Notiz „en hat kein
Lemma-FORMAT (3 Spalten)" als ungenau korrigiert; Format-Entscheidung **unlinkiert = eigenes
Lemma** (de-Präzedenz, nichts umformatiert). Alle 560 Mismatch-Zeilen einzeln gegen die
Wiktionary-Rohdaten gerichtet (`scratchpad/d616_r3_census.py`): **15 Repairs** (did→do,
has→have, had→have, his→he — plan-benannt; dazu die Kopfzeilen-Familien
came/comes/coming/comings→come, yeses/yessed/yessing→yes, fed/feds→feed, feltings→felting,
teethings→teething), **42 Unlinks** (6 Kopfzeilen mit Fremd-Pointer: feed→fee, come→cum,
yes→ye, felting→feel, teething→tooth, dubious→automatic; 36 Nicht-Wort-Mints aus echten
Familien entgiftet) — **0 Drops**, word/freq/POS byte-identisch — **504 dokumentierte
Keeps** (371 roh-bestätigt, 133 root-konsistent); Apply assert-geprüft (88.744 Zeilen
konstant, sha256 ac8d18e1...), Gates grün, Suite grün (4.226, 0 Fehler). Ledger FIRST:
Q03/en `x` → en 31 → **35**; `BUNDLED_ENGLISH_QUALITY` **35** (Pin-Kopien). Runde 1 (Q18/en)
IMPLEMENTED 2026-12-01, Commit 4a2e668e ohne Push (§618): 8.518 plain-NOUN-Zeilen / 16
Klassen, 936 KEEP / 7.582 RETAG / 0 Drops, Q18/en `x` → en 27 → 31. **Bewusst geparkt
(Nutzer-Vorgabe, alle 5 Runden): version.txt/Reseed-Bump und APK** — nach D-578 erreicht die
Asset-Änderung Bestandsinstallationen erst mit der Abschluss-Reseed-Runde vor dem nächsten
Release. Benanntes Residual der Runde 3: 2.343 Prefix-OK-Links nicht roh-bestätigt (94,5 %
sind es) — in Runde 4 (Q06) adressiert und dokumentiert. Abschlussstand: alle fünf Runden
geschlossen (Q18/en `x`, Q03/en `x`, Q06/en `x`, Q04/en `x`; Q07/en als dokumentiertes `n`),
en 42 : de 44, die Abschluss-Reseed (version.txt 6 → 7, App 1.4.22/658) gefahren und mit
v1.4.24 ausgeliefert.**

Origin: Nutzer-Anfrage (2026-12-01, Rest-Credits der Woche) — den gebündelten englischen
Wortschatz anhand des Quality Ledgers auf das deutsche Niveau hieven. Der Nutzer unterscheidet
dabei bewusst **übertragbare** Klassen (schematisch 1:1 nachfahrbar, brauchen nur Aufmerksamkeit)
von **individuellen** (Einzelfixes, die nur intensive Benutzung des Wörterbuchs nachweisen kann).
Dieser Plan nimmt genau diese Unterscheidung in die Klassentabelle auf und macht daraus eine
Chip-Liste zum Punkt-für-Punkt-Abarbeiten. Anschluss an `plain-noun-noise-purge.md`, Abschnitt 8
(dort ist Q18/en als eigener echter Sweep — nicht mechanisch — vorbucht) und an die
M12-Beobachtung des Buchungs-Audits (`scratchpad/d592_audit_report.md`): *en Q03/Q04/Q06/Q07
bewusst offen, sichtbar gehalten als künftiges Rundenmaterial.*

---

## 0. Kurzfassung

- **Bestand:** en bucht heute Q01 Q02 Q05 Q08 Q09 Q10 Q11 Q12 Q13 Q14 (**27 Punkte**); die
  deutsche Referenz bucht zusätzlich Q03 Q04 Q06 Q07 Q18 (**44 Punkte**). Q17 ist für en
  **dokumentiertes `n`** (strukturell erfüllt, nie buchbar), dafür bucht en Q05 (2), das de als
  Kapitalisierungssprache per Konstruktion nie bucht.
- **Basis-Ausstieg (Minimum-Ziel des Nutzers):** genau **zwei offene Core-Klassen** — **Q07
  (Individuelle Datenfixes)** und **Q18 (Plain-NOUN Purge)**. Beide gebucht ⇒
  `BUNDLED_ENGLISH_CORE_MISSING` wird leer, der dezente Basis-Hinweis an der built-in-Zeile
  erlischt (D-600/D-598), Score 27 → **32**.
- **Deutsches Niveau (Volles Ziel):** zusätzlich **Q03 → Q06 → Q04** (in dieser Reihenfolge, die
  letzten beiden brauchen Q03s Substrat) ⇒ Score **43 gegen de 44**. Die bleibende Differenz von
  3 Punkten ist Q17/en = `n`; sie wird durch en's Q05-Buchung (2), die de nie bekommt, real zu
  **43:44** — näher am Deutschen geht es für en strukturell nicht.
- **Kategorien:** Q18, Q03, Q06, Q04 sind **übertragbar** (Verfahren und Tooling stehen; nur die
  Schilde/Quellen sind je zu kuratieren), Q07 ist **individuell** (eine Nutzungsphase mit
  Intake-Log, dann eine einzige Buchungsrunde — „one booking per language“, Guide Q07).

## 1. Befund — die Spalten-Lese (Stand 2026-12-01)

`python dictionaries/quality_score.py`: **de 44** (Q01 Q02 Q03 Q04 Q06 Q07 Q08 Q09 Q10 Q11 Q12
Q13 Q14 Q17 Q18), **en 27** (Q01 Q02 Q05 Q08 Q09 Q10 Q11 Q12 Q13 Q14), Basis-Hinweis en:
**missing Q07, Q18**. Die Klassen mit `-` in der en-Spalte, gegenüber dem Deutschen:

| Klasse | Titel (kurz) | Weight | Core | de | en | Kategorie | Machbarkeit | Aufwand |
|---|---|---|---|---|---|---|---|---|
| **Q18** | Plain-NOUN Proper-Name/Brand-Purge | 4 | **y** | x | – | **übertragbar** (Verfahren 1:1 aus `plain-noun-noise-purge.md`/Guide Q18; Schilde en-spezifisch zu kuratieren) | **hoch** — die en-Klasse ist klein: Vor-Census 8.478 plain-NOUN-Zeilen (großgeschrieben) gegen de's 116.389; Verfahren, clean_dict-Muster und Gates stehen | **mittel** |
| **Q07** | Individuelle Datenfixes (fehlende Wörter, Frequenz-Kalibrierung) | 1 | **y** | x | – | **individuell** (nur intensive Benutzung des EN-Wörterbuchs kann die Fixes liefern; Buchung ist „one booking per language“, nicht je Fix) | **mittel** — kein Schema, aber die Schwelle ist niedrig: eine honeste Sammelrunde bucht die Klasse | **laufend; je Fix niedrig** |
| **Q03** | Lemma-Verknüpfung + echtes POS-Fundament | 4 | – | x | – | **übertragbar** (Grundverfahren Guide Q03; Substrat halb vorhanden — siehe §2) | **hoch** | **mittel** |
| **Q06** | Lemma-Spalten-Reparatur (Ketten flattening, Zyklen) | 2 | – | x | – | **übertragbar** (`dictionaries/lemma_check.py`/`lemma_repair.py` existieren; de-Präzedenz D-468) | **hoch** | **niedrig** (nach Q03) |
| **Q04** | Paradigma-Vervollständigung (Wortfamilien) | 5 | – | x | – | **übertragbar** (Quelle = dieselbe kaikki.org-Extraktion, `dictionaries/en/wiktionary_*.tsv`; die verlinkte Hälfte kam mit D-422 (Englisch-Wortfamilien)) | **mittel** — Scope-Entscheidungen sind an den Nutzer zu surfacen (D-450-Präzedenz), keine Defaults raten | **hoch** |
| Q17 | Verb-Tail-Purge | 3 | y | x | **n** | **nicht buchbar — strukturell erfüllt**, dokumentiert (Guide Q17 Regel 6): 654 freq-1-Restzeilen, 649 davon ADJECTIVE — eine andere, von D-568..D-576 bereits beschnittene Klasse | — | — |

**Score-Arithmetik:** 27 → **32** nach Q18+Q07 (Basis-Hinweis weg) → **43** nach Q03+Q06+Q04.
de bleibt 44 (Q05 bucht de per Konstruktion nie, D-592-Audit F2). Q13 (en x) und Q05 (en x) sind
die beiden Zellen, die **umgekehrt** das Deutsche offen lassen — der Plan rührt sie nicht an.

### 1.1 Zwei Messbefunde, die die offenen Zellen einordnen

1. **„en hat kein Lemma-FORMAT“ (M12-Audit) stimmt so nicht — es ist ein Mischformat.** Gemessen
   an `app/src/main/assets/en/dict.tsv` (88.744 Zeilen): 45.307 Zeilen 3-spaltig (der
   Wikipedia-Korpus-Grundbestand), 43.437 Zeilen 4-spaltig mit echtem Lemma-Link aus D-422'
   Wiktionary-Merge — **0 dangling links**. de's `dict.tsv` ist dasselbe Mischformat (99.174 ×
   3 Spalten / 84.021 × 4, ebenfalls 0 Selbst-Links): **unlinkiert = eigenes Lemma ist die
   Hauskonvention**, kein Umformatieren nötig. Offen sind Q03/Q06/Q04 für en, weil die *Runden*
   nie liefen — und die Link-Qualität es braucht:
2. **Die bestehenden 43.437 Links haben eine sichtbar kaputte Klasse.** 42.877 Zeilen teilen den
   3-Zeichen-Präfix mit ihrem Lemma (98,7 %); die ~560 Präfix-Mismatch-Zeilen mischen legitime
   Irregularia (`is→be`, `could→can`, `wrote→write`, `people→person`) mit **kaputten Links**
   (`did→de`, `has→ha`, `his→hi`, `had→get`). Die Reparatur dieser Klasse ist der harte Kern der
   Q03-Runde; die M12-Audit-Notiz „3 Spalten“ wird in der Runde korrigiert.

## 2. Phase A — der Basis-Ausstieg (Core, „nicht mehr als Basis“)

Ziel: `BUNDLED_ENGLISH_CORE_MISSING` leer. Reihenfolge Q18 vor Q07, weil Q18 ab heute fahrbar
ist (schematisch), während Q07 die Nutzungsphase des Nutzers braucht — beide sind unabhängig.

### 2.1 Runde 1 — D-616.1: Q18/en (Plain-NOUN Purge, übertragbar, core)

Die en-plain-NOUN-Klasse hat eine andere Gestalt als de's: **Kapitalisierung ist kein
Wortklassen-Signal** (Guide Q18, Anschluss 2 von `plain-noun-noise-purge.md`). Vor-Census
(2026-12-01): von 53.822 NOUN-Zeilen tragen 336 PROPER_NOUN, **8.478 sind plain NOUN und
großgeschrieben** (die Review-Klasse — `National` 16.013, `King` 9.936, `US` 8.756, `God` 7.141,
`Canada` 4.012 …), 45.008 plain NOUN kleingeschrieben (keine Review-Klasse; nur Junk-Subscan).
Der Bestand ist bereits von D-570 (26.897 Namen raus) und D-574 (4.286 `NOUN,PROPER_NOUN` →
`NOUN,OTHER`; china/ottoman/sir bleiben klein, 214 Always-Capital-Exceptions) vorgereinigt —
die Runde ist deren saubere Fortführung, nicht ein zweiter D-570.

- **Schilde (§3.2 des de-Plans, en-Fassung):** `dictionaries/en/wiktionary_nouns.tsv` als
  Nomen-Schild; das **D-574-Entscheidungskorpus** (`scratchpad/d574_m7_review.tsv`,
  `scratchpad/d570_m11_review.tsv`) als kuratierte Liste; Attestation aus
  `app/src/main/assets/en/bigram.tsv` und den `COLLOQUIAL_FLOORS` des Gates. Die Lemma-Spalte
  wird **bewusst nicht als Schild benutzt** (Mischformat + kaputte Links, §1.1 — sie würde die
  Runde vergiften).
- **Standard-Schicksal Unbelegtes:** PROPER_NOUN-Retag, nie der Drop (D-610-Grundsatz). Drops nur
  mit Evidenzklasse (Mojibake/Fragmente, EN-Flexions-Artefakte ohne Stammzeile, Abkürzungs-Lookalikes
  retaggen statt droppen — CD/DVD/XML-Präzedenz). Heute **verhaltenneutral** (nounLike behandelt
  NOUN und PROPER_NOUN identisch) — der Gewinn ist Chip-Rausch-Schwanz plus die Voraussetzung
  für einen späteren Kurven-Split (D-611-Analog), der **nicht** Gegenstand dieses Plans ist.
- **Verfahren/Gates:** Census-Skript nach `scratchpad/d610_census.py`-Präzedenz (Seed
  festhalten), Review-Liste chip-approved vor jedem Apply (Hausregel), Apply über das
  `dictionaries/clean_dict.py`-Muster (R6/R7/R8-Präzedenz), Follow-ups mitzieherisch: orphaned
  lemma links in gedroppte Köpfe, sibling-bigram hygiene (Gate prüft mit), neue cost-1-Paare
  durch Casing-Renames → curated-Confusables-Waiver. Vorher = Nachher in
  `EnglishDictionaryQualityEvaluationTest` ist das erwartete Ergebnis (Verhaltenneutralität wird
  gemessen, nicht behauptet).

### 2.2 Runde 2 — D-616.2: Q07/en (Individuelle Fixes, individuell, core)

Die Klasse, die der Nutzer selbst als „nur bei intensiver Benutzung abhakbar“ beschrieben hat.
Guide Q07: missing words, Frequenz-Bumps, die eine echte Kollision heilen, confirmed-noise
Entfernungen — **eine Buchung pro Sprache**, Fixes akkumulieren.

- **Intake-Format** (scratchpad, `d616_usage_log.md`-Präzedenz): je Fund *getippt / bekommen /
  erwartet + Kontext (App-Feld, Satz)* — drei Zeilen reichen, die Auswertung macht die Runde.
- **Nutzungsphase:** intensive EN-Benutzung über das aktuelle Credits-Fenster hinaus; alles, was
  der Nutzer im Alltag stolpert, landet im Log. Kein Zeitdruck von dieser Runde aus.
- **Triage-Runde:** jeder Fix mit Wegwerf-Diagnosetest gegen die echten Zahlen (§481-Präzedenz);
  Frequenz-Setzungen nur nach QWERTY-Nachbarn-Check gegen `CorrectionConfidence`'s
  Live-Ratio-Mathematik (die 50x–70x-Marge der bestätigt-schlechten Fälle).
- **Buchung:** Q07/en `x` — genau der Commit, in dem der Basis-Hinweis erlischt.

## 3. Phase B — die strukturellen Klassen (auf deutsches Score-Niveau)

Nicht-Core, also kein Basis-Druck — aber es sind die größten verbleibenden Punkte (4 + 2 + 5),
und Q06/Q04 hängen an Q03.

### 3.1 Runde 3 — D-616.3: Q03/en (Lemma-Verknüpfung + POS-Fundament, übertragbar)

- Format-Entscheidung dokumentieren (unlinkiert = eigenes Lemma, de-Präzedenz, §1.1) und die
  M12-Audit-Notiz („3 Spalten“) korrigieren.
- **Link-Qualität:** die ~560 Präfix-Mismatch-Zeilen einzeln prüfen; die kaputte Klasse
  (`did→de`, `has→ha`, `his→hi`, `had→get`) auf die echten Lemmata reparieren (`did→do`,
  `has→have`, `his→he`, `had→have`), die legitime Irregularia-Klasse kuratiert halten.
- Collision Rule (nie eine Form unter anderem POS überschreiben) und die Multi-Word-Shape-Checks
  des Guide Q03 gegen echte Rohdaten bestätigen — jede Übernahme wird verifiziert, nie angenommen
  (D-447/D-441/D-448-Präzedenz).

### 3.2 Runde 4 — D-616.4: Q06/en (Lemma-Spalten-Reparatur, übertragbar, braucht Runde 3)

`dictionaries/lemma_check.py` + `lemma_repair.py` über die gesamte Spalte: Ketten auf die tiefste
Wurzel flatten, Zyklen auflösen (Richtung durch echte Attestation, sonst dokumentiertes
Drop-to-Fail-Open, D-468-Präzedenz); word/frequency/POS-Spalten byte-identisch.

### 3.3 Runde 5 — D-616.5: Q04/en (Paradigma-Vervollständigung, übertragbar, hoher Aufwand)

- **Scope-Entscheidung zuerst** und an den Nutzer gesurfacet: „complete existing lemmas only, no
  vocabulary growth“ (§322/D-322-Präzedenz: das Bulk-Import-Rejekt) — strukturelle
  Schnittentscheidungen werden nie geraten (D-450-Präzedenz).
- **Quellen-Census:** was deckt der D-422-Mint (§322-Konvention, Median-Ratio) für die verlinkte
  Hälfte bereits ab, wo steht der Rest (die 3-Spalten-Hälfte)? Ratio-Sanity-Checks je Guide Q04 —
  ein unmögliches Ratio ist ein gefundener Bug, keine Zahl zum Ausliefern.
- Completion mit Floors aus den kalibrierten Ratios + Collision Rule; Review-Liste vorher.

## 4. Tests, Gates und die en-Deployment-Kette (je Datenrunde identisch)

**Gates/Vorher-Nachher:** `python dictionaries/quality_gate.py app/src/main/assets/en/dict.tsv
--lang en` (Basis-Checks + D-575-Denylist + D-571-Kontraktions-Floor + D-591-Colloquial-Floors),
`python dictionaries/confusables_scan.py` (0 stille Paare außerhalb der gebündelten Blacklist,
D-573-Invariante), `EnglishDictionaryQualityEvaluationTest` Vorher = Nachher (außer die Runde
heilt bewusst einen Fall), Veto-Victim-Census innerhalb
`dictionaries/en/veto_victims_whitelist.txt`, volle Suite grün.

**Bump-Discipline (§7c Regel 6, en-Variante — Reihenfolge im selben Commit):**

1. Ledger **zuerst**: en-Zelle `x` setzen, `python dictionaries/quality_score.py --check`.
2. `dictionaries/en/version.txt` 6 → 7 … **und** `DictionaryLoader.BUNDLED_DICTIONARY_VERSION`
   im selben Schritt mitziehen (D-578-Lektion: ohne Reseed erreicht die Änderung keine Installation;
   `DeploymentPinsTest` pinnt die Gleichheit).
3. `LanguagePackCatalog`: `BUNDLED_ENGLISH_QUALITY` und `BUNDLED_ENGLISH_CORE_MISSING` im selben
   Commit (beide vom `PackQualityLedgerTest` gegen die TSV-Ableitung gepinnt).
4. `python dictionaries/en/build_en_dict.py` als Verify-Schritt (druckt den sha256 fürs
   Release-Notes).
5. Docs je Runde: History-Sektion, Progress-Eintrag, Plan-Header-Stempel.

Die Punktestände je Runde: 27 → **31** (Q18) → **32** (Q07, Basis-Hinweis erlischt) → **36**
(Q03) → **38** (Q06) → **43** (Q04).

## 5. Chip-Liste — Punkt für Punkt

### Runde 1 — Q18/en (übertragbar, core, 4 Punkte)

- [x] Census-Skript (`scratchpad/d616_q18_census.py`, d610_census-Präzedenz): 8.518 plain-NOUN-Zeilen
  (großgeschrieben) in 16 Klassen klassifiziert, Junk-Subscan des lowercase-Bandes (Clean-Befund), Seed 616
- [x] Schilde kuratieren: `dictionaries/en/wiktionary_nouns.tsv` + D-574/D-570-Entscheidungskorpus +
  bigram/Colloquial-Attestation; Lemma-Spalte explizit **nicht** als Schild
- [x] Review-Liste (Standard: RETAG PROPER_NOUN; Drops nur mit Evidenzklasse) chip-approved
  → `scratchpad/d616_q18_review_list.md`: 936 KEEP / 7.582 RETAG / 0 Drops, Nutzer-Go 2026-12-01
- [x] Apply über clean_dict-Muster + Follow-ups (orphaned lemma links, bigram hygiene,
  neue cost-1-Paare → curated waiver) — assert-geprüft: 7.582 Zeilen, Lemma byte-identisch
- [x] Gates grün: `quality_gate.py --lang en`, `confusables_scan.py`, Evaluation-Test Vorher = Nachher,
  build_en_dict VERIFY (sha256 290fb79d...), volle Suite grün
- [x] Ledger Q18/en `x` (27 → 31) + `quality_score.py --check` + `PackQualityLedgerTest`
- [x] Deployment (Nutzer-Vorgabe: kein Bump/APK, Commit ohne Push): `BUNDLED_ENGLISH_QUALITY` 31,
  `BUNDLED_ENGLISH_CORE_MISSING` → {Q07} im selben Commit; version.txt/Reseed **bewusst geparkt**
  (Abschluss-Reseed-Runde vor dem nächsten Release, D-578-Lektion im Kopf behalten)
- [x] Docs: History §618, Progress D-616, Plan-Header-Stempel

### Runde 2 — Q07/en (individuell, core, 1 Punkt) — **der Basis-Ausstieg, per Nutzer-Entscheidung als `n` geschlossen (§621)**

- [x] Intake-Format anlegen (getippt / bekommen / erwartet + Kontext) — `scratchpad/d616_r2_usage_log.md`
- [x] Nutzungsphase: intensive EN-Benutzung, jedes Alltags-Stolpern ins Log — **durch
  Nutzer-Entscheidung 2026-12-03 beendet: EN wird nur selten genutzt, die Nutzungsphase kann die
  individuellen Funde nie liefern**
- [x] Triage-Runde: jeder Fix mit Diagnosetest + Nachbarmarge-Check (Guide Q07) — Werkzeug stand
  bereit (`scratchpad/d616_r2_diagnose.py`); ohne Funde keine Triage-Objekte
- [x] Ledger Q07/en **`n` statt `x`** (Fall in der Klassen-Sektion Guide Q07 dokumentiert, §621) +
  Deployment-Kette — **`BUNDLED_ENGLISH_CORE_MISSING` → leer, Basis-Hinweis erlischt
  (Minimum-Ziel per Entscheidung erreicht)**; en bleibt 35, `n` → `x` offen für künftige Funde
  (Intake-Log bleibt liegen); Deckel bis auf Weiteres 42:44 statt 43:44 (dokumentiert, akzeptiert)

### Runde 3 — Q03/en (übertragbar, 4 Punkte)

- [x] Format-Entscheidung dokumentiert (unlinkiert = eigenes Lemma, de-Präzedenz; nichts
  umformatiert — 45.307 × 3 / 43.437 × 4 gemessen) + Audit-Notiz „3 Spalten" als Mischformat
  korrigiert (§620)
- [x] Link-Zensus: alle 560 Präfix-Mismatch-Zeilen einzeln gegen die Wiktionary-Rohdaten gerichtet
  (`scratchpad/d616_r3_census.py`/.tsv, seed-frei deterministisch, Stichproben im Ausdruck); kaputte
  Klasse repariert (`did→de`→**do**, `has→ha`→**have**, `his→hi`→**he**, `had→get`→**have** + die
  Kopfzeilen-Familien cum/ye/fee), Irregularia kuratiert gehalten — Bilanz: **15 R / 42 U / 504 K**
  (`scratchpad/d616_r3_decisions.tsv`, Validierung PASS), 0 Drops; benanntes Residual: 2.343
  Prefix-OK-Links nicht roh-bestätigt → Runde 4 (Q06)/Mint-Sweep
- [x] Collision Rule (es wird keine Zeile geschrieben — nur Spalte 4 von 57 Zeilen; 0 dangling /
  0 Selbst-Links / 0 Chains nach Apply) + Multi-Word-Shape-Checks (0 Whitespace, 0 Slash; cc:d →
  cc und WiFi-ing/barista-ing dokumentiert) gegen echte Rohdaten verifiziert
- [x] Ledger Q03/en `x` (31 → **35**, §619-Abweichung solange Q07 offen) + Deployment-Kette:
  `BUNDLED_ENGLISH_QUALITY` 35, `BUNDLED_ENGLISH_CORE_MISSING` hält {Q07}; version.txt/Reseed
  geparkt auf 6; Suite grün (4.226, 0 Fehler); Commit ohne Push

### Runde 4 — Q06/en (übertragbar, 2 Punkte, braucht Runde 3)

- [x] `lemma_check.py`/`lemma_repair.py`: Ketten flattening, Zyklen auflösen, andere Spalten byte-identisch
  — verifizierter No-Op (§622): 0 Selbst-Links / 0 Zyklen / 0 Chains über alle 43.395 Links, Repair-Dry-Run
  0 Änderungen; D-468 hat en 2026-09-17 bereits geflattet (2.496 Zeilen, 0 Zyklen — chains only), Runde 3
  keine strukturellen Defekte (Vor-R3 ebenfalls 0/0/0); Asset byte-identisch (sha256 ac8d18e1... reproduziert)
- [x] Ledger Q06/en `x` (35 → **37** — korrigiert gegen den vor Runde 2 geschriebenen Chip „36 → 38": Q07/en
  wurde als `n` gebucht, ein `n` bucht nichts) + Deployment-Kette: `BUNDLED_ENGLISH_QUALITY` 37,
  `BUNDLED_ENGLISH_CORE_MISSING` bleibt leer (Q06 non-core), quality_score --check grün, Pin-Tests grün

### Runde 5 — Q04/en (übertragbar, 5 Punkte, braucht Runde 3)

- [x] Scope-Entscheidung surfacen: complete-existing-lemmas-only (D-322-Präzedenz) — bestätigt
  (question-Werkzeug 2026-12-03; dazu die korrigierte Buchungs-Arithmetik 37 → 42)
- [x] Quellen-Census: D-422-Mint-Abdeckung vs. Rest; Ratio-Sanity-Checks — bestanden:
  0,4071/0,4841/0,0667 reproduzieren §368 exakt (+0/+0/+1 %, de-Familie 0,355/0,417), kein Bug;
  Abdeckung gemessen (Lemmata 28.579/6.930/931, Formen vorhanden 26.403/27.050/1.799), die
  3-Spalten-Hälfte: 30.149 case-exakt in den Quellen, 15.200 außerhalb (source-limited, Regel 4)
- [x] Completion mit Floors + Collision Rule, Review-Liste vorher — `scratchpad/d616_r5_review_list.md`:
  In-Scope 333 (3-Spalten-Lemmata; die 1.103 Form-an-Form-Kandidaten per Scope ausgeschlossen —
  sie würden Runde 4s verifiziert flache Lemma-Spalte re-verketten), **76 MINT / 247 SKIP** in 11
  dokumentierten Klassen, Nutzer-Go 2026-12-03; Confusables-Vorabcheck mit echter Scanner-Formel
  (13 Paare ≥ 0,70 → 10 Mints verworfen, mane→mans als Ernstfall)
- [x] Ledger Q04/en `x` (**37 → 42** — Korrektur gegen den vor Runde 2 geschriebenen Chip
  „38 → 43": Q07/en wurde als `n` gebucht, ein `n` bucht nichts) + Deployment-Kette:
  `BUNDLED_ENGLISH_QUALITY` **42**, `BUNDLED_ENGLISH_CORE_MISSING` bleibt leer (Q04 non-core);
  Apply 88.744 → **88.820** (+76: 59 NOUN,OTHER inkl. 17 Akronym-Plurale / 9 VERB / 8 ADJECTIVE),
  append-only byte-prefix, Gates grün (BUILD VERIFY sha256 6ec7e333...); version.txt/Reseed
  **durch Nutzer-Entscheidung 2026-12-03 vom Park geholt**: 6 → 7 als eigener Bump-Commit
  (D-610-Präzedenz) nach diesem Commit

**Erreicht nach Runde 2:** nicht mehr „Basis". **Erreicht nach Runde 5:** **42:44** (die
Chip-Arithmetik „43:44" stammte aus der Zeit vor Runde 2s `n`-Entscheidung — ein `n` bucht
nichts) — die strukturelle Restdifferenz ist Q17/en = `n` (nie buchbar), kompensiert durch
en's Q05 (2), das de nie bucht; näher am Deutschen geht es für en strukturell nicht.

## 6. Abnahme (Gerät)

Nach Runde 2: EN-Tippen im Alltag ohne die gefundene Fix-Klasse; built-in-Zeile der
Sprachpakete-Ansicht ohne Basis-Label (`v7 · Q32`-Form je nach Runde). Nach Runde 5:
Kontraktionen, Register-Floors und die Q18-Retag-Klasse unverändert (getippte Namen erscheinen
weiterhin als Chips), Diagnose-Log ohne neue Still-Korrekturen.

## 7. Anschluss-Themen

- **D-611-Analog für en** (Noun Curve Split): erst nach Q18/en und de's eigener Phase 2 — bewusst
  nicht in diesem Plan.
- **Rest-Rollout des Ledgers** nach der M12-Handoff-Reihenfolge (el → es → fr …): jede offene
  en-Zelle ist hier abgehakt, danach ist en die Referenz-Spalte neben de.
- **Q13 ro/uz** (M12-Audit-Beobachtung): in deren eigenen Rollout-Runden verifizieren — hier
  bewusst nicht angetastet.
