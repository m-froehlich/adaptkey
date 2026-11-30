# D-591 (M11) Review-Liste — EN Colloquial Register Floors
 Stand: 2026-11-29 · Quellen: app/src/main/assets/en/dict.tsv (88.733 Rows), scratchpad/d591_census.py,
 Guide §7c Q12 + §7d (Regeln 1–7), Plan dictionary-quality-next-level.md M11/D-591.
 Freigabe im Chip erforderlich, bevor irgendetwas angewendet wird.

## 1. Zensus (§7d Regel 1 — die Skew-Messung)

EN spiegelt den DE-Kernbefund schwächer, aber klar: Chat-/Colloquial-Kern sitzt bei Rang 20.900–60.854.

| Wort | Ist (Zeile) | Freq | Rang | Befund |
|---|---|---|---|---|
| gonna | gonna, OTHER | 52 | 23.713 | Chat-Top-Wort, encyclopädisch begraben |
| wanna | Wanna, OTHER | 30 | 31.550 | Fold-Fläche, kapitalisierte Oberfläche |
| ok | OK, NOUN,VERB,ADJECTIVE | 59 | 22.120 | Junk-Tags für ein Chat-Kernwort |
| okay | okay, NOUN,VERB,ADJECTIVE | 23 | 35.584 | dito |
| really | really, VERB | 856 | 3.416 | hinter „always" 3.552 / „well" 18.471 |
| thx | THX, PROPER_NOUN | 10 | 53.133 | falsches PROPER_NOUN-Tag |
| pls | PLs, NOUN,OTHER (lemma PL) | 45 | 25.716 | Plural-Abkürzungs-Lesart statt Chat-Fläche |
| lol | LOL, NOUN,VERB,PROPER_NOUN | 10 | 52.391 | Junk-Tags |
| yeah / gotta / kinda | Yeah 32 / Gotta 25 / Kinda 7, OTHER | — | 30.615–60.854 | dieselbe Klasse |
| imo / brb / ngl | IMO 63 / BRB 15 / NGL 13, NOUN,OTHER | — | 21.351–47.087 | NOUN-Tag-Junk |
| btw, idk, fyi, y'all, omg, haha, nope, dunno, c'mon, tbh, asap | fehlen | — | — | stärkstes Signal (§7d Regel 1) |

Anker für die EN-Bänder (§7d Regel 2 — ENs eigene Form, nicht DEs Konstanten):
well 18.471 (Rang 106) · now 10.526 (202) · very 9.077 (237) · just 5.846 (431) · always 3.552 (781).
Quervergleich: DE hat aus D-583 dieselben Lehnwort-Flächen schon vergeben (okay 10.000, OK 4.000,
Lol 1.500) — die EN-Floors harmonisieren damit, wo dieselbe Fläche beide Sprachen hat.

## 2. Die Aktionen (25: 14 Anhebungen auf bestehender Zeile + 11 Adds)

