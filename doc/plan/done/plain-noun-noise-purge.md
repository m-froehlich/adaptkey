# AdaptKey — Plan: Plain-Noun Noise Purge (de) + Nomen-Kurven-Split

**Status: FERTIG (2026-12-29) — Phase 1 (D-610) IMPLEMENTED 2026-12-01 (§617): Sweep gefahren (116.389 Zeilen:
93.308 belegt, 20.637 Retag, 1.364 Tag-Fixes, 112 Renames, 968 Drops + 59 Waisen-Links;
183.195 Zeilen, Pack 63, Q18 gebucht de 44), Gates PASS, Golden Set Vorher = Nachher, Suite grün
(4.226). Geräteabnahme (§7 Phase 1) vom Nutzer am 2026-12-29 vorsichtig bestätigt. Artefakt-Zensus vom
2026-12-29: rund 7 %; zweite Bereinigung am selben Tag umgesetzt (Pack 80), danach rund 1,4 %, in den Bändern ab 50 aber noch 2 bis 3 % (§4.1). Die anderen Sprachen sind am
selben Tag gemessen, Griechisch, Türkisch und Serbisch bereinigt (Q18 im Ledger überall erledigt, siehe
`AdaptKey-Dictionary.md`). Pack 81 brachte die Bänder ab 50 auf rund 1 %. Phase 2
(D-611) IMPLEMENTED 2026-12-29 (§721) mit Referenz 100. Vom Nutzer am
2026-12-29 am Gerät bestätigt (1.6.35, Pack 81). Der
letzte Schritt, Referenz 25, ist am selben Tag auf Wunsch des Nutzers mit 1.6.36 umgesetzt.**

Origin: Nutzer-Anfrage (2026-11-30) — Anschluss an die O→P-Runde (D-609,
`first-key-neighbour-confidence.md`, Abschnitt 6): der Wunsch, die Nomen-Strafe der
Auto-Korrektur („Ofeffer" wird nicht still zu „Pfeffer", *einfach weil es ein Nomen ist*)
entfallen zu lassen, wurde dort geprüft und **verneint** — die Datenlage trägt sie noch. Abschnitt 6
kennt aber bereits die Auflösung: Daten-Nachzug (plain-NOUN Fremd-Eigenname-/Brand-/Mistag-Retags),
danach Kurven-Split. Dieser Plan macht aus diesen Erkenntnissen eine eigene, zweiphasige Runde:
erst das Wörterbuch saubermachen (**D-610**), dann die Strafe dort abbauen, wo sie nur noch aus
Historie existiert (**D-611**). Über eine neue Ledger-Zeile (Q18) wird das Verfahren
sprachen-unabhängig dokumentiert und ist damit für alle anderen Packs nachbuchbar.

---

## 0. Kurzfassung

- **Phase 1 — D-610 (Plain-Noun Noise Purge, de, Datenrunde, Pack 62):** die Klasse der plain
  NOUN-Zeilen (Nomen **ohne** PROPER_NOUN-Tag) wird *per Konstruktion* sauber: jede Zeile verlässt
  die Runde in genau einem von vier Zuständen — **belegt** (Wiktionary-Nomen-Schild / Lemma-Link /
  Kompositum-Schild → bleibt NOUN), **Retag → PROPER_NOUN** (echter Name/Brand: bleibt als
  Chip-Kandidat, verliert die Still-Korrektur-Fähigkeit für immer), **Drop** (Junk mit Einzelbeleg:
  Mojibake, Flexions-Artefakte, EN-Strays, Fragmente), **POS-Fix** (Mistags, Kleinbuchstaben-NOUN-Band).
  Standard-Schicksal für Unbelegtes ist der **PROPER_NOUN-Retag, nie der Drop** — kein möglicherweise
  echtes Wort wird gelöscht, aber die ganze unbelegte Masse verlässt die Strafklasse. Ledger: neue
  Zeile **Q18**, Buchung de. Verhalten heute neutral (nounLike behandelt beide Tags gleich) — der
  Nutzen ist die Voraussetzung für Phase 2.
- **Phase 2 — D-611 (Noun Curve Split, Code-Runde):** `CorrectionConfidence.frequencyFactor`
  bekommt eine zweite Kurve: **PROPER_NOUN behält Referenz 2000** (das D-114-Erbe: „Virgin" 62
  bleibt auf jedem Level chip-only), **plain NOUN relaxiert** auf einen in der Runde zu
  kalibrierenden Wert zwischen 400 und 25 — 25 bedeutet: die Nomen-Strafe ist für echte Nomen
  **komplett weg**, sie überlebt nur dort, wo sie Korpus-Epistemics modelliert
  (Eigennamen-Artefakte). Gated auf den D-610-Artefakt-Zensus.

---

