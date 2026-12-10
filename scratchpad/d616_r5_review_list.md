# D-616.5 (Q04/en) — Review-Liste: Paradigma-Vervollständigung (Wortfamilien), gebündeltes Englisch

Stand: 2026-12-03 · Census + Scope + Entscheidungs-Tabelle report-only, **Apply/Buchung noch
nicht gefahren**. Hausregel: Review-Liste vor jedem Sweep — diese Datei ist das Runden-Artefakt.
Abhängigkeit erfüllt: Runde 4 = **ff8c070d** steht im Log (dazu Runde 3 = 66df8d14,
Runde-2-Close-out = 708c88f2). Nutzer-Go zum Scope (complete-existing-lemmas-only) und zur
Buchungs-Arithmetik (37 → 42) bereits erteilt (question-Werkzeug, 2026-12-03); dieses Go
deckt den **Apply** ein — gebucht wird erst nach erneuter Bestätigung dieser Liste.

## 1. Quellen-Census: was der D-422-Mint abdeckt, wo der Rest steht

`app/src/main/assets/en/dict.tsv`: **88.744 Zeilen = 45.349 × 3-spaltig + 43.395 × 4-spaltig**
(43.437 minus Runde 3s 42 Unlinks — Differenz exakt aufgeklärt; 0 Case-Duplikate).

**Ratio-Sanity je Guide Q03/Q04 — bestanden, kein Bug:** die Median-Ratios auf dem heutigen
Bestand rekallibriert (`scratchpad/d616_r5_census.py`, exakte Matches, Invarianten raus):

| Wortart | heute (n) | D-422-Record (§368) | de §322 | Abweichung |
|---|---|---|---|---|
| Noun | **0,4071** (n=26.403) | 0,407 (n=9.782) | 0,355 | **+0,0 %** |
| Verb | **0,4841** (n=27.050) | 0,484 (n=14.202) | 0,417 | **+0,0 %** |
| Adjective | **0,0667** (n=1.799) | 0,066 (n=271) | — | **+1,0 %** |

Alle drei im Familie-Band (deutscher Cross-Check inklusive); kein unmögliches Ratio, nichts
auszuliefern. Die Verteilungen sind robust (p25/p75 eng, p90/max mit Ausreißern — genau
deshalb median, nicht mean).

**Mint-Abdeckung (Lemma exakt in dict.tsv):** Nouns 28.579 / Verbs 6.930 / Adjectives 931
Lemmata matched; deren Formen zu **26.403 / 27.050 / 1.799** Paaren bereits present (der
D-422-Mint hat die Masse). Case-Kollisionen (D-CASE-GUARD-Skips) bleiben ausgeschaltet:
5.442 / 977 / 113 Lemmata nur case-insensitiv vorhanden — konservativ weiter geschlossen.

**Der Rest (die 3-Spalten-Hälfte, 45.349):** 30.149 Zeilen sind case-exakt in den
committeten Wiktionary-Extrakten (Lemma/Form/Prep), **15.200 stehen außerhalb** der Quellen
(Wikipedia-Korpus-Bestand — für diese liefert die Quelle keine Paradigmen; source-limited,
Guide-7c-Regel 4). Unmatched-Lemmata der Tabellen (188.123 Nouns u. a.) sind per Scope
kein Kandidat: kein Vokabular-Wachstum.

## 2. Scope-Anwendung: complete-existing-lemmas-only → nur 3-Spalten-Lemmata

1.436 mint-fähige Kandidaten im Census-Replay (Merge-Logik zeilengenau wiederspielt:
D-CASE-GUARD, Kollisionsregel, Invarianten-Skips, Merge-Präzedenz nouns→verbs→adjectives).
Davon hängen **1.103 an 4-Spalten-Form-Lemmata** (die „-ings"-Kette: otherings, secondings,
havings, lawings, ables …). Die scheiden **per bestätigter Scope-Definition aus**: unlinkiert
= eigenes Lemma (de-Präzedenz, plan §1.1) — ein verlinktes Row ist eine *Form*, kein Lemma.
Ein Form-an-Form-Mint würde zudem genau die Ketten re-erzeugen, deren Abwesenheit Runde 4
(Q06/en) als verifizierten No-Op gebucht hat (lemma_check 0/0/0). **In-Scope: 333
Kandidaten** an 3-Spalten-Lemmata (`scratchpad/d616_r5_scope.tsv`).

## 3. Die 333 — Wort-für-Wort-Entscheidungen (D-568-Review-Disziplin)

Vollständig klassifiziert (`scratchpad/d616_r5_decisions.tsv`, UNCLASSIFIED-Assert = 0):
**76 MINT / 247 SKIP**, jede Zeile mit Klasse und Floor `max(1, round(freq × ratio))`.

### MINT — 76 Zeilen (Asset 88.744 → 88.820, Append am Tail, Merge-Konvention)