§7d Regel 4: ein Eintrag je wkey — bestehende Zeilen werden auf ihrer Oberfläche angehoben (keine
Zweit-Oberflächen, kein Umbenennen; DE-Präzedenz D-583 behielt OK/Lol in ihrer Kaskade bei).
Junk-Tags gehen auf OTHER (D-583-Muster „Anhebung + OTHER-Tag"); Lemma-Links bleiben fold-gültig
(OKs/OKing/LOLs… behalten ihre Lemmas, geprüft). Adds als kanonische Chat-Oberflächen, OTHER.

### 2a. Anhebungen (bestehende Zeile, Frequenz + ggf. Tag)
| # | Zeile | Freq alt → neu | Tag alt → neu | Band (Anker) |
|---|---|---|---|---|
| 1 | gonna | 52 → 10.000 | OTHER (bleibt) | now-Band (202) |
| 2 | OK | 59 → 4.000 | NOUN,VERB,ADJECTIVE → OTHER | DE-Spiegel (OK 4.000) |
| 3 | okay | 23 → 10.000 | NOUN,VERB,ADJECTIVE → OTHER | DE-Spiegel (okay 10.000) |
| 4 | really | 856 → 10.000 | VERB → OTHER | very-Band (9.077) |
| 5 | Wanna | 30 → 8.000 | OTHER (bleibt) | very/just-Zwischenband |
| 6 | Yeah | 32 → 8.000 | OTHER (bleibt) | dito |
| 7 | Gotta | 25 → 6.000 | OTHER (bleibt) | just-Band (431) |
| 8 | Kinda | 7 → 4.000 | OTHER (bleibt) | always-Band+ |
| 9 | LOL | 10 → 4.000 | NOUN,VERB,PROPER_NOUN → OTHER | always-Band+ (DE Lol 1.500) |
| 10 | IMO | 63 → 3.000 | NOUN,OTHER → OTHER | always-Band |
| 11 | THX | 10 → 3.000 | PROPER_NOUN → OTHER | always-Band |
| 12 | PLs | 45 → 3.000 | NOUN,OTHER → OTHER (Lemma PL bleibt, existiert) | always-Band |
| 13 | BRB | 15 → 2.000 | NOUN,OTHER → OTHER | unter always |
| 14 | NGL | 13 → 2.000 | NOUN,OTHER → OTHER | unter always |

### 2b. Ergänzungen (neue Zeilen, OTHER)
| # | Oberfläche | Freq | Anmerkung |
|---|---|---|---|
| 15 | btw | 3.000 | Plan-Nennung |
| 16 | idk | 3.000 | Plan-Nennung |
| 17 | fyi | 3.000 | Plan-Nennung |
| 18 | thx-Add | — | entfällt: THX existiert, wird Zeile 11 angehoben |
| 19 | y'all | 6.000 | Kontraktion nach D-571-Muster (Q08 en ist bereits gebucht; keine Doppelbuchung) |
| 20 | omg | 3.000 | gleiche Abkürzungs-Klasse (Zensus: fehlt ganz) |
| 21 | haha | 3.000 | gleiche Klasse (DE-Spiegel: D-583 hob haha-Klasse) |
| 22 | nope | 3.000 | gleiche Klasse |
| 23 | dunno | 3.000 | gonna/wanna-Familie |
| 24 | c'mon | 3.000 | Apostroph-Fläche, tippbar (D-544) |
| 25 | tbh | 2.000 | Abkürzungs-Klasse |
| 26 | asap | 2.000 | Abkürzungs-Klasse |

Bewusst NICHT in dieser Runde (Scope-Disziplin, kleine Floors-Runde): lmao, hmu, sorry (65,
bestehende Tags unangetastet), thanks/hello/maybe (echte Wörter mit eigener Klasse, kein
Plan-Auftrag). Auf Wunsch des Chips nachträglich erweiterbar.

## 3. Nachbar-Check (§7d Regel 3, Pflicht)

Edit-Distanz-1-Nachbarn (folded, freq ≥ 20) gegen die CorrectionConfidence-Ratio-Mathematik
(known-word-Override braucht ≥ 100× bei Cost 1; 500×-Klasse für Auto-Override):
- really 10.000 vs rally 333 → Ratio 30× — kein stilles Flip-Risiko; `realy` (unbekannt) soll
  indeed still auf really feuern (gewollte Typos-Klasse).
- gonna 10.000 vs donna 110 → 91× < 100× — knapp, aber unter der Bar; donna als Exakt-Treffe
  unberührt (bekannte Wörter korrigieren nie).
- okay 10.000 vs kay 148 → 68× < 100× — safe.
- btw 3.000 vs bow 556 / fyi vs fbi 724 / thx 3.000 vs tax 2.009 — alle bekannten Nachbarn
  unterhalb jeder Override-Geometrie; die Ziel-Flächen selbst sind bekannt (kein
  Korrekturpfad auf sie). thx bleibt unangetastet von tax/th (beide bekannt).
- y'all 6.000: keine Nachbarn; `yall` → y'all ist Chip-first (INDEL-Kosten, D-544/D-571-Erwartung),
  still null — wird als Golden-Set-Fall gepinnt.
- pls/idk/ngl/brb/tbh/asap: Nachbar-Feld < 1.000 bzw. leer — keine Risiko-Geometrie.

Veto-Seiteneffekte (D-587-Semantik, EN freq ≥ 50 bewaffnet den Veto): die Anhebungen kreuzen die
50er-Schwelle für wanna/okay/thx/lol/pls/yeah/gotta/kinda/ngl/brb — keiner dieser Flächen liegt
1-Edit an einem echten deutschen Wort (geprüft gegen de/dict.tsv; DE kennt okay/OK/Lol/Wanna/IMO/
Yeah/THX selbst als D-583-Lehnwörter, also exakt bekannt → kein Korrekturpfad). Der Veto-Zensus
bleibt 44/44 whitelisted, 0 neu (gemessen). DE-Golden-Set muss Vorher=Nachher bleiben (Suite).

## 4. Verankerung (nach Freigabe)

1. Ledger ZUERST (§7c Regel 6): Q12 en `-` → `x`, source `D-583 (de) / D-591 (en)`;
   en-Summe 21 → 26.
2. dictionaries/en/version.txt 5 → 6 (Reseed-Zähler; der Plan-Text „3→4" war bei D-584 schon
   veraltet — D-588 heilte den Stamp auf 5).
3. DictionaryLoader.BUNDLED_DICTIONARY_VERSION 5 → 6 (M8-Pin, gleicher Commit).
4. LanguagePackCatalog: BUNDLED_ENGLISH_QUALITY 21 → 26, BUNDLED_ENGLISH_CORE_MISSING
   {Q07, Q12} → {Q07}; beide KDocs aktualisieren (PackQualityLedgerTest pinnt beide).
5. quality_gate.py: D-591-Erweiterung des en-Cuts — COLLOQUIAL_FLOORS (die 25 Flächen mit ihren
   dokumentierten Floors, Fold-Prüfung) neben dem D-575-Kontraktions-Floor; Gate-Header-Paragraph.
6. build_en_dict.py: Pipeline-Stage 11 (D-591) + check_colloquial_coverage (Gate-Spiegel).
7. EnglishDictionaryQualityEvaluationTest: D-591-Rot-Guards — Floors ≥ dokumentiertem Floor
   (Headroom-Pins) + Chip-Fälle (gonn→gonna, yall→y'all chip-first, btw/idk/fyi-Completion,
   realy→really still, DE-Golden-Set bleibt über die Suite abgedeckt).
8. Vorher/Nachher: temporärer JVM-Probe (D-590-Muster, Rangzeilen nach scratchpad) VOR und NACH
   dem Anwenden; DE-Golden-Set (GermanChatEvaluationTest) Vorher=Nachher; volle Suite beide
   Varianten; quality_gate.py beide Cuts grün; build_en_dict.py PASS.
9. App-Bump 1.3.46 → 1.3.47 (646 → 647) + Release-APK (Nutzer-Ruf), sha256 in den Bump-Commit.
10. Docs: History §605 (changelog-Zeile als Eröffnungssatz), Progress D-591, Plan-Header + M11-
    Sektion + §5-Stempel, Guide (Q12-Referenz en, §7d Regel 6/8 Gate-Anker-Update, Gate-§8-
    Erwähnung falls dort gecheckt), Catalog-KDocs.

## 5. Golden-Set-Erwartung (Vorher → Nachher, mit Headroom-Floors im Pin)

- btw/idk/fyi/tbh/omg/haha/nope/dunno/c'mon/asap: Completion fehlte (Junk-Fallback) → @1.
- gonna/wanna/ok/okay/really: Completion-Tiefe messbar hoch (Rang fern) → @1–@3.
- yall → y'all: chip-first, still null (D-571-Muster).
- realy → really: stille Reparatur feuert (Cost 1, Ratio sicher).
- DE-Seite: alle Floors Vorher = Nachher (EN-Daten ändern DE-Pfade nicht; veto_en 8/8 bleibt).