## 1. Befund — die O→P-Runde hat die Restklasse vermessen

`first-key-neighbour-confidence.md`, Abschnitt 6, hat die Datenprüfung zum Straf-Abbau dokumentiert.
Dieser Plan verifiziert die Zahlen gegen `dictionaries/de/dict.tsv` (Stand 2026-11-30, 184.223
Zeilen, Pack 61):

| Klasse | Zeilen | Bemerkung |
|---|---|---|
| plain NOUN, großgeschrieben | **114.603** | die eigentliche Rauschklasse |
| NOUN-getaggt, kleingeschrieben, ohne PROPER_NOUN | **1.787** | Extraction-Artefakte + echte Kleinschreibfälle (D-581-Präzedenz) |
| **Summe plain NOUN** (wie §6) | **116.390** | |
| davon Frequenzband 12–49 | 51.156 (+784 kleingeschrieben = 51.940 wie §6) | |
| davon 50–99 | 9.751 (§6: 9.971) | |
| davon 100–299 | 7.270 (§6: 7.496) | |
| davon 300–499 | 1.552 | erst ab hier still ab Mittel |
| davon ≥ 500 | 1.983 | „Jahren"-Klasse, gesättigt |
| davon < 12 | 42.891 | Chip- und Rausch-Schwanz |
| PROPER_NOUN (alle Tags) | 581, **davon 0 unter freq 100** | die von D-504 geräumte, kuratierte Restklasse ✓ |

Die Stichprobe der O→P-Runde (55 Zeilen, ~25–30 % Artefakte) bestätigt sich in einer frischen
Zufallsstichprobe (60 Zeilen aus dem Band 12–99): echte Nomen (Ventil, Anmut, Kerbe,
Polymerisation, Jugendarbeit, Astronaut) stehen untermischt mit

- **Fremd-Eigennamen:** Hubbard, Rawls, Petrograd, Johannesburg, Maizière, Yijing, Canale,
  Calenberg, Schwabing, Pedanios,
- **Brand-/Produkt-/EN-Strays:** Scratch, Voice, Trap, CSV (aus §6: cap, Services, PlayStation),
- **Flexions-/Lemma-Artefakte:** Bengels, Reuen, Kastells, Bunde, Bokmåle, Virginis, Virginias,
- **POS-Mistags:** Bekunden (NOUN,VERB,OTHER), schnitzen-Klasse (§6).

Der unbeaufsichtige Konsens-Zustand ist absurd sichtbar: `Virginia` (542) trägt PROPER_NOUN,
`Virgin` (62, *derselbe Name*) trägt es nicht — `dictionaries/de/dict.tsv:3984` vs. `:24763`.

**Warum D-504 diese Klasse nicht gesehen hat:** D-504s `clean_dict.py`-R2 bearbeitete nur Zeilen,
die *bereits* PROPER_NOUN-getaggt waren (3.802 Drops, 1.638 Retags), plus die
kleingeschriebenen Satz-Anfangs-Artefakte (R1). Die plain-NOUN-Zeilen waren nie ihre Population —
sie sind der Rückstand hinter D-504, nicht dessen Fehlschlag. Und D-589s Verb-Tail-Purge (Q17)
nahm den symmetrischen Verb-Schwanz; das Nomen-Pendant fehlt bis heute.

## 2. Was die Nomen-Strafe heute kostet — und warum sie trotzdem richtig war

