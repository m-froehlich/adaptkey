# D-616.3 (Q03/en) — Review-Liste: Lemma-Verknüpfung + POS-Fundament, gebündeltes Englisch

Stand: 2026-12-03 · Census + Entscheidungen report-only, **Apply noch nicht gefahren**.
Hausregel: Review-Liste vor jedem Sweep — diese Datei ist das Runden-Artefakt. Der Apply
(committed) folgt erst nach dem Nutzer-Go **und** nachdem der Commit von Runde 2 (Q07/en)
im git log steht (Abhängigkeitsregel des Plans; Stand dieser Liste: Runde 2 ist noch nicht
committed, HEAD = 4a2e668e = Runde 1).

## 1. Bevölkerung, Format-Befund und die M12-Korrektur

`app/src/main/assets/en/dict.tsv` (88.744 Zeilen): **45.307 Zeilen 3-spaltig** (Wikipedia-Korpus-
Grundbestand), **43.437 Zeilen 4-spaltig mit Lemma-Link** (D-422-Wiktionary-Merge). Der
M12-Audit-Satz „en hat kein Lemma-FORMAT (3 Spalten)" ist damit **falsch und wird in der
Runden-Doku korrigiert**: en hat ein Mischformat wie de (99.174 × 3 / 84.021 × 4). Die
Format-Entscheidung dieser Runde: **unlinkiert = eigenes Lemma** (de-Präzedenz D-467/D-468) —
es wird **nicht** auf 4 Spalten umformatiert; Unlinks (siehe U) sind die gezielte Umkehr-
Operation und machen eine Zeile bewusst 3-spaltig.

Link-Integrität über alle 43.437 Links (Zensus, `scratchpad/d616_r3_census.py`):
0 dangling (exakte Caseweite, 0 fold-only), 0 Selbst-Links, 0 Zyklen, **0 Chains** — der
Bestand ist strikt One-Hop, der deepest-root-Konvention entsprechend, die die App auch
fährt (`lemmaFamilyRanking` löst genau einen Hop auf).

Mismatch-Population (Präfix-Regel, 3 Zeichen): **560 Zeilen** (42.877 Links teilen den
Präfix). Bandverteilung: 150 / 151 / 43 / 74 / 32 / 110 (von <12 bis ≥500). Jede der 560
Zeilen ist einzeln gegen die Rohdaten gerichtet — der Beurteilungsmaßstab sind die
kommittierten Extrakte `dictionaries/en/wiktionary_{verbs,nouns,adjectives}.tsv` (die
Merge-Pipeline linkt eine Form auf den Eintrag, der sie beansprucht; Guide Q03: jede
Übernahme verifiziert, nie angenommen).