| Klasse | Zeilen | Die Formen (Lemma@Floor) |
|---|---|---|
| Noun 59 | 59 | AIs(AI@258), coopers(cooper@252), KBs(KB@120), goths@113, aquatics@105, ems@72, sims@71, tans@70, ASUs@68, barks@57, braves@53, ums@47, fletchers@46, dominos@43, subterraneans@34, PLAs@30, billings@28, AMIs@26, URIs@23, maroons@22, shams@22, salines@21, jutes@19, gentes@16, airways@13, modi(modus@13), AOs@12, GAAs@11, LOIs@11, EOs@10, IBAs@8, boas@8, ASIs@7, chargers@7, debs@7, capers@6, expendables@6, oblates@5, afterthoughts@4, cholos@4, folles@4, frits@4, idylls@4, longhorns@4, ACIs@3, GRUs@3, SAAs@3, diamondbacks@3, docklands@3, wobblies@3, œuvres(œuvre@3), AGIs@2, CRIs@2, bridegrooms@2, inklings@2, megara(megaron@2), oilers@2, stooges@2, terrapins@2 |
| Verb 9 | 9 | smithed(smith@1001), vanning/vanned(van@771), leafs(leaf@186), pottering/pottered(potter@167), miced(mic@28), keeling(keel@22), hemming(hem@10) |
| Adjective 8 | 8 | kinder@118, wilder@92, iller@59, hipper@43, pinker@21, balder@9, messier@1, tangier@1 |

Klassen-Inhalt: (a) genuine Plurale realer Nomina inkl. der echten lateinisch/griechischen
Plurale (modi, tali, folles, gentes, familiae, megara, œuvres), (b) **Akronym-Plurale**
(D-570 keep class 2 + R3s acronym-plural keep class; 17 Stück), (c) echte Verbformen
aktueller Verwendung (mans/manning fallen unten raus — smithed, vanning/vanned, leafs,
pottering/pottered, miced, keeling, hemming), (d) standardmäßige Komparative
(Monosyll-Regel bzw. y→ier; kinder, messier, wilder, iller, hipper, pinker, balder, tangier).
Jede Zeile gegen die committeten Roh-TSVs verifiziert (R3-Ground-Truth-Disziplin).

### SKIP — 247 Zeilen in 11 dokumentierten Klassen