Die Strafe ist kein Grammatik-Konzept, sondern Korpus-Epistemics (die sauberste Formulierung
steht schon in `first-key-neighbour-confidence.md`, Abschnitt 2): ein *seltenes Nomen* im
Wikipedia-abgeleiteten Korpus ist unverhältnismäßig oft ein Eigenname-Artefakt; ein seltenes
Nicht-Nomen bei Kosten 1 ist eher ein echtes, unterzähltes Alltagswort. D-114 („Virhin" →
„Virgin") ist der Patzenfall, D-227 die Verfeinerung, D-353/D-407 die heutige stetige Kurve:
`frequencyFactor` bewertet Nomen gegen Referenz **2000** (`NOUN_REFERENCE_FREQUENCY`,
`app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/CorrectionConfidence.kt:312`),
Nicht-Nomen gegen **25** (`REFERENCE_FREQUENCY`, Zeile 302).

Die Schwelle, ab der ein Nomen still korrigiert, ist dann `2000^Schwelle`:

| Level | Schwelle | Nomen still ab freq | Nicht-Nomen still ab freq |
|---|---|---|---|
| Vorsichtig | 0,90 | ≈ 933 | ≈ 18 |
| Mittel (Default) | 0,75 | ≈ 299 | ≈ 9 |
| Aggressiv | 0,70 | ≈ 205 | ≈ 8 |

Die strafempfindliche Klasse ist damit plain NOUN mit freq 12–299: **68.177 Zeilen ≈ 37 % des
gesamten deutschen Lexikons**. „Pfeffer" (157) — ein Wort des Alltags — zahlt drauf und braucht
erst den D-609-Ersttasten-Bonus, um überhaupt still zu gehen. Das ist der Stand, den der Nutzer
„niemandem erklären kann" nennt. Die Strafe ist nur dann abbaubar, wenn die Klasse, die sie
schützt, **per Konstruktion** sauber ist — genau das liefert Phase 1.

## 3. Phase 1 — D-610 (Plain-Noun Noise Purge, de): die Klasse per Konstruktion saubermachen

### 3.1 Zielbild

Jede der 116.390 plain-NOUN-Zeilen verlässt die Runde in genau einem von vier Zuständen:

1. **BELEGT — bleibt NOUN.** Beleg durch eines der drei Schilde (§3.2): Wiktionary-Nomen-Schild
   (Lemma selbst, oder Zeile ist deren belegte Flexionsform), Lemma-Link-Kette in einen
   geschützten Eintrag, oder Kompositum-Schild (`compound_parts`, beide Teile bekannt —
   Marktplatz-Präzedenz). Nur diese Zeilen bleiben in der Strafklasse zurück.
2. **RETAG → PROPER_NOUN.** Echter Eigenname oder Brand (Personen-, Orts-, Produktnamen,
  Institutionen). Bleibt als Chip-Kandidat vorhanden (Tippen von Namen bleibt möglich), verliert
   aber für immer die Fähigkeit, Ziel einer Still-Korrektur zu werden. **Das ist das
   Standard-Schicksal für Unbelegtes** — siehe den Grundsatz unten.
3. **DROP — mit Einzelbeleg.** Nur für Junk mit harter Evidenz: Mojibake-/Markup-Fragmente (die
   Gate-Klassen), reine Flexions-Artefakte eines eh retaggten Lemma-Gefährten (Virginis neben dem
   retaggten Virgin), EN-Strays, die als häufiges englisches Gemeinswort belegt sind und im
   Deutschen keine Genuine-Verwendung haben (Scratch/Voice/Trap-Klasse — Rest auf die Review-Liste),
   Vokallose-Fragmente (R4-Präzedenz). **Niemals Frequenz allein** — das ist D-504s eigene,
   beibehaltene Regel („word-vs-name is decided by curated ground truth, never by frequency alone").
4. **POS-FIX.** Noun-Mistags (Bekunden-, schnitzen-Klasse) → korrekte Tags; das
   Kleinschreibungs-NOUN-Band (1.787 Zeilen) nach dem D-581-Präzedenz-Muster (Casing-Rename oder
   OTHER-Retag, je Zeile entschieden).

**Grundsatz (die Auslegung von „sehr weit gehen"):** „weit" heißt hier nicht *so viele Zeilen
wie möglich löschen*, sondern *die ganze unbelegte Masse verlässt die Strafklasse*. Ein Drop ist
irreversibel und die Wikipedia-Frequenz misst Nennungen, keine deutsche Wortwürdigkeit — also
bekommt jede unbelegte Zeile, die nicht nachweislich Junk ist, den konservativen PROPER_NOUN-Retag.
Ein fälschlich retaggtes echtes Nomen kostet nur seine Still-Korrektur (Chip bleibt); ein
fälschlich gelöschtes echtes Nomen kostet das Wort. Alle Drop-Kandidaten gehen trotzdem
**vollständig** auf die Review-Liste (§3.3).

### 3.2 Evidenz-Quellen (die drei Spracheingaben, in der Form des D-504-Guide-Abschnitts)

1. **Wiktionary-Nomen-Schild:** `dictionaries/de/wiktionary_nomen.tsv` (119.779 Lemma-Zeilen,
   `wort/genus/genitiv_singular/plural`) — die kuratierte Wahrheit für „echtes deutsches Nomen",
   deutscher Nachname-ein-Gemeinwort-Fall inklusive (Fuchs/Reiter-Präzedenz). Dazu die
   Flexions-Maschinerie des Builds (`dictionaries/de/plural.py`, `genus.py`, `nomen.py`), um
   flektierte Zeilen (Loipen → Loipe) auf ihr Lemma abzubilden; Lemma-Link-Spalte des dict.tsv als
   zusätzliche Kette.
2. **Kompositum-Schild:** `compound_parts` aus `dictionaries/clean_dict.py` — eine
   großgeschriebene Zeile, deren Teile alle belegt sind, ist ein echtes Kompositum
   (Aufstiegsmöglichkeiten, Parlamentsgebäude, Tuchhändler).
3. **Kuratierte Listen aus dem Hand-Review:** EN-Stray-Probe (Existenz als häufiges Wort in
   `dictionaries/en/dict.tsv` als *Hinweis*, nie als Entscheidung), Personen-/Markennamen-Listen
   für die Retag-Klasse, explizite Drop-/Fix-Listen aus den Review-TSVs — genau das
   `--retag`/`--drop`-Muster, das `clean_dict.py` bereits kennt.

### 3.3 Bänder und Mindest-Review-Pflichten

| Band (plain NOUN) | Zeilen | Behandlung |
|---|---|---|
| ≥ 300 (300–499: 1.552, ≥ 500: 1.983) | 3.535 | **unangetastet** — bereits still-berechtigt bzw. gesättigt; nur einzeln flaggte Fälle (Meißen-Klasse) auf die Review-Liste |
| 100–299 | 7.270 | Schild-Entscheidung automatisch; **alle nicht-belegten Zeilen vollständig auf die Review-Liste** |
| 50–99 | 9.751 | Schild-Entscheidung automatisch; nicht-Belegte: Review-Liste für DROP-Klasse vollständig, Retag-Klasse per Stichprobe (3 × 100) + Kuratliste |
| 12–49 | 51.156 (+784 kleingeschrieben) | dito; hier liegt die Masse — der Zensus (§3.4) entscheidet, ob die Retag-Masse als Tranche 1 (bis 299) und Tranche 2 (12–99) gefahren wird; **zwei Packs (62, 63) sind ein legitimes Ergebnis** |
| < 12 | 42.891 | gleiche Klassen-Logik; Priorität hinter 12–49 (Chip-Rausch-Schwanz), eigene Tranche oder bewusst zurückgestellt — entscheidet der Zensus |

Der Zensus kommt **vor** jedem Sweep (Hausregel: Review-Liste vor jedem Datensweep): er misst
zuerst, wie groß die nicht-belegte Masse je Band und Entscheidungs-Klasse ist, und macht daraus
die Tranchen- und Review-Planung. Erst die Review-Listen (chip-approved, `scratchpad/d610_*`
Präzedenz der Vorrunden), dann der Apply.

### 3.4 Werkzeug

`dictionaries/clean_dict.py` wird erweitert — es ist das benannte Zuhause der mechanischen
Bereinigung (D-504) und die Guide-Doku referenziert es; ein Parallel-Skript würde die
Guide-§3-Verfahrenssprache splitten. Neu (Report-First, `--apply` unverändert):

- **R6 (plain-NOUN-Klassifikator):** für jede plain-NOUN-Zeile Schild-Prüfung (§3.2) und
  Entscheidungs-Vorschlag (`KEEP`/`RETAG-PROPER`/`DROP`/`FIX-POS`/`REVIEW`) samt Evidenz in den
  Report; ohne `--apply` nie eine Änderung.
- **R7 (Retag-up):** das Spiegelstück zum bestehenden `--retag` — nimmt die chip-approved Liste
  und fügt PROPER_NOUN hinzu (Tag-Ord-Konvention: `PartOfSpeech`-Enum-Reihenfolge, wie in Q02
  dokumentiert und vom Gate gepinnt).
- **R8 (Drop mit Beleg-Klassen):** nimmt die Drop-Liste; verweigert Drops ohne Evidenz-Klasse.
- Zensus-Skript (scratchpad, `d610_census.py`-Präzedenz) für die Band-/Klassen-Zählung und die
  Stichproben-Auswahl (Seed festgehalten, damit der Vorher/Nachher-Vergleich reproduzierbar ist).

### 3.5 Nebeneffekte, die Phase 1 bewusst neutral hält — und ihre Nadeln

`nounLike` behandelt NOUN und PROPER_NOUN identisch
(`CorrectionConfidence.kt:189`, `TokenRepair.kt:488`,
`DictionarySuggestionProvider.kt:375`) — die Konfidenzpfade ändern sich durch den Retag **heute
nicht** (das ist genau die §6-Beobachtung „Verhalten heute neutral"). Zu prüfen und je mit einer
bestehenden oder neuen Nadel festzunageln:

- **Capitalisation:** PROPER_NOUN ist noun-capable wie NOUN
  (`CapitalisationEngine.kt:189/225`) — Force-Capitalisation und Ambiguität ändern sich für
  Deutsch nicht (alle Nomen werden ohnehin großgeschrieben). `CapitalisationEngineTest` muss
  unverändert grün bleiben.
- **D-590 Lemma-Familien:** Erbschaft bricht an PROPER_NOUN-Familien
  (`DictionarySuggestionProvider.kt:1232–1264`) — gewollt: `Virginias` erbt nach dem Retag von
  `Virginia` nicht mehr; die Chip-Welt wird leiser, nicht falsch.
- **D-606 Gelernt-Groß-Chip:** noun-capable = NOUN|PROPER_NOUN (`AdaptKeyService.kt:8499`) —
  unverändert.
- **Split-Pfad:** `forSplit` liegt unter dem harten `SPLIT_SILENT_HALF_FREQUENCY = 300`-Floor;
  die Kurve ändert sich in Phase 1 nicht → `SplitEvaluationTest` muss Vorher = Nachher bleiben.
- **Drops verkleinern die Chip-Welt** (Rausch-Schwanz weg) — der einzige sichtbare Gewinn der
  Phase 1, neben der Vorbereitung der Phase 2.

### 3.6 Messen, Gates, Einzelnadeln

- **Golden Set** (`app/src/test/resources/german_chat_golden_set.tsv`, `GermanChatEvaluationTest`):
  Vorher = Nachher auf allen gemessenen Floors — die Neutralitätsbehauptung wird gemessen, nicht
  behauptet. Neu aufzunehmen: die Rotguard-Nadeln „Pfeffer bleibt NOUN" (die Runde darf das
  Referenzwort nie anfassen) und „Virgin ist PROPER_NOUN".
- **Einzelnadeln aus §6:** `Virgin` → PROPER_NOUN, `Vorhinein` → OTHER (stehen seit D-114 aus);
  `Pfeffer` bleibt unangetastet.
- **Gates:** `python dictionaries/quality_gate.py dictionaries/de/dict.tsv --capitalises-nouns`
  grün (Typability, Markup-Denylist, lowercase-bare-NOUN, de-Artefakt-Denylist, Leakage,
  Confusables = 0 außerhalb der Kuratliste); `confusables_scan.py` ohne neue Paare.
- **Veto-Zensus** (D-587-Manier) und die acht goldenen Veto-Flächen bleiben unverändert.
- Artefakte: Review-Listen und Entscheidungs-Logs in `scratchpad/d610_*` (Hausregel-Präzedenz),
  Zensus-Zahlen in die History-Sektion der Runde.

### 3.7 Ledger-Buchung und Deployment-Kette

- **Neue Ledger-Zeile Q18** (append-only, Regel 2 des Guide §7c): *plain-NOUN proper-name/brand
  purge + junk drop — the D-504 residue class; every unshielded plain NOUN row is proven or
  leaves the class*. Vorschlag **weight 4, core y** (Begründung: die Klasse definiert
  Typing-Verhalten wie Q01/Q02, sie ist deren schärfere Fortführung; Gewichte sind ab der ersten
  Kommutierung fix).
- **Bewusste Konsequenz core = y (D-600-Ratchet):** die deutsche Buchung vergrößert in demselben
  Commit das coreMissing-Set *aller* anderen Packs (und `BUNDLED_ENGLISH_CORE_MISSING`). Kein Pack
  fängt dadurch neu an, den Basis-Hinweis zu zeigen (alle außer de zeigen ihn bereits —
  `quality_score.py`, Stand 2026-11-30), aber die Schuld wächst sichtbar. Genau das ist der
  gewünschte Mechanismus: die anderen Sprachen erben das Verfahren über die Q18-Buchung
  (§6/Anschluss-Themen).
- **Bump-Discipline (Guide §7c Regel 6, D-580-Lektion), in dieser Reihenfolge im selben Commit:**
  1. Ledger-Zeile Q18 + de-Zelle `x` (de 40 → 44), `python dictionaries/quality_score.py --check`,
     `PackQualityLedgerTest` grün;
  2. `dictionaries/de/version.txt` 61 → 62;
  3. `LanguagePackCatalog`-Eintrag Deutsch: **version, quality UND coreMissing in demselben
     Commit** (coreMissing-Ableitung je Sprache durch `PackQualityLedgerTest` gepinnt);
  4. Pack bauen (`dictionaries/de/build_zip.py`), byte-verifiziert nach Re-Unzip,
  5. gehostetes Pack **mit der Runde** pushen (`language-packs/adaptkey-lang-de.zip`).
- **Docs je Runde (Hausregeln):** History-Sektion (Zensus, Entscheidungs-Zählung,
  Vorher/Nachher), Progress-Eintrag, Guide: neue `#### Q18`-Verfahrens-Sektion neben Q01/Q02
  (sprach-unabhängig, die drei Spracheingaben nach §3.2, Review-Bänder nach §3.3), Topics-Zeile,
  Plan-Header gestempelt.

## 4. Phase 2 — D-611 (Noun Curve Split): die Strafe dorthin schrumpfen, wo sie echt ist

### 4.1 Phasen-Gate (alles drei erforderlich)

1. **Artefakt-Zensus:** das §1-Protokoll (Zufallsstichproben, festgehaltener Seed, 3 × 100 je
   Band) misst nach der Phase 1 eine Artefakt-Rate der plain-NOUN-Klasse **< 2 %** (Zielwert; die
   konkrete Grenze beschließt die Runde auf Basis des Zensus — „Virhin"-Klasse und
   „Pfeffer"-Klasse müssen sich reproduzierbar trennen lassen).
2. **Golden Set, Gates, Suite** aus Phase 1 stehen unverändert grün.
3. **Geräte-Runde zu Phase 1** (§7) ohne offenen Irritanz.

**Ergebnis des Artefakt-Zensus (2026-12-29, Pack 79): nicht erfüllt.** Je Band von 12 bis 299 sind rund 7 % der
plain-NOUN-Zeilen Namen, Fremdwörter oder Vorderteile von Komposita. Ursache: Das Kompositum-Schild der ersten Runde ließ
zufällige Zerlegungen gelten („Petrograd" = petro + grad, „Michelle" = mich + elle). Der neue Zensus nutzt stattdessen die
Namens-Kennzeichnung im Wiktionary-Auszug und im `german-pos-dict`. Vorschlag für die zweite Bereinigung:
`scratchpad/d611_review_list.md`; nach Stichproben blieben danach 1 bis 2 % übrig. Vom Nutzer am 2026-12-29 freigegeben.

Vom Nutzer entschieden (2026-12-29): Auch die seltenen Namen, die kein Lexikon kennt, werden gelöscht, bekannte bleiben. Dass
ein gelöschter Name beim Tippen erst einmal korrigiert wird, ist unbedenklich, weil AdaptKey häufig getippte Namen lernt.

**Umgesetzt als Pack 80:** 3.610 Zeilen zu PROPER_NOUN, 11.778 gelöscht (davon 11.758 seltene Namen samt „Hubbard" und „Hubbards",
20 erfundene Mehrzahlformen), „Vorhinein" zu OTHER. 223.405 → 211.627 Zeilen. Nachmessung mit 400 zufälligen Nomen je Band, nach Augenmaß:
12–49 etwa 1 %, 50–99 etwa 2,4 %, 100–299 etwa 2,8 %, gewichtet rund 1,4 %. Das Gate ist damit im Mittel erfüllt, in den beiden
oberen Bändern noch nicht. Übrig sind Wörter wie „Lloyd", „Osiris", „Modena" und „Traffic", die Wiktionary auch als Nomen führt.

**Dritter Durchgang, Pack 81:** 179 häufigere Namen und englische Wörter wie „Duke" und „Osiris" zu PROPER_NOUN, ausgewählt durch
Lesen aller Nomen ab Frequenz 50, die nur ein Lexikon kennt, deren Bedeutung einen Namen beschreibt oder die auch englisch sind.
Stichprobe mit 500 Nomen je Band: rund 1 % in 50–99 und unter 1 % in 100–299. **Damit ist das Phasen-Gate erfüllt.**

### 4.2 Design

**Umgesetzt (2026-12-29), enger als hier geplant:** Die neue Kurve gilt nur für einen einzelnen Vertipper (Kosten 1). Bei zwei
Änderungen und im Split-Pfad behält ein Nomen die Referenz 2000. Grund waren zwei Funde der Tests: „frueh" wurde zu „Frust", und
„übrigebs" hätte still zu „übrig EBS" werden können. Die Drei-Teilung heißt im Code `CorrectionConfidence.Nominal` (NONE, NOUN, NAME).
Simulation (`scratchpad/d611_curve.py`, Mittel, ein Vertipper in einem Nomen): still behoben 25 % bei 2000, 61 % bei 100, 80 % bei 25;
falsches Wort 0,7 / 1,0 / 1,1 %; veränderte unbekannte Wörter je Million 1.086 / 1.574 / 1.860, vor allem Namen („Gerd" → „Herd").


`CorrectionConfidence.frequencyFactor` wird auf zwei Kurven gespalten — der Konstanten-Kommentar
(„D-353/D-227: the noun-tagged candidate frequency … so a rare noun („Virgin" …)") beschreibt
danach die PROPER_NOUN-Kurve, und die plain-NOUN-Kurve bekommt die eigene, messbar begründete
Referenz:

- `PROPER_NOUN_REFERENCE_FREQUENCY = 2000` (umbenannt aus `NOUN_REFERENCE_FREQUENCY`, Wert und
  D-114-Erbe unverändert),
- `NOUN_REFERENCE_FREQUENCY` = neu kalibriert (Kalibrierleiter §4.3),
- `nounLike` wird intern in *isNounLike* (plain) und *isProperLike* getrennt; alle Aufrufstellen
  erben die Trennung: `forUnknownToken`, der `forKnownWordOverride`-Pfad (D-113/D-244 — Audit, ob
  seine eigene Nomen-Logik die Kurve teilt), `forSplit` (der 300-Floor dominiert unter 300
  weiterhin; oberhalb ändert sich das Produkt — `SplitEvaluationTest`-Pins müssen halten oder
  bewusst mit Geräte-Runde neu kalibriert werden) und der Fusionspfad. Der D-587-Veto selbst
  (VETO_FOREIGN_FREQUENCY) arbeitet auf Rohfrequenzen fremder Wörterbücher und ist von der Kurve
  unabhängig — sein goldenes Veto-Set wird trotzdem je Leiter-Stufe neu gemessen (§4.3).

**D-114-Schutz nach dem Split:** „Virgin" ist seit Phase 1 PROPER_NOUN → bleibt auf der
2000-Kurve → Konfidenz 0,557 → chip-only auf jedem Level. Die Klasse, vor der die Strafe
ursprünglich schützte, ist durch die *Daten* geschützt, nicht mehr durch die Strafe gegen alle
Nomen.

**D-609-Interplay:** der Ersttasten-Bonus (+0,10, Kosten-1 am ersten Zeichen) bleibt unverändert —
er hilft nach dem Split weiterhin genau der Randband-Klasse (z. B. „ofeffer" → „Pfeffer" am
unteren Rand der neuen Kurve); eine Rekallibrierung nur falls das Golden Set Anlass gibt.

**Endstand (1.6.36):** Ein Nomen hat bei einem einzelnen Vertipper dieselbe Referenz wie jedes andere Wort, 25. Die Fälle des Golden
Set fielen genauso aus wie bei 100.

### 4.3 Kalibrierleiter (Arbeitszahlen, Mittel = 0,75 / Aggressiv = 0,70 / Vorsichtig = 0,90)

Konfidenz = ln(freq)/ln(Referenz), geklemmt auf 1,0:

| Fall (echte Pack-Daten) | R = 2000 (heute) | R = 400 | R = 100 | R = 25 |
|---|---|---|---|---|
| „Pfeffer" 157 | 0,665 | 0,844 ✓ Mittel | 1,0 | 1,0 |
| „Ventil" 69 | 0,557 | 0,707 ~ Aggressiv | 0,919 ✓ Mittel | 1,0 |
| „Kerbe" 15 | 0,356 | 0,452 | 0,588 | 0,841 ✓ Mittel |
| „Virgin" 62 → jetzt PROPER_NOUN | **0,557 — unverändert, nie still** | dito | dito | dito |

- **R = 400:** echte Nomen ab ~90 still ab Mittel — konservativ, mit Rest-Strafe für das 12–90-Band.
- **R = 100:** ab ~32 still ab Mittel — „ordentliche Wörter gehen, Artefakte bleiben draußen".
- **R = 25:** Kurve identisch zur Nicht-Nomen-Kurve — ab ~9–12 wie Nicht-Nomen, die **Nomen-Strafe
  ist für plain Nomen komplett entfallen** (der ursprüngliche Nutzer-Wunsch), geschützt bleibt nur
  die PROPER_NOUN-Klasse („Virgin"-Klasse); die „Jahren"-Sättigung ist auf jeder Stufe gegeben.

Die Referenz beschließt die Runde auf dieser Leiter, gestützt auf: Golden Set (**Vorher = Nachher
auf allen Nicht-Nomen-Floors**; jede Änderung eines bestehenden Falls ist bewusst und
nutzer-freigegeben), Veto-Zensus (D-587-Manier), Confusables-Gate (**weiterhin 0 stille Paare
außerhalb der Kuratliste** — die Relaxation schiebt Kandidaten über die Still-Schwelle, das Gate
muss das fühlen), `SplitEvaluationTest` (84,7 %-Recall-Pin und D-493-Nadeln),
`FusionEvaluationTest`, und die Geräte-Runde.

### 4.4 Test-Pin-Umschreibung — bewusst, dokumentiert, nutzer-freigegeben

`first-key-neighbour-confidence.md`, Abschnitt 4 (Test 2), erklärt den D-114-Pin
(`CorrectionConfidenceTest`: „D-114 a rare noun stays below every aggressiveness level's auto
threshold - Virgin") für **jene Runde** für unveränderlich. Phase 2 schreibt ihn bewusst um — die
*Schutzbehauptung bleibt identisch* (ein seltenes **PROPER_NOUN** geht auf keinem Level still),
nur der Tag des Falls ist durch Phase 1 endlich sauber. Das ist dasselbe Muster wie der
D-221-Test-Split im Nachtrag der O→P-Runde: Absicht bewahrt, Buchstabe bewusst geändert, im
Runden-Commit als nutzer-freigegebene Abweichung dokumentiert.

### 4.5 Buchung und Deployment

Code-Runde — **keine Ledger-Buchung** (Guide §7c Regel 7). Bump nach
`rules/version-bump.md`, History/Progress/Topics, Golden-Set-Zahlen in die History.
`quality_gate.py`- und `confusables_scan.py`-Läufe gehören zur Runde.

## 5. Entscheidungs-Punkte (der Nutzer/Runde beschließt, der Plan schlägt vor)

**Alle vier Punkte vom Nutzer bestätigt (2026-11-30, „Das war wirksam“) — die Vorschläge gelten
unverändert.**

1. **Standard-Schicksal Unbelegtes:** PROPER_NOUN-Retag statt Drop — *Vorschlag: so, bestätigt*
   (§3.1 Grundsatz). Alternative „Drop statt Retag“ wäre aggressiver, verletzt aber die
   D-504-Regel, dass Frequenz allein nie über Wort-gegen-Name entscheidet, und löscht
   möglicherweise echte Wörter.
2. **Q18: weight 4, core y** — *Vorschlag: so, bestätigt* (§3.7, inkl. der dokumentierten
   Base-Notice-Konsequenz). Alternativen: weight 3 (Q01-Parität) oder core `-` (kein
   D-600-Ratchet — dann ist die Klasse für die anderen Packs keine Erwartung; würde dem
   „über das Quality Ledger auf andere Sprachen“-Ziel widersprechen).
3. **Tranchierung:** ob 12–49 als eigene Tranche mit eigenem Pack (62 + 63) läuft — *Vorschlag
   bestätigt: der Zensus entscheidet*; nicht mehr als eine Datensweep-Runde auf einmal.
4. **Phase-2-Referenz:** Kalibrierleiter §4.3 — *Vorschlag bestätigt: R = 100 als Startpunkt der
   Runde, mit R = 25 als ausdrücklichem Zielbild, falls Zensus, Golden Set und Geräte-Runde es
   tragen.*

## 6. Tests (Zusammenfassung)

Phase 1: Golden Set Vorher = Nachher (+2 Rotguard-Nadeln), `CapitalisationEngineTest`,
`SplitEvaluationTest`, `FusionEvaluationTest`, D-606-/D-607-/D-590-Pins unverändert grün,
`PackQualityLedgerTest` (+Q18-Pin), `quality_gate.py` beide Schnitte grün,
`quality_score.py --check` grün, volle Suite grün.

Phase 2: die bewusste Umschreibung des D-114-Pins (§4.4), neue Nadel „plain NOUN an der
Relaxations-Kante geht still, PROPER_NOUN an derselben Frequenz nicht", neue Nadel
„forSplit-Produkt über 300 folgt der neuen Kurve", alle Golden-Set-Floors Vorher = Nachher
außer der beschlossenen Zielklasse, Confusables-Gate 0, volle Suite grün.

## 7. Abnahme (Gerät)

**Phase 1:** Chip-Leiste ohne neue Ausfälle im Langschwanz; getippte Namen (Hubbard-Klasse)
erscheinen weiterhin als Chips; Golden-Set-Proben (rin-Klasse, Kontraktionen, du-Leiter) lesen
sich unverändert; Diagnose-Log zeigt keine veränderten Still-Korrekturen. Das installierte Pack
meldet 62.

**Phase 2 (nach der beschlossenen Referenz):** seltene echte Nomen (Ventil-/Kerbe-Klasse je nach
Leiter-Stufe) committen still auf Mittel; „Virhin" bleibt auf jedem Level Chip (der umgeschriebene
D-114-Pin); „Ofeffer" → „Pfeffer" funktioniert weiterhin (D-609-Pins); Split-Verhalten („geht's"-
Klasse, D-493-Nadel) unverändert; A-07-Undo und D-140-Buchhaltung unberührt.

## 8. Anschluss-Themen

- **Q18 auf die anderen Sprachen** — der eigentliche Qualität-Ledger-Hebel: nach de-Buchung ist
  Q18 eine offene Zelle für jedes Pack (Erwartung wie bei Q10/Q11/Q12); die Abarbeitung folgt der
  M12-Handoff-Reihenfolge (el → es → fr …) in eigenen Runden je Sprache. Die drei Spracheingaben
  (§3.2) sind pro Sprache zu kuratieren — das Verfahren ist sprach-unabhängig, die Schilde sind es
  nicht. Optionaler Vorläufer: ein Report-only-Scan über alle Packs nach dem
  `scratchpad/d504-crosslang-report.txt`-Präzedenz, der die plain-NOUN-Masse je Sprache misst.
- **EN:** die plain-NOUN-Klasse hat dort eine andere Gestalt (Kapitalisierung ist kein
  Wortklassen-Signal); EN bucht Q18 erst nach einem echten eigenen Sweep, nicht mechanisch.
- **Nicht in dieser Runde:** Tap-Evidenz-Fusion in den Wörterbuchpfad und die
  Trainings-Asymmetrie des Touch-Modells (beide stehen in `first-key-neighbour-confidence.md`,
  Abschnitt 6, als eigene Themen).