**Woher die kaputte Klasse kommt (Rohdaten-Befund):** die Extraktion enthält echte
Wiktionary-Junk-Einträge, deren „first hit wins" im Merge-Zeitalter den Zuschlag bekam —
das Verb-Eintrag-Junk `de` (formen diz/dein/did/dyun), `got` (formen got//had//), das
Nomen `ha` (plural has), `hi` (plural his), das Verb `fee` (formen fees/feeing/feed/feed),
sowie Regularisierungs-Einträge, deren Lemma selbst eine Form ist (`grew`, `spoke`, `lit`,
`sang`, `felt`, `teeth`, `trod`, `drove`, `slew`, `flier`, `woke`, `woken`, `bought`, `mice`).
Die heutigen Links sind das Fossil dieser Läufe; das heutige `merge_wiktionary.py` (mit
D-CASE-GUARD) würde vieles anders schreiben — die Rohdaten sind der Maßstab, nicht die
Fossile.

## 2. Der Q03/en-Standard (Reparatur bis zur Root, de-Präzedenz)

- **R — REPAIR** (Spalte 4 umschreiben): die Form gehört zu einem Paradigma, dessen Root-Zeile
  ein anderer ist als der aktuelle Ziel-Link. Homograph-Kollisionen zählen zum **echten
  englischen Paradigma**, nie zum Junk-Eintrag. Ziel ist immer eine **unverlinkte Root-Zeile**
  (Pipeline-Konvention: direkt bis zum deepest root — im Großband messbar, daher 0 Chains).
- **U — UNLINK** (Spalte 4 entfernen → eigene Zeile wird eigenes Lemma): zwei Gestalten —
  **U-Kopf**: eine echte Kopfzeile (selbst Lemma eines Nomens/Verbs/Adjektivs), deren fremder
  Link von einem Junk-Eintrag stammt (`feed→fee`, `come→cum`, `yes→ye`, `felting→feel`,
  `teething→tooth`, `dubious→automatic`); **U-Mint**: ein kein-englisches-Wort-Regularisierungs-
  Mint, dessen einziger Claimant eine Junk-Lemma-Form-Zeile ist und dessen Kette in eine
  **echte** Familie hängt (wird entgiftet; die Zeile selbst bleibt — kein Drop, word/freq/POS
  byte-identisch, D-610-Grundsatz).
- **K — KEEP** (roh-bestätigt, dokumentiert): echte Irregularia (`is→be`, `wrote→write`,
  `feet→foot`, `men→man`, `mice→mouse` …), Akronym-Plurale (`MPs→MP`, `OSes→OS` …),
  root-konsistente Intermediate-vs-Root-Links (`founded→find` via `found→find`,
  `bounds→bind` via `bound→bind`, `grounds→grind` via `ground→grind` …), Junk-interne
  Familien (`diz/dein/dyun→de` — die de-Familie ist selbst Junk, keine echte Familie wird
  verschmutzt) und dokumentierte Quirk-Keeps (`able→can` über die eigene forms-Tabelle des
  can-Eintrags, `utmost→utter`, `cc:d→cc`, `flier→fly`).

**Entscheidungsbilanz (561 Apply-Zeilen = 560 Mismatch + 1 Großband-Zeile `feed`):**

| Fate | Zeilen | Inhalt |
|---|---|---|
| **R** | **15** | Link umgeschrieben auf die Root des besitzenden Paradigmas |
| **U** | **42** | 6 U-Köpfe (`come`, `yes`, `feed`, `felting`, `teething`, `dubious`) + 36 U-Mints |
| **K** | **504** | 371 roh-bestätigte Paradigmen + 133 root-konsistente Intermediate-vs-Root |

Voller Entscheidungsstand je Zeile mit Rohdaten-Begründung:
`scratchpad/d616_r3_decisions.tsv` (Generierung: `scratchpad/d616_r3_decisions.py`,
Validierung: R-Ziele existieren und sind Roots, keine Selbst-Links, jede Zeigeränderung
auf einen U-Kopf gehört exakt zu ihrem R-Reparatur, Zeilenzahl unverändert 88.744 — **PASS**).

## 3. Die Reparatur-Liste (R, 15 Zeilen)

| Form | alt | neu | Rohdaten-Beweis |
|---|---|---|---|
| did | de | **do** | Junk-Verb `de` beansprucht did/dein/diz/dyun; echtes `do`-Entry beansprucht did |
| has | ha | **have** | Nomen `ha` beansprucht has als Plural (Junk-Lesung); echtes `have`-Entry (has/having/had/had) |
| had | get | **have** | Junk-Verb `got` beansprucht had; echtes `have`-Entry beansprucht had |
| his | hi | **he** | Nomen `hi` beansprucht his als Plural (Junk-Lesung); plan-benannte Reparatur aufs Possessiv-Kopfwort `he` (Pronomen liegen außerhalb der Extrakt-Buckets, raw-still) |
| came | cum | **come** | echtes `come`-Entry (comes/coming/come/came); `cum` ist der Junk-Claimant |
| comes | cum | **come** | dito |
| coming | cum | **come** | dito |
| comings | cum | **come** | Nomen `coming→comings`; Root von coming nach dessen Entlinkung ist come |
| fed | fee | **feed** | echtes `feed`-Entry beansprucht fed |
| feds | fee | **feed** | Nomen `fed→feds` (echter Plural); Root von fed nach Reparatur ist feed |
| yeses | ye | **yes** | echte `yes`-Entries (Verb + Nominal-Plural) |
| yessed | ye | **yes** | echtes `yes`-Verb-Entry |
| yessing | ye | **yes** | dito |
| feltings | feel | **felting** | Nomen `felting→feltings`; Root von felting nach dessen Entlinkung |
| teethings | tooth | **teething** | Nomen `teething→teethings`; Root von teething nach dessen Entlinkung |

## 4. Die Unlink-Liste (U, 42 Zeilen)

**U-Köpfe** (echte Kopfzeilen mit Fremd-Pointer): `come` (→cum), `yes` (→ye), `feed` (→fee,
Großband-Zeile — nötig als Root der fed/feds-Reparatur), `felting` (→feel), `teething`
(→tooth), `dubious` (→automatic, seltsames claimant-Entry ohne Paradigma).

**U-Mints** (kein englisches Wort; Kette in echte Familie; Zeile bleibt, Pointer weg):
grews/grewing/grewed (Junk-Verb `grew` → echte grow-Familie), lits/litting/litted
(Junk-Verb `lit` → light), sangs/sanging/sanged (Junk-Verb `sang` → sing), shooked/shooking
(→ shake; `shooks` selbst ist echter Plural — K), spoked/spoking (Junk-Verb `spoke` →
speak; `spokes` echter Plural — K), felted (→ feel; `felts` echter Plural — K),
teeths/teethed (→ tooth; echter Besitzer `teethe` hat keine Zeile), wokens/wokening/wokened
(Junk-Verb `woken` → wake), fliered/fliering (Junk-Verb `flier` → fly), droved/droving
(→ drive; `droves` echter Plural — K), slewed/slewing (→ slay; `slews` echter Plural — K),
blews, mices, dranks, wokes, woker/wokest (attestierte Comparatives gibt es: drunker/
drunkest bleiben K), boughts, trodded/trodding (→ tread; `trods`/`trod` echtes Dialkt-Nomen
— K), usings (→ use; `doings`/`goings` sind echte Wörter — K), SS (→ St; Abbrev-Claim
sprachlich verworfen, Plural von St wäre Sts).

## 5. Die Keep-Klassen (K, 504 Zeilen) — kuratiert, nicht pauschal

- **371 roh-bestätigte Paradigmen**: die legitime Irregularia-Klasse des Plans (`is→be`,
  `was→be`, `been/being→be`, `wrote→write`, `made→make`, `could→can`, `would→will`,
  `should→shall`, `might→may`, `more/most→many`, `people→person`, `its→it`, `men→man`,
  `feet→foot`, `teeth→tooth`, `mice→mouse`, `geese→goose`, `oxen→ox`, `wives→wife`,
  `gone→go`, `got→get`, `noed/noing/noes→no` (echtes Verb „to no") …) plus die
  Akronym-Plurale (`MPs→MP`, `TVs→TV`, `CDs→CD`, `IXes/OSes/MSes/PSes/UXes/CXes/TXes→…`,
  `Mesdemoiselles→Mademoiselle`, `Batswana→Motswana`, `Ivies→Ivy` …).
- **133 root-konsistente Intermediate-vs-Root**: die Form gehört zu einem Paradigma, dessen
  Kopfzeile selbst auf den aktuellen Ziel-Root zeigt — die Form ist also schon am deepest
  root (`founded/founding/founds/foundings→find` via `found→find`; `bettering/betters/
  bettered/bests/besting→good` via `better/best→good`; `worsting/worsts/worsted/worsteds→bad`
  via `worst→bad`; `bounds/bounded/bounding/boundings→bind` via `bound→bind`; `grounds/
  grounded/grounding/groundings→grind` via `ground→grind`; `saws/sawing/sawed/sawings→see`
  via `saw→see`; `felled/felling/fellings/fellest→fall` via `fell→fall`; `brokers/brokered/
  brokering/brokerings/broking→break` via `broker/broke→break`; `lefts/leftmost/lefter→leave`
  via `left→leave`; `spokes→speak` via `spoke→speak`; `beings→be` via `being→be`;
  `thoughts→think`, `agings→age`, `usings-Familie siehe U`, `doings/goings→do/go` …).
  **Lesarten-Kollision als dokumentierter Zustand:** die Kopfzeilen `found`, `better`,
  `best`, `worst`, `fell`, `bound`, `ground`, `saw`, `left`, `spoke`, `lit`, `felt`,
  `shook`, `tore`, `stole`, `drove`, `ate`, `dug`, `sat` tragen ihre Homograph-Lesung als
  Link (Meist-Lesung, roh-bestätigt) — ihre Familien folgen der Zeilen-Entscheidung; das
  zu ändern würde Hochfrequenz-Familien spalten und Chains bauen (gegen die Konvention).
- **Dokumentierte Grenzfälle:** `diz/dein/dyun/dizzed/dizzes/dizzing→de` (Junk-internal —
  die de-Familie ist selbst Junk; POS/Freq-Hygiene dieser Zeilen ist Material einer späteren
  Rausch-Runde, nicht von Q03); `able→can` + `abler/ablest→can` (Quirk-Keep über die
  can-forms-Tabelle; Root-konsistent); `utmost/utmosts→utter`; `cc:d→cc` (Shape siehe §6);
  `flier/fliers/fliest→fly` (Slang-Adjektiv-Entry); `Las→La`, `Ras→Ra` (Claimant-attestiert);
  `goner/gonest→go` (via `gone→go`); `drunker/drunkest→drink`; `slier/sliest`,
  `shier/shiest`, `wrier/wriest`, `drier/driest`, `icier/iciest` (attestierte Comparatives).

## 6. Collision Rule + Multi-Word-Shape-Checks (Guide Q03, gegen echte Rohdaten)

- **Collision Rule** („nie eine Form schreiben, die bereits unter irgendeiner POS existiert"):
  für diese Runde per Konstruktion erfüllt — es wird **keine Zeile geschrieben**, nur die
  4. Spalte von 57 bestehenden Zeilen umgeschrieben (15 R) bzw. entfernt (42 U + `feed`).
  Validiert in `d616_r3_decisions.py`: jedes R-Ziel existiert als Zeile und ist (im
  Zielzustand) eine unverlinkte Root; kein Selbst-Link; die Zeilenzahl bleibt 88.744.
  Die gemessene Merge-Pipeline bestätigt dieselbe Regel retrospektiv: 0 Selbst-Links,
  0 dangling im Bestand.
- **Multi-Word-Shape-Checks** (D-447-Whitespace, D-448-Slash; die Extraktion lehnt Formen
  mit Space/Apostroph grundsätzlich ab — `usable_form`): gemessen über alle 43.437 Links —
  **0 Whitespace, 0 Slash** in Wort- oder Lemma-Spalte. Bestand: 1 Doppelpunkt-Surface
  (`cc:d→cc`, roh-bestätigt über das cc-Verb-Entry; dokumentiertes Quirk-Keep) und 2
  Hyphen-Surfaces (`WiFi-ing`, `barista-ing` — Prefix-Band, nicht Mismatch; keine Aktion).
  Apostroph-Formen (`cc'd`, `OK'd` …) liegen im Prefix-Band und sind Q08/D-571-Territorium.
- **POS-Veto-Zensus** (report-only, keine Aktion): 558 Links mit disjunkten Tag-Mengen
  zwischen Form und Ziel (`proceedings→proceed`, `OKed→OK` …). Der Mechanismus mischt
  nie POS über den Lemma-Pointer (`lemmaFamilyRanking` liest nur Frequenz) — die Tag-Sätze
  der Formen bleiben maßgeblich. Kein Handlebedarf; als Beobachtung dokumentiert.

## 7. Bewusste Grenze: das Großband-Residual (dokumentiert, nicht Teil dieses Sweeps)

Von den 42.877 Prefix-OK-Links sind **40.534 roh-bestätigt (94,5 %)** und **2.343 nicht**
— dieselben Defekt-Gestalten (Intermediate-vs-Root, Mints wie `timeses/timesing/timesed→time`,
`knowns→know`, `writtens→write`, `seens→see`, `highers→high`, Junk-Claims wie
`hindered→hind`) und echte Kopfzeilen-Fremdlinks (`feed→fee` ist als einzige hieraus
in diesen Sweep gezogen, weil die fed/feds-Reparatur ihre Root braucht). Der Rest bleibt
**bewusst außerhalb** von Runde 3 (Hausregel: eine Wörterbuch-Runde nach der anderen),
liegt als benanntes Residual in `scratchpad/d616_r3_census.tsv` (Spalte/Befund im
Census-Ausdruck) und ist natürliches Material für Runde 4 (Q06, `lemma_check.py`/
`lemma_repair.py`) oder eine spätere Mint-Runde.

## 8. Apply-Plan (nach Go **und** Runde-2-Commit, ein Commit, kein Push, kein Bump, kein APK)

1. Apply-Skript (`scratchpad/d616_r3_apply.py`): genau die 57 Zeilen aus
   `d616_r3_decisions.tsv` — 15 × Spalte-4-Umschreibung, 42 × Spalte-4-Entfernung
   (inkl. der Großband-Zeile `feed`); word/freq/POS-Spalten byte-identisch; assert-geprüft
   je Zeile (alt erwartungsgemäß, Zielzustand aus der decisions-Datei).
2. Ledger **zuerst** im Commit: `Q03/en x` → en 32 → **36** (nach Runde 2;
   `python dictionaries/quality_score.py --check`); `LanguagePackCatalog.kt` im selben
   Commit: `BUNDLED_ENGLISH_QUALITY` 32 → **36**, `BUNDLED_ENGLISH_CORE_MISSING` bleibt
   **leer** (Runde 2 hat Q07 gebucht — die Ableitung per `quality_score.py` bestätigt
   vor dem Edit; die Sollwerte der Deployment-Pins sind also 36 / emptySet()).
3. Gates: `quality_gate.py --lang en`, `confusables_scan.py` (erwartungslos 0 — kein
   Casing-Rename, keine neuen stillen Paare), `EnglishDictionaryQualityEvaluationTest`
   Vorher = Nachher (Lemma-Links ändern keine Korrektur-Semantik; falls ein heilt, wird
   es bewusst dokumentiert), `build_en_dict.py` als Verify (druckt den neuen sha256),
   Fokus-Tests `PackQualityLedgerTest`, `DeploymentPinsTest`, dann volle Suite via
   gradlew mit `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`.
4. **Nutzer-Vorgabe (alle 5 Runden):** `dictionaries/en/version.txt` bleibt **6**,
   `DictionaryLoader.BUNDLED_DICTIONARY_VERSION` bleibt **6**, kein Reseed, kein APK-Build.
   Commit ohne Push (`git commit -F scratchpad/<msg>.txt`); scratchpad bleibt untracked.
5. Docs: History (nächste freie §-Nummer prüfen — Stand §618), Progress D-616 Ergänzung,
   Plan-Status-Header + Chips Runde 3 stempeln; die M12-Korrektur („3 Spalten" →
   Mischformat) geht in die Runden-Doku.