| Klasse | n | Begründung + benannte Beispiele |
|---|---|---|
| SKIP-nonword | 105 | Dokumentiert, aber Nicht-Wort/misspelling-Grade: bornt, bornin, wifes (≠ wives!), previouses, chesses, pures, deads, hahaing/hahaed, gooding/gooded, newing/newed, wrighten, beared, funned, genociding … |
| SKIP-closed | 59 | D-568s Funktionswort-Klasse (Re-Mint des Entfernten): ands@292626, ins@274805, ases@95354, ons/oning/oned@77270, thats@74877, withs@71461, atting/atted@46729, thises@31254, weres@33668, theys/theying/theyed, buts, whos, betweens, afters, unders, hims, thems, befores, shes, whats, musts, justs, des, despites, acrosses, yous, vias, beyonds, nors, oughts, stiller, whyed/whying, outsided/outsiding, cumming … |
| SKIP-marginal | 36 | Echte, aber ohne Tastatur-Wert-Marge: imperials, morales, invincibles, enders, demis, lars, talas, borts, raws, continentals, ultimates, silvers, redding, differenced, nutting, rayed/raying, sored/soring, grimes … |
| SKIP-namemint | 22 | Namens-Flexionen werden nie gemintet (D-570 fing Mussolinier/Mussoliniest als Junk): Berlins@873, Sams, Lucas, Capcoms, Augustins, Aves, Frenched/Frenches/Frenching/Frencher/Frenchest, Greeking/Greeked/Greeker/Greekest, Dutch…, Yankeed/Yankeeing |
| SKIP-nonstandard | 13 | Unstandardmäßige Komparativ-Formation (analytic „more X" ist der Standard): moderner@786, specialer/specialest, golder/goldest, chief er, basser/bassest, oranger/orangest, righter, maler, leeter |
| SKIP-confusables | 10 | **13 neue stille Paare ≥ AGGRESSIVE-Bar 0,70** gegen echte Bestands-Wörter — der Ernstfall **mane(22) → mans(3200)** ist D-330-dein/seins exakte Gestalt; weiter: mags/kans→mans, uds/ies→ids, gods→yods, seats→sears, tanks→yanks, talk/tall→tali, denominations→renominations, Baltic→Baltis, familiar→familiae. Drop statt Waiver — „a missed completion is a far safer failure" (D-CASE-GUARD-Philosophie) |
| SKIP-veto | 4 | Wären neue D-569-Veto-Victims (mint ≤ 20, de ≥ 300): Hanses@3, Maus@16, rotes@10, starker@10 |
| SKIP-d570 | 2 | **Dokumentierte D-570-Rücknahme wäre nötig** (§570 force-cap-Klasse „no lowercase row of its own"): united(108 — true freq ~10⁵, Kalibrierfalle), commons(4344). Beide als Q07-Material notiert (n → x bleibt offen) |
| SKIP-casingtrap | 2 | PROMs/OOPs: proms/oops existieren nicht kleingeschrieben — der Mint würde falsch-cased Surface für das Alltagswort erzeugen (D-613-Interaktion) |
| SKIP-inflated | 2 | Marginaler Lesart + Floor weit über echter Frequenz: reds@2298, federals@1582 |
| SKIP-568named | 2 | thees/theed — in §568 namentlich entfernt |

**Attestation:** bigram.tsv attestiert **keine** der 333 Formen (geprüft — die Tabelle ist
frequenzselektiv); die Quell-TSVs selbst sind die Attestation (kommitierte, qualitäts-
gefilterte Extrakte — R3-Ground-Truth-Präzedenz). Shape-Checks (R3-Präzedenz): 0 Whitespace,
0 Slash, 0 Apostroph-Mints.

## 4. Sondernotizen

- **Der D-568-Konflikt ist real und blockiert:** die Census-Spitze ist exakt §568s Entfernungs-
  klasse (ands war rank 5 bei 292.861). Das PINNED_TOP_25 in
  `EnglishDictionaryQualityEvaluationTest` würde den Re-Mint ohnehin rot lassen.
- **united/United fehlen im Korpus-Bestand** (D-570-dokumentiert); unites@28/uniting@118
  existieren. Kein Q04-Handle — Q07-Notiz (Intake-Log bleibt liegen).
- Kein Test pinnt die Row-Count; die Evaluation-Test-Pins (top-25, D-567/D-569/D-573/D-591/
  D-574) bleiben unberührt: max. Mint-Floor 1.243 (ids) … nach den Confusables-Drops
  **smithed@1001** ≪ rank-25-Frequenz 76.777.

## 5. Gates — Vorher-Baseline (heute gemessen)

| Gate | Vorher |
|---|---|
| `quality_gate.py --lang en` | **PASS** (Typability 0, Bigram-Hygiene clean) |
| `confusables_scan.py … qwerty` | nur chip-offer-only-Paare < 0,75 + die 7 AUTO-Paare, alle in der Blacklist → **0 stille Paare außerhalb** |
| `build_en_dict.py` | **BUILD VERIFY PASS**, sha256 **ac8d18e1…** (R3-Record reproduziert), 88.744 rows |
| `quality_score.py --check` | ledger OK |
| Veto-Victim-Census | 43/70 Whitelist-Wörter, keine neuen |

## 6. Apply-/Buchungs-Plan (nach Go, ein Commit, kein Push, kein Bump, kein APK)

1. **Apply** (`scratchpad/d616_r5_apply.py`): 76 Zeilen ans Tail anhängen (word, floor,
   POS-Tag je Wortart, Lemma-Link; Append ohne Re-Sort — §322/D-422-Konvention), mit
   Asserts: 88.744 → **88.820** Zeilen, 0 Case-Duplikate, 0 dangling Links, 0 Selbst-Links,
   Confusables-Pre-Check = 0 neue Paare ≥ 0,70, Veto-Assert, Quellen-Assert (jede Form in
   ihrer Roh-TSV-Zeile).
2. **Ledger FIRST im Commit**: Q04/en `-` → `x`, `quality_score.py --check` grün; **im selben
   Commit** `LanguagePackCatalog.kt`: `BUNDLED_ENGLISH_QUALITY` 37 → **42** + Kommentar
   (v6 · Q42, D-616.5-Zeile), `BUNDLED_ENGLISH_CORE_MISSING` bleibt `emptySet()` (Q04
   non-core — kein Edit).
3. Gates erneut: quality_gate (PASS), confusables_scan (0 neue stille Paare),
   build_en_dict (VERIFY + neuer sha256 fürs Release-Notes-Record), quality_score --check.
4. Fokus-Tests: `PackQualityLedgerTest`, `DeploymentPinsTest`,
   `EnglishDictionaryQualityEvaluationTest`; danach volle Suite via gradlew
   (`JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`).
5. **Nutzer-Vorgabe (alle Runden):** version.txt bleibt **6**, BUNDLED_DICTIONARY_VERSION
   bleibt **6**, kein Reseed, kein APK.
6. Docs: History **§623** (nächste freie Nummer, Stand §622), Progress D-616 Runden-5-Zusatz,
   Plan-Status-Header + Runde-5-Chips stempeln (mit korrigierter Arithmetik 37 → 42).
7. Commit ohne Push (`git commit -F scratchpad/d616_r5_commit_msg.txt`); scratchpad bleibt
   untracked.

## 7. Endstand nach diesem Go

**en 42 : de 44** — die strukturelle Restdifferenz ist Q17/en = `n` (3, nie buchbar) abzüglich
en's Q05 (2), das de per Konstruktion nie bucht; näher am Deutschen geht es für en strukturell
nicht (Deckel 42:44 seit §621 dokumentiert). Danach ist der Plan textuell am Ziel — die
**geparkte Abschluss-Reseed-Runde** (version.txt/BUNDLED_DICTIONARY_VERSION 6 → 7 + APK,
D-578-Lektion) bleibt als eigene Runde nach allen 5 Chips stehen.
