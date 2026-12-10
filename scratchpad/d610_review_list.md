# D-610 Review-Liste — Plain-Noun Noise Purge (Stand 2026-12-01, vor dem Apply)

**Zensus-Basis:** `scratchpad/d610_census.py` (v3) über `dictionaries/de/dict.tsv`
(184.223 Zeilen, Pack 62). Population: **116.389** NOUN-Zeilen ohne PROPER_NOUN.

**Vollständige Entscheidungs-Logs:** `scratchpad/d610_apply_log.tsv` (alle 116.389
Einzelfälle), Entscheidungs-Tabellen in `scratchpad/d610_decisions.py`.

## Ergebnis-Verteilung

| Entscheidung | Zeilen | Bedeutung |
|---|---|---|
| KEEP (bleibt NOUN) | **93.308** | Schild-Beleg (Wiktionary-Nomen 70.500 · Komposita 12.006 · Lemma-Links 5.801 · Nominalisierungen 2.802 · Multitag 1.187 · Genitive 499 · Adjektiv-Nomen 126) + Kurat-Liste |
| RETAG → PROPER_NOUN | **20.637** | Namen, Brands, Orte, Fremdwort-Resistenz: Chip bleibt, Still-Korrektur-Ziel für immer weg |
| FIX-TAGS | **1.364** | Kleinbuchstaben-Band: Adjektiv-/Verb-Deklinationsformen mit falschem NOUN-Tag (waren, europäischen, schreiben, bitten) → ADJECTIVE/VERB/OTHER |
| RENAME | **112** | Casing-Artefakte mit Schild-Beleg: deutsche→Deutsche, meister→Meister, schütze→Schütze, gehör→Gehör, runde→Runde |
| DROP | **968** | Junk mit Einzelbeleg (Details unten) |
| Summe | 116.389 | — |

Neue Zeilenzahl nach Apply: **183.255** (184.223 − 968).

## Die 968 Drops (alle im Log einzeln belegt)

| Klasse | Zahl | Beispiele |
|---|---|---|
| EN-Korpus-Rauschen ≥ 50 (kuratiert) | 479 | The(7983), New(4351), University(1497), School, River, Science, Love, Book, God |
| Kleinbuchstaben-Leakage/-Artefakte | 352 | as, is, or, or(352), dien(1017), français, città, imperii, diu, gu(2589) |
| Truncations-Residuen (kuratiert) | 52 | Fernseh(180), Kontroll(33), Grenz(46), Sonn(66), Method(81), Institutio(54) |
| EN-Plural-Artefakte | 40 | Boards, Critics, Logistics, Physics, Boys, Meadows, Creatures |
| Römische Zahlen (echte) | 28 | II(6885), III(3660), IV(2167), XXIII(81), LXX(67) — Akronyme (CD, DVD, XML, MIDI) bleiben als Retag |
| EN-Gerundien | 19 | Routing(86), Publishing(68), Sharing(28), Melting(19) |
| EN-Attach-Fragmente | 16 | Game(358), Home(173), Fire(93), Cage(120), Spade(60) |
| RETAG-cand-Fragmente ≥ 100 (kuratiert) | 25 | Stes(2108!), Newe(1545), Gottese(816), Rheinen(837), MfSe/MfSen, Bildese/Bildesen |
| Sonstige | 9 | Dupfolds (1) etc. |

## Die Kurat-Keeps (echte deutsche Wörter, die das Wiktionary-Schild verpasst hat)

- **Schild-Lücken-Rettungen:** Risiken(312, Schild-Plural-Spaltenfehler „Risikos"), Umkehrung-Klasse:
  2.802 Nominalisierungen (-ung/-keit/-heit/-schaft/-nis/-ität) via Suffix-Schild, Betracht(287),
  Bestehens, Öfteren, Umbauten, Konvent, Orthodoxie, Dekanat, Kirchentag, Hoftag, Synchronisation,
  Polymerisation, Fermentation, Unschärfe, Kennlinie, Zugewinn, Sojus, Veranstaltungsort,
  Nordmazedonien, Westjordanland, Hochwässer
- **Deutsche Abkürzungs-Nomen (KEEP gegen EN-Verdacht):** KI(391!), Pkw(335), Kfz(316), Lkw(216),
  Mrd, Aug, Okt, Hbf, EZB, IWF, THW, GEMA, BGH, IHK, SGB, UKW, EWG, BIP, SPD, Dr, Nr, St, AG,
  WM, MW, CH, UV, FC, SV, DB, IT, PC, HD, HIV, EUR, USD, LP, TM, GPS, SIM, WLAN, ISDN, DSL,
  API, PDF, BIOS, RAM, CAD, CSS, SQL, TCP, MPEG, ASCII, LED, EEG, EKG, RTL, WDR, NDR, MDR,
  FAZ, HSV, ORF, MfS, EKD, FDJ, NVA, RIAS, AEG, BASF, KGB, RAF, LSD, PVC, BKA, AWO, ÖPNV,
  StPO, StGB, NRW, SBZ, NKWD, KPdSU, VEB, ZK, DW, EZB u. a.
- **Chat-Wörter (D-591-Präzedenz, deutscher Gebrauch):** Hi, Hey, OK, OMG, Lol, Nice, Mega, Yo, Jo,
  Na, eh, ah, zig
- **Einwohnerbezeichnungen (kuratiert):** Warschauer(s/n), Kiewer, Flensburger(145), Mindener(163),
  Krakauer, Breslauer, Allgäuer, Straßburger, Bayreuther, Kasseler, Lüneburger, Mecklenburger,
  Schleswiger, Coburger, Holsteiner, Fuldaer, Petersburger, Rigaer, Sylter, Usedomer, Leidener,
  Löwener, Konstanzer, Württemberger, Neustadter u. a. — Surname-Fehltreffer (Parker, Romero,
  Herrera) gehen dagegen in den Retag.
- **Genitiv-Feste:** Jesu, Christi, Mariä, Jehovas, Chr(8163 — „v. Chr."), Innern(314)
- **Komposita-Rettung (Fugen-Regel, neu):** 12.006 Zeilen (Atmungskette, Stephansdom,
  Schlichtungsstelle, Hochwässer, Softwarehersteller-Klasse)

## Die 20.637 Retags (Standard-Schicksal laut bestätigter Entscheidung 1)

Alles Unbelegte, das nicht KEEP/DROP ist — Stichproben zeigen ~90 % Namen/Orte/Brands
(Winnetou, Kopernikus, Saarbrücken, Netscape, Tolkien, Petrograd, Rawls, Maizière …), der Rest
Grenzformen, die Chip-only harmlos sind. **Verhalten heute neutral** (nounLike behandelt
NOUN|PROPER_NOUN identisch) — der Nutzen ist die Phase-2-Voraussetzung. Einzelfälle:
Virgin→PROPER_NOUN (D-114-Erbe), Spaniens→PROPER_NOUN (konsistent zum Spanien-Basiseintrag),
alle 816 Non-Alpha-Fremdnamen (François, Solidarność, Łódź).

## Kontrollen vor dem Apply

- Buchhaltungs-Check: Log-Summe = Population = 116.389 ✓, 0 Zeilen ohne Logeintrag ✓
- KEEP∩DROP = ∅ (assert im Apply) ✓
- Erwartete Post-Bedingungen: quality_gate (beide Schnitte) grün, confusables_scan 0 neue
  stille Paare, Golden Set Vorher = Nachher, Split-/Fusion-Evaluation unverändert,
  quality_score --check grün (nach Q18-Buchung), volle Suite grün
