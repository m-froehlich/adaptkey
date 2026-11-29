# AdaptKey — Plan: Wörterbuch-Qualität Next Level (Deutsch als Blaupause, Englisch mit Sonderrolle)

**Status: DONE — alle zwölf Maßnahmen M1–M12 erledigt (§581–§606); M12 (D-592) schloss 2026-11-29
als Ledger-Buchungs-Audit, der eigentliche Sprachpakete-Rollout läuft ledger-getrieben als eigene
Folge-Runden je Sprache weiter. Ist-Analyse abgeschlossen (vermessen 2026-11-26), Maßnahmen M1–M12 ausgearbeitet.
Alle vier Entscheidungen getroffen (2026-11-26, je der Empfehlung, siehe §4): Veto-Schwelle bauen
(M7), Verb-Tail Purge + Lemma-Erbe (M9+M10), Floors als Standard / Blend nur Doku (M5), Fragmente
gesenkt behalten (M1). Umsetzung in Runden (§5); jede Runde hat ihren eigenen ruhenden
Session-Chip (Seitenleisten-Gruppe „Wörterbuch-Runden") und startet erst auf ausdrücklichen
Start-Befehl in ihrem Chip. **M1 (D-581) erledigt 2026-11-28 (§581): DE-Pack 55 gepusht,
EN-Reseed 4, Gate mit Typability + Denylist; Abweichung von der M1-Datenliste: EN `amp`
bleibt (echte Verb-Familie amp/amping/amped, §4-Philosophie, Freigabe im Chip).**
**M2 (D-582) erledigt 2026-11-28 (§582): Golden-Set-Harness steht (203 kuratierte Fälle,
`GermanChatEvaluationTest` über die drei Geräte-Pfade), Baseline dokumentiert — die Kernzahl:
stille Chat-Typo-Reparatur Recall 44 % (die dakne-Klasse unter der MEDIUM-Bar); Vorher/Nachher
ist ab jetzt für jede Runde Pflicht.**
**M4 (D-584) erledigt 2026-11-28 (§590), per Nutzer-Call vor M3: DE-Bigramm-Revision
(1.230 Junk-Rows raus, 162 Geographie-ADDs, 113-Paar-Chat-Leiter — nextword_chat @12
39 % → 100 %) + erster EN-Refresh (3.135 Orphan-Rows raus, Greece re-added); Pack 56
gepusht, Q11 de+en gebucht, Reseed 5, Gate +3 Bigramm-Checks, beide Cuts grün; device-confirmed 2026-11-28 (§591).
Abweichungen: Pack-Nummer 56 statt 57 (M3 rückt auf 57), Kontraktions-Paare (`wie geht's`)
nach M3 verschoben — `geht's` ist noch nicht im dict. Nächste Runde: M3 (D-583,
DE-Messaging-Register + Apostroph-Kontraktionen, jetzt Pack 57 — die erste Runde, deren
sichtbarer Gewinn in diesen Zahlen steigt; sie erbt die golden-set-Vorher 0/6 Kontraktion,
0/7 Lexikon-Lücken und den silent-Recall 0,44).**
**M3 (D-583) erledigt 2026-11-28 (§592), Katalog per Chip-Call verbreitert (Welle 2): 213
kuratierte Aktionen (106 neue Chat-Oberflächen inkl. der 12 Kontraktionen `geht's`…`tut's`,
107 Register-Anhebungen — danke 49→15.000, ich→15.000, Mal→8.000, gestern 49→4.000 …),
ein Eintrag je wkey (Case-Kollisionen als Anhebung + OTHER-Tag). Golden-Set 203→211:
gap_lexicon 0→100 %, particle 100 % @1, greeting 96 % @1, Kontraktion 0→20/70/90 (@3-Floor 60,
Frequenzgeometrie dokumentiert: ist/war/hat-Nachbarn + Warschau-Präfix), silent-Recall
0,44→0,68 bei precision 1,00. M4-Nachlese `wie→geht's` 800 gelegt; Pack 57 byte-verifiziert
(Push über den eigenen git-Push), Q08+Q12 de gebucht (26→34), Catalog de 57/Q34, beide Gates
grün. Offen: M5 (Register-Verfahren), M6 (Konfusables-Audit), M7 (Veto-Schwelle), M9/M10,
M11, M12; der 1.3.35-Tester bekommt Pack 57 mit dem nächsten Gerätetest.**
**Device-Runde 2026-11-28 (§593) auf 1.3.36/636 + Pack 57: größtenteils bestätigt (Chips,
Kontraktionen, stille Reparaturen, Screen-Labels); gefunden: „Wie " schlug nicht geht's vor —
das Paar lag auf 800 (Rang 19 von 132 wie-Continuations, dichtestes Bigramm-Fenster, D-584-
Fensterregel) und fiel aus dem 12er-Fenster; Fix in Pack 58 (2400, Rang 3, Golden-Set-Fall
nachgetragen — 212 Fälle, @12 100 %). Pack-58-Re-Test: Import sauber gelandet (Installiert: 58;
„v57 · Q34" ist die Catalog-Kopie der 636-App); der „Wie "-Rest am Gerät ist Personal-Override
(learned-dominiertes Fenster, wkey-Duplikat-Slots die/Der, in/In, das/Das) — kein Datenfehler;
kleiner Follow-up-Kandidat gebucht: nextword-Fenster wkey-Dedup. Deployment-Lektion zweifach: CDN-/Browser-
Cache zwischen Push und Download (D-580-Sibling) und „ein Paar ohne Golden-Set-Fall ist ein
unvermessenes Paar" — die Fensterregel gilt auch für Nachtrags-Paare.**
**Device-Abschluss 2026-11-29 (§598): die ganze Kette bestätigt live auf 1.3.40/640 + de pack 58 —
Register-/Kontraktions-Chips, stille Reparaturen, dedupliziertes und bundled-gecasedetes
Next-Word-Fenster („Jetzt sieht es wirklich gut aus."). D-583 und D-603 device-confirmed.
Nächste Runden laut §5: M5 (Register-Verfahren), M6 (Konfusables-Audit), M7 (Veto-Schwelle),
M9/M10, M11, M12; der 1.3.18-Tester bekommt 1.3.40 + Pack 58 als nächsten Update-Pfad.**
**M5 (D-585) erledigt 2026-11-29 (§599): die Register-Kalibrierung steht als reproduzierbares
Verfahren im Guide (§7d, 9 Regeln) — kuratierte Floors als Standard, der Korpus-Blend als
dokumentierte Option (§4-3), de Referenz-Beispiel. Prozessrunde ohne Ledger-Buchung (Regel 7)
und ohne Daten-/Pack-Änderung; Golden-Set unverändert gemessen, Gates grün, Suite 2.046;
Bump 1.3.41/641 + Release-APK auf ausdrücklichen Nutzer-Ruf. Nächste Runde: M6 (D-586,
DE-Konfusables-Audit).**
**M6 (D-586) erledigt 2026-11-29 (§600): der Konfusables-Audit nach dem EN-D-573-Präzedenz -
658 stille Paare (>= AGGRESSIVEs 0.70) auf 0 außerhalb der kuratierten Blacklist geheilt
(521 Raises auf ceil(safeFreq/75): werfen/uns/hab/gebt/wen/wem-Klasse + Register-Floors
geschützt; 112 Junk-Zeilen raus: Fragmente, EN-Strays on/do/his-Klasse, archaische
Schreibungen, gemintete Falschformen; 7 Junk-Bigramme mit), Gate +D-586-Invariante
(de-Cut, 4-Wort-Spiegel exakt gepinnt), Golden-Set 210->238 (aks/kannen gemessen-gepinnt,
26 Kopfpaar-no_silent, safe_known 19->47 exakt sauber, alle Floors Vorher=Nachher),
Q10 de gebucht (34->37, Core-Referenz +Q10 geweitet), Pack 59 byte-verifiziert, beide
Gates grün. Nächste Runde: M7 (D-587, Veto-Frequenzschwelle, kleine Code-Runde). Runde 2026-11-29 auf Nutzer-Call geschlossen - keine konkrete Device-Testbarkeit, der Nachweis bleibt Gate/Golden-Set/Suite.**
**M7 (D-587) erledigt 2026-11-29 (§601): der D-106-Veto ist frequenzskaliert -
`knownInOtherLanguage` vetoiert erst ab `CorrectionConfidence.VETO_FOREIGN_FREQUENCY` = 50
in der jeweiligen Fremdsprache (neues `SuggestionProvider.frequencyOf`); alle fünf Aufrufstellen
erben. Die §1.8-Restklasse (alle EN-Frequenzen ≤ 20) ist damit frei, die D-164-Klasse
(sue 189/due 11.775) bleibt bewaffnet, die freigegebenen Flächen hält A-01 + die 500×-Ratio
(mutter→Butter: 216 vs 3.226 — der Nachbar ist seltener, Override 0,0). Empirie-Ergebnis:
der §1.8-Zensus war EN-only — andere installierte Sprachen vetohen ihr eigenes etabliertes
Wort weiter (grad hr 18.595, ort sv 11.298 …), gewollte je-Sprache-Semantik; das Default-Gerät
(de+en) gibt die Klasse frei. Golden-Set: alle Floors Vorher=Nachher; der D-586-aks-Pin wurde
dabei aufgedeckt und gelöst (Haltekraft war der EN-Veto AKS 18 im Harness, nicht die Confidence —
das Gerät feuert aks→als seit D-172 über den Blacklist-Waiver; der Harness spiegelt jetzt
Blacklist-Seeding + Waiver-Zweig, neue blacklist_waiver-Klasse 2/2 mit Floor 0,99, veto_en 8/8
mit week als Keep-side-Pin, safe_known 46/46). Gates PASS beide Cuts, Suite 2.047 grün, keine
Ledger-Buchung (Guide §7c Regel 7). Runde 2026-11-29 auf Nutzer-Call geschlossen - keine
konkrete Device-Testbarkeit (stiller Korrekturpfad, Golden-Set Vorher=Nachher), der Nachweis
bleibt Kalibrierung/Golden-Set/Suite. Nächste Runde: M9/M10 (D-589/D-590, Verb-Tail Purge +
Lemma-Erbe).**
**M8 (D-588) erledigt 2026-11-29 (§602): die Deployment-Invarianten sind Tests - `DeploymentPinsTest`
pinnt Catalog == `version.txt` == gehostetes Archiv (31/31 sauber, D-580-Kette mechanisiert) und
`BUNDLED_DICTIONARY_VERSION` == en-Stamp; der Pin fing die D-578-Drift-Klasse auf Ankunft: der
Stamp stand seit D-575 auf 1 gegen Zähler 5, auf 5 geheilt (Quell-Stempel, keine Daten-Bytes);
`build_en_dict.py` spiegelt den Check, Guide §7b hält die Gleichheit fest. Sichtbarkeit: Guide §7
macht die changelog-fähige Zeile je Runde zur Pflicht (Release-Zwilling zum feature-tips-Kanal).
Golden-Set Vorher=Nachher, Gates grün, Suite 2.050 (+3), keine Ledger-Buchung (§7c Regel 7,
namentlich). Protokoll: die EN-Runden D-568–D-576 wandern als Checkliste in den nächsten
Gerätetest (Inhalt seit Reseed 5 am Gerät, §591); der 1.3.18-Tester bekommt 1.3.44 + Pack 59.
Nächste Runde: M9/M10 (D-589/D-590).**
**M9 (D-589) erledigt 2026-11-29 (§603): der Verb-Schwanz ist weg - 5.372 freq≤1-Zeilen gemessen
(100 % VERB, D-462-Minting-Rest; das Planmaß 5.591 schrumpfte ehrlich durch D-586s Vorarbeit),
5.363 gepurgt, dict 189.586 → 184.223; die 9 D-584-Chat-Leiter-Formen (du→gehst-Klasse) bleiben
und heben auf max(Bigramm-Masse, 200) - die einzige inhaltliche Abweichung, chip-freigegeben
(scratchpad/d589_review_list.md). Ledger-Klasse Q17 neu (de 37→40, en n dokumentiert), Kernreferenz
+Q17, Guide §7c-Q17-Sektion, version.txt 60, Catalog 60/Q40, Pack 60 gebaut + byte-verifiziert
(Push = eigener git-Push), Golden-Set Vorher=Nachher (erwartet, Guide-Q17-Regel 5), Gates beide
Cuts grün, Suite 4.100 (2.050 je Variante), Bump 1.3.45/645 + Release-APK (Nutzer-Ruf).
Nächste Runde: M10 (D-590, Lemma-Familien-Erbe) - die §4-2-Paarung.**
**M10 (D-590) erledigt 2026-11-29 (§604): das Lemma-Familien-Erbe steht - chip-only in den
Completion-Pfaden über die D-412-Spalte (`max(own, β·F(lemma))`, β 0,1, Cap 5.000 - unter jedem
kuratierten Floor, die D-583-Kontraktions-Floors sitzen bei 6.000; PROPER_NOUN-Familien und
Selbst-Links ausgenommen; Fold-gleiche Exakt-Flächen (D-558-Slot) und die Fuzzy-Pools erben
bewusst nicht; die stillen Pfade bleiben own-frequenz-basiert, `CorrectionConfidence` unberührt).
Die Kalibrierung fischte zwei echte Kreuzungen: Cap 10.000 ließ `Macht`/`machen` über `mach's`
steigen (Cap → 5.000), dann kreuzten `Machs`/`Mach` (Exakt-Slot) und `Siebs`/`Sieb` (Fuzzy-Pool) —
strukturell gefixt durch die Completion-only-Eingrenzung; final alle Floors Vorher=Nachher
byte-exakt (Kontraktion 20/70/90, contraction_case @3 100 %), 7 Guardrail-Unit-Tests.
Ehrlichkeits-Befund: der Plan-Beispiel-Fall `kämen` trägt seit D-586/D-589 keinen Lemma-Link
mehr - das Erbe liest die Links, wie die Daten sie liefern (kein Minting); eine kleine
Link-Vervollständigungs-Datenrunde (Pack-61-Fenster, inkl. Link-Hygiene für die kriegen→Krieg-Klasse)
würde die kämen-Klasse ohne Code-Änderung aktivieren (getippt `kämen`: kamen 4.198×0,01=42 vs.
Erbe 482 → Rang 1). Gemessen: Probe über alle 38 gelinkten Low-Own-Kandidaten (Lemma ≥ 5.000,
own ≤ 200): 15 wandern hoch, 0 runter; Golden-Set `lemma_family` neu (11 Fälle): @3 18 % → 63 %,
@12 27 % → 100 %; beide Gates grün; keine Daten-/Pack-/Catalog-Änderung, keine Ledger-Buchung
(Guide §7c Regel 7); Bump 1.3.46/646 + APK. Device-confirmed 2026-11-29 (Nutzer-Zyklus auf
1.3.46/646, „Klappt alles“). Offen: M11 (D-591), M12 (D-592).**
**M11 (D-591) erledigt 2026-11-29 (§605): die EN-Umgangssprache-Floors sind gelandet - 14
Anhebungen + 11 Adds mit dokumentierten Floors (EN-Ankerbänder well/now/very/just/always;
okay/OK auf den de-D-583-Spiegelwerten), Junk-Tags → OTHER, ein Eintrag je wkey; die zehn
bisher fehlenden Abkürzungsflächen messen Rang 0 (Junk-Chips) → Rang 1, thx 2 → 1, der stille
realy→real-Flip drehte auf realy→really, yall zeigt y'all ab Rang 5 (die Hall-Reimklasse als
dokumentierter Rest, Vorher=Nachher); Gate +COLLOQUIAL_FLOORS (25 Flächen, en-Cut), Q12 en
gebucht (21 → 26), Reseed 6, Catalog v6 · Q26, coreMissing {Q07}; beide Gates grün, Suite
2.062 je Variante; Bump 1.3.47/647 + APK. Device-confirmed 2026-11-29 (Nutzer-Zyklus auf
1.3.47/647, „Alles bestätigt“ - die Rang-1-Completions, die realy→really-Stillheilung,
yall→y'all, die v6 · Q26-Zeile; Regressionssonden sauber, kein Irritant). Offen: M12 (D-592).**
**M12 (D-592) erledigt 2026-11-29 (§606): die Runde schloss als Ledger-Buchungs-Audit + Doku
(Nutzer-Lesart: das Ledger hat Rollout-Tracking und Verfahrens-Doku übernommen — „hauptsächlich
Dokumentation"). Teil 1, das Audit: M1–M11 sämtlich verifiziert gebucht (Q09 de+en retro,
Q08+Q12 de, Q11 de+en, Q10 de, Q17 de + en als dokumentiertes n, Q12 en) bzw. dokumentiert ohne
Buchung (M2/M5/M7/M10, §7c Regel 7); Score-Gegenproben de 40 / en 26 gehalten, beide Gates PASS,
Golden-Set + beide Pin-Tests grün im Vorher-Lauf. Eine echte Buchungslücke gefunden und im Commit
geheilt: **Q13 en retroaktiv gebucht** — D-513 Phase E hatte die Union-Merge-Removals
(`b=*;c=÷;d=°…` → `a=;o=;u=;s=`) aufs gebündelte EN-Asset selbst angewandt, die D-597-Archäologie
(über Catalog-Entry-Kommentare gefahren) verpasste das kommentarlose gebündelte EN;
`BUNDLED_ENGLISH_QUALITY` 26 → 27 im selben Commit (M8-artiger Pin), die built-in-Zeile liest ab
dem nächsten Build `v6 · Q27`, kein Pack/Reseed/App-Bump (Anzeige-/Pin-Konstante, kein Inhalt).
Doku-Korrekturen: Ledger-Kopf-n-Beispiel → Q17/en (der einzige echte n-Fall), Guide-Q05-Satz zu
de (Kapitalisierungssprache bucht die Klasse nie), Q10 in die Core-Aufzählung des KDoc.
Beobachtungen ohne Änderung: en Q03/Q04/Q06/Q07 bewusst offen (kein Lemma-Format), Q13 ro/uz in
deren eigenen Runden prüfen. Teil 2 (Abarbeiten der offenen Zellen, el → es → fr …) läuft
ledger-getrieben als eigene Datenrunden je Sprache nach Klassen-Prozedur mit §7c-Regel-6-
Buchungsordnung — nicht mehr Stoff dieses Plans. Kein dict.tsv-Sweep; Audit-Zwischenartefakt
`scratchpad/d592_audit_report.md` chip-freigegeben.**
Origin: Nutzer-Anfrage (2026-11-26). Die Wörterbuch-Qualität soll „auf ein neues Level“: bessere
Chips, besser funktionierende Auto-Korrektur, echter messbarer und sichtbarer Mehrwert. Deutsch ist
die Blaupause; Englisch hat eine Sonderrolle, weil es **immer mitkonsultiert** wird (D-106-Veto,
A-03-Klassifikator-Fallback) und seine Qualität deshalb in *allen* installierten Sprachen wirkt.
Auslöser ist das Feedback eines Testnutzers, dem die Chips „sehr minderwertig“ erscheinen — er steht
allerdings noch auf **1.3.18**: Ihm fehlen damit elf App-Versionen an Chip-/Korrekturarbeit
(D-544 bis D-572, v1.3.19–v1.3.29) **und** die deutschen Pack-Runden 53/54 (D-567/D-577/D-580).
Sein Eindruck misst also teilweise einen Stand, den das Repo längst verlassen hat — er ist aber
zugleich der beste Beleg dafür, dass Daten- und Code-Runden nur so gut sind wie ihr *Ankommen*
beim Bestandsgerät (M8).

Dieser Plan bündelt die Ist-Analyse (beide Wörterbücher neu vermessen, Runtime-Pipeline ausgewertet)
und leitet daraus zwölf Maßnahmen ab. Er steht bewusst neben dem abgeschlossenen
`english-dictionary-quality.md` (D-567–D-580): dessen Muster (Review-Listen, Gate-Denylist,
Regressionstest über die realen Daten, Device-Test-Protokoll) wird hier verallgemeinert und auf
Deutsch übertragen.

Identifier: D-581 ff. (M1=D-581, M2=D-582, M3=D-583, M4=D-584, M5=D-585, M6=D-586, M7=D-587,
M8=D-588, M9=D-589, M10=D-590, M11=D-591, M12=D-592). History ab §581, Versionen ab 1.3.30/630
für Code-Runden; Datenrunden ohne Bump (D-545-Präzedenz), Pack-Runden mit version.txt + zip +
`LanguagePackCatalog`-Bump (D-497-Konvention) und Push an das gehostete Archiv (D-580-Lektion).

---

## 0. Kurzfassung

- **M1 (D-581, sofort):** Markup-Artefakt-Sweep über DE **und** EN — `nbsp` steht im deutschen
  Wörterbuch auf **Rang 21** (134.624), im englischen auf **Rang 75** (23.034); dazu Entity-Fragmente
  (`jpg` Rang 115, `amp`/`lt`/`reg`/`GT`/`Lt` …) und **333 Zeilen mit eingebetteten Leerzeichen/Klammern**
  („des Nord“ 916, „(des) Französisch“ 463). Nicht tippbar, polluieren Präfix-Chips, Bucket-Scans und
  Bigramm-Kontexte. Gate-Denylist für beide Sprachen verankern.
- **M2 (D-582, Basis für alles Weitere):** Golden-Set-Harness — ein deutscher Chat-Satzbestand
  (~200–300 Fälle) als JVM-Evaluationstest nach dem `FusionEvaluationTest`-Methyl: chip@1-Trefferquote,
  stille Korrektur Precision/Recall. Erst **messbar machen, dann verbessern**; jede folgende Runde
  liefert Vorher/Nachher-Zahlen für die History. Tuning der „not yet device-tuned“-Konstanten
  (`FUZZY_COST_DECAY`, `PREFIX_LENGTH_DECAY`, Trigram-Backoff) wird damit erst möglich.
- **M3 (D-583, größter sichtbarer Hebel):** DE-Messaging-Register + Apostroph-Kontraktionen.
  Der Kernbefund der Analyse: das Wörterbuch misst Umgangssprache mit enzyklopädischer Waage —
  `jedoch` Rang 74 (27.743) vs. `ich` Rang 352 (5.153), `danke` Frequenz **49**, `bitte` nur als
  „Bitte“ (472), `tschüss`/`okay`/`haha`/`super`/`kriegen`/`nix` **fehlen ganz**; **null**
  Apostroph-Zeilen („geht’s“, „gibt’s“ …) — D-544 läuft wie in EN vor D-571 ins Leere. Kuratierter
  Floors-Katalog (~300–600 Wörter, dokumentierte Rangliste nach D-571-Muster).
- **M4 (D-584):** Bigramm-Revision: 1.199 verwaiste Rows, englische Leakage-Paare in der
  **deutschen** Tabelle („bar→from“ 816, „university→of“ 591), `nbsp`-Kontexte; Chat-Kontexte
  taub (`ich`→ 39 Continuations, `danke`→ **0**, `hab`→ 1). EN-Bigramme (80.000 Rows) seit je
  unrefreshet. Verfahren + Rebuild dokumentieren.
- **M5 (D-585):** Register-Kalibrierung als **Verfahren** für alle Sprachen: reproduzierbare
  Mischung aus Enzyklopädie- und Umgangsregister — entschieden (2026-11-26, §4): **kuratierte
  Floors als Standard**, der Korpus-Blend (OpenSubtitles/`wordfreq`, Build-Zeit-only) wird nur
  als dokumentierte Option im Guide geführt; Guide-Sektion, Formel, Review-Liste.
  Heilt auch die `NOUN_REFERENCE_FREQUENCY`-Sättigung (D-227) an der Wurzel —
  der D-545-Handbump („jetzt“) wird zum Regelfall.
- **M6 (D-586):** DE-Konfusables-Audit nach dem EN-D-573-Präzedenz: QWERTZ-Scan, seltene Seite
  heben, Junk-Paare entfernen, Gate-Invariante. Ziel wie EN: **0 stille Risikopaare** außerhalb der
  kuratierten Blacklist.
- **M7 (D-587, entschieden):** Veto-Restklasse: 34 whitelistete, **legitime** seltene EN-Wörter
  (`gab`, `ort`, `mutter`, `praxis`, `spiel`, `grad` …) blockieren als `knownInOtherLanguage`
  deutsche stille Korrekturpfade auf genau diesen Oberflächen. Pruning ist erschöpft (D-569);
  verbleibt nur der code-seitige Frequenz-Schwellen-Veto (Entwurf M10 des alten Plans) — entschieden
  (2026-11-26, §4): Schwelle bauen.
- **M8 (D-588, begleitend ab Runde 1):** Deployment-Pins + Sichtbarkeit: Tests pinnen
  Catalog-Version == `version.txt` (D-579-Lektion) und Reseed-Disziplin für EN-Assets (D-578);
  Änderungsprotokoll pro Runde; Interplay mit `feature-tips.md`; Gerätebestätigungen der
  EN-Datenrunden (D-568–D-576 formal offen) ins Test-Protokoll aufnehmen.
- **M9 (D-589, entschieden: Purge + Lemma-Erbe):** Verb-Schwanz (D-462-Rest): **alle** 5.591 Zeilen mit Frequenz ≤ 1
  sind gemintete Verbformen (`abenteuere` …) — Purge plus M10-Lemma-Erbe (D-590).
- **M10 (D-590, optional, nach M9):** Lemma-Familien-Ranking: chip-only Frequenz-Erbe über die
  bestehende Lemma-Spalte (88.082 Links, 0 verwaist) — `kämen` (52) erbt aus `kommen`, ohne dass
  Daten geminted werden (die `ands`-Lektion von D-568 verbietet Build-Zeit-Minting). Auto-Korrektur
  unverändert, daher regressionsarm.
- **M11 (D-591):** EN-Umgangssprache-Runde: `gonna` 52, `wanna` 30, `ok` 59, `okay` 23, `btw`/`idk`/
  `fyi`/`y’all` fehlen — kleine Floors-Runde + Gate-Erweiterung, fährt mit dem nächsten
  Assets-Bump (Reseed 3→4).
- **M12 (D-592, zuletzt):** Blaupausen-Rollout: Gate-Defaults, Register-Floors und Konfusables-Audit
  als wiederverwendbare Schritte für die ~30 bestehenden Packs; Native-Speaker-Review-Umbrella
  (Progress, Zeile ~1576) bleibt davon unberührt offen. — **Neu gefasst 2026-11-28:** das
  Qualitäts-Ledger aus `pack-quality-indicator.md` (D-597) übernimmt Rollout-Tracking und
  Disposition; M12 restriert sich auf Verfahrens-Doku je Klasse + Abarbeiten der offenen
  Ledger-Zellen (siehe M12-Sektion).

Aufwand: M1 eine Session, M2 ein bis zwei, M3/M4 je ein bis zwei (Datenrunden mit Review-Listen),
M5 eine (Dokumentation + optional Korpus-Anbindung), M6 eine, M7 eine kleine Code-Runde,
M8 begleitend klein, M9/M10 je eine (entschieden: Purge + Erbe), M11 eine kleine, M12 offen (Paketzug).

---

## 1. Ist-Situation (vermessen 2026-11-26)

### 1.1 Deployment-Stand (warum der Testnutzer „minderwertige“ Chips sieht)

- App: aktuell 1.3.29/629 (D-572). Der Tester steht auf 1.3.18/618 — ihm fehlen v1.3.19–v1.3.29:
  D-544 (Apostroph = Wortzeichen), D-545–D-548 („jetzt“-Chip-Stack, Provider-Proximity-Fix),
  D-557 (A-03 leert die Leiste nicht mehr), D-558 (Konkurrenz-Kleinbuchstaben-Gate), D-572
  (EN-Pinning-Stoppwörter) — und, weil EN gebündelt fährt: die kompletten EN-Datenrunden
  D-567–D-576 plus D-578-Reseed.
- Deutsch: Pack 53/54 (D-567 `Dur`-Frequenz, D-577 Orphan-Lemmas) erreichen ihn erst per
  Pack-Import (D-580: das gehostete Archiv war selbst noch auf 52 — Push-Disziplin ist Teil von M8).

### 1.2 DE-Volumen und -Struktur (`dictionaries/de/dict.tsv`)

- **189.781 Zeilen.** Frequenz-Buckets: ≤ 1: 5.591 (2,9 %) · 2–5: 17.939 (9,5 %) · 6–20: 89.032
  (46,9 %) · 21–100: 54.517 (28,7 %) · 101–1000: 19.988 (10,5 %) · > 1000: 2.714 (1,4 %).
- POS: NOUN 110.356 · ADJECTIVE 30.899 · OTHER 23.074 · VERB 13.960 · NOUN,OTHER 4.732 ·
  NOUN,VERB 691 · Rest kleiner. Lemma-Links 88.082 (46,4 %), **0 verwaist** (D-577).
- Charakter-Sanität sauber: 0 Case-Kollisionen, 0 Bindestrich-Zeilen, **0 Apostroph-Zeilen**,
  9 Zeilen mit Ziffern (`km²`-Klasse), 2.247 ALL-CAPS.
- Top-30 ist bis auf **Rang 21 `nbsp` (134.624)** reine Funktionswort-Front — der Artefakt ist
  Frequenz-Rang-21 und damit der höchstfrequente Nicht-Funktionswort-Eintrag des Wörterbuchs.

### 1.3 Befund A — Register-Skew (der Kernbefund für Chip-Qualität)

Die Frequenzen messen Wikipedia-Register; Chat-/Nachrichten-Register ist die eigentliche Domäne
einer Tastatur. Messwerte (de):

| Wort | Frequenz | Rang | Einordnung |
|---|---|---|---|
| jedoch | 27.743 | 74 | enzyklopädisch, 5× über „ich“ |
| jetzt | 15.000 | 112 | D-545-Handbump — der Blaupausen-Fall |
| ich | 5.153 | 352 | Chat-Top-10-Wort |
| mal | 4.147 | 488 | Chat-Partikel |
| du | 2.226 | 1.043 | Chat-Top-15-Wort |
| bitte (nur „Bitte“) | 472 | 5.847 | Chat-Top-30-Wort |
| wirklich | 646 | 4.312 | Alltag |
| halt (Partikel) | 192 | 13.135 | Alltag |
| **danke** | **49** | **39.989** | Chat-Top-30-Wort |
| **gestern** | **49** | 40.057 | Alltag („heute“ dagegen Rang 89) |
| hallo | 165 | — | Gruß |
| grüße („Grüße“) | 18 | — | Grußformel-Schluss |
| tschüss, okay, haha, super, toll, cool, nix, kriegen, moin, ciao, servus, hey, deins/meins | **fehlen** | — | Chat-Kernbestand |

Konsequenz in der Runtime: Chip-Rang und `CorrectionConfidence` sind log-Frequenz-getrieben
(`forUnknownToken`, `NOUN_REFERENCE_FREQUENCY` 2000/D-227) — Alltagswörter verlieren gegen
enzyklopädische Nachbarn, stille Korrekturen auf Alltagsziele (`dakne`→`danke`) bleiben unter der
MEDIUM-Bar. Genau das fühlt sich als „minderwertige Chips“ an. EN zeigt dasselbe Muster schwächer:
`gonna` 52 (Rang 23.719), `wanna` 30, `ok` 59, `okay` 23; `btw`/`idk`/`fyi`/`y’all` fehlen.

### 1.4 Befund B — Markup-/Artefakt-Reste (DE **und** EN)

- DE: `nbsp` 134.624 (Rang 21), `jpg` 14.825 (Rang 115), `lt` 175, `Trade` 197, `Bull` 157,
  `reg` 131, `amp` 65, `copy` 35, `deg` 14; Domain-/TLD-Fragmente `de` 13.799.
- EN: `nbsp` **23.034 (Rang 75 — Top-100!)**, `GT` 265, `Lt` 186, `ndash` 341, `mdash` 180,
  `amp` 142. Die D-575-Denylist kannte diese Klasse nicht; sie ist in beiden Sprachen lebendig.
- Schaden: Chips für 3+-Zeichen-Präfixe (`nbs…`), Slot-Besetzung in den
  Korrektur-Bucket-Scans (`CANDIDATE_LIMIT` 2000, freq-DESC), Bigramm-Kontexte (`nbsp→km²` 1.323),
  und alle korpus-abgeleiteten Kalibrierungen (`LearnedBigramBoost` wurde z. B. gegen die
  bigram.tsv kalibriert, `nbsp`-Zeilen eingeschlossen).

### 1.5 Befund C — nicht-tippbare Zeilen (DE)

- **333 Zeilen mit eingebetteten Leerzeichen/Klammern:** `des Nord` 916, `des Ost` 782,
  `(des) Französisch` 463, `(des) Russisch` 332, `der Venus` 208, `des Khmer` 203 … — Genitiv-
  Splitter aus dem Tokenisieren. Keine davon ist jemals tippbar (Leerzeichen finalisiert das Token);
  sie belegen Präfix-Buckets (`des…`!) und Korrektur-Scans.
- 221 lowercase NOUN-only-Zeilen, darunter echte Casing-Verletzungen (`text` 5.076 als
  NOUN-only-Kleinform) neben dem Müll der Klasse oben.
- Archaik-Rest (D-206-Politik: Blacklist, nicht Purge): `aßt` 1 (VERB, Lemma `essen`),
  `buk`/`wob`/`gor` je 1.

### 1.6 Befund D — Apostroph-Lücke Deutsch

**0** Apostroph-Zeilen in DE — exakt der Zustand, den EN vor D-571 hatte: D-544 (Apostroph ist
Wortzeichen, ab 1.3.19) läuft ins Leere, „geht’s“/„gibt’s“/„ist’s“/„war’s“/„hat’s“/„kommt’s“ sind
nicht bekannt. Erwartung aus §575 (EN-M4-Korrektur): `gehts`→`geht’s` wird wie `dont`→`don’t`
**Chip-first** sein (INDEL-Kosten halten die stille Bar hoch) — der Wert liegt im Chip, nicht in
der stillen Korrektur, und ist als solcher zu pinnen.

### 1.7 Befund E — Bigramme (`dictionaries/de/bigram.tsv`, `assets/en/bigram.tsv`)

- DE: 79.937 Rows, 10.121 verschiedene Prev-Wörter; Top-200-Unigramme sind 198× abgedeckt — die
  Basis ist gesund **für enzyklopädische Kontexte**. Chat-Kontexte sind taub:
  Continuations von `ich` **39**, `jetzt` **9**, `mal` **32**, `hab` **1**, `danke` **0**
  (Gegenprobe: `der` 5.109, `die` 4.448). Next-Word-Chips nach „Ich “ funktionieren für einen
  Neunutzer damit fast nur aus dem persönlichen Lernen — der Register-Skew von §1.3 wirkt hier
  verdoppelt.
- **1.199 verwaiste Rows** (Wort nicht im dict.tsv): Mischklasse — enzyklopädische Mehrwort-Splitter
  (`max→planck` 285, `der→udssr` 295, `saudi→arabien` 297) und **englische Leakage-Paare in der
  deutschen Tabelle** (`bar→from` 816, `university→of` 591, `academy→of` 269, `museum→of` 261,
  `institute→of` 220). 13/9 Rows mit nicht-alpha-Schlüsseln (`km²`-Klasse).
- EN: 80.000 Rows, seit dem ersten Build **nie refreshet**, Quelle derselbe Wikipedia-Dump
  (`english-dictionary-quality.md` M10-Rest „EN-Bigram-Auffrischung“).

### 1.8 Befund F — Veto-Restklasse (EN-Sonderrolle, konkret)

Der D-106-Veto-Zensus (EN-Frequenz ≤ 20, DE-Frequenz ≥ 300) liegt nach D-569/D-576 bei **34
whitelisteten Oberflächen** — Sweep-Spitze: `gab` (en 7/de 12.521), `ort` (4/4.151), `mutter`
(6/3.226), `sten` (10/2.108), `praxis` (15/1.917), `gar` (6/1.842), `spiel` (11/1.766), `grad`
(15/1.435), `bares`/`barer` (4 und 13 gegen je 1.250), `casanova`, `bip`. Es sind **legitime, aber seltene
englische Wörter** — Daten-Pruning kann sie nicht entfernen, ohne EN-Tippen zu beschädigen, und
Frequenz-Anhebung hilft nicht, weil der Veto nur `knownInOtherLanguage` prüft, ohne Frequenz.
Solange das so ist, bleibt die stille Korrektur deutscher Typos, die genau auf diese 34
Oberflächen landen, tot. Der im alten Plan zurückgestellte Code-Entwurf („M10: Veto mit
Frequenz-Schwelle, z. B. ≥ 50 in der Fremdsprache“) ist die Lösung — entschieden
(2026-11-26, §4): Schwelle bauen.

### 1.9 Befund G — Verb-Schwanz (D-462-Rest)

Alle 5.591 Zeilen mit Frequenz ≤ 1 sind VERB-Zeilen — der konservative D-462-Import (§483) hat
nie attestierte Formen mit Floor 1 geminted (`abenteuere`, `abenteuerst`, …). Die B1/B2-Analyse
liegt in Progress (D-462); die Entscheidung ist gefallen (2026-11-26, §4): Purge plus
M10-Lemma-Erbe. Die Runde gehört in diesen Plan, weil der Schwanz Bucket-Kapazität und Junk-Chips
am langen Ende kostet.

### 1.10 Befund H — Verfahrens-/Code-Befunde

- **Ranking-Konstanten ohne Device-Tuning:** `FUZZY_COST_DECAY` 0.01 (KDoc: „considered starting
  point, not yet device-tuned“), `PREFIX_LENGTH_DECAY` 0.3, Trigram-Backoff 0.4, Wide-Fuzzy-Budget.
  Ohne Golden-Set (M2) ist jedes Tuning Blindflug.
- **Lemma-Spalte ungenutzt:** gelesen wird sie nur in `sameWordFamily()` (D-404-Familien-Veto).
  Kein Familien-Frequenz-Erbe im Ranking — `kämen` (52) verliert gegen enzyklopädische Nachbarn,
  obwohl `kommen` riesig ist.
- **POS fließt nicht in den Ranking-Score** (nur Kapitalisierung, Confidence-Noun-Flag, Split-Gate).
- **DE-Konfusables nie systematisch auditiert:** EN hat D-573 (780 Anhebungen, 134 Entfernungen,
  0 stille Paare); DE hat nur die kuratierte Blacklist plus Einzelfälle (D-330/D-480/D-558).
- **Gate-Lücken:** `quality_gate.py` kennt Artefakt-Denylist und Kontraktions-Floors nur für
  `--lang en`; Deutsch hat keine Denylist (`nbsp` hätte sie gefangen), keine Typability-Prüfung
  (Leerzeichen/Klammern), keine lowercase-NOUN-Prüfung für Kapitalisierungssprachen, keine
  Bigramm-Hygiene.
- **Deployment unverankert:** D-578 (Reseed vergessen) und D-579 (Catalog 52 vs. Pack 53/54)
  sind je als Lektion dokumentiert, aber kein Test pinnt die Invarianten.
- EN-Colloquial/Register und EN-Bigramm-Refresh sind benannte Reste des alten Plans (M10 dort).

---

## 2. Ziele

1. **Top-100 beider Wörterbücher artefaktfrei** und im Gate verankert: `nbsp`-Klasse, Entity-
   Fragmente und nicht-tippbare Zeilen = 0 in DE und EN; Re-Introduktion scheitert am Gate.
2. **Chat-Register messbar vertreten:** kuratierter Messaging-Basiswortschatz mit dokumentierten
   Floors; im Golden-Set steigt die chip@1-Trefferquote für Gruß-/Alltags-Szenen deutlich über die
   M2-Baseline (Zahl je Runde in der History).
3. **Next-Word lebt auch ohne persönliche Historie:** Chat-Funktionswort-Kontexte (`ich`, `du`,
   `hab`, `jetzt`, `mal`) haben jeweils ≥ 50 saubere Continuations; verwaiste und fremdsprachige
   Bigramm-Rows = 0, im Gate verankert.
4. **Auto-Korrektur auf EN-Niveau:** DE-Konfusables-Audit abgeschlossen — 0 stille Risikopaare
   außerhalb der kuratierten Blacklist (D-573-Präzedenz); Veto-Restklasse (§1.8) gelöst per
   Frequenz-Schwelle (entschieden 2026-11-26) und mit Kalibrierfällen regressionsgepinnt.
5. **Apostroph-DE produktiv:** Top-Kontraktionen („geht’s“-Klasse) vorhanden, `gehts`→`geht’s`
   als Chip gepinnt (chip-first-Erwartung aus §575), Satzanfangs-/§6-Wechselwirkung getestet.
6. **Messbarkeit als dauerhafter Zustand:** Golden-Set-Harness + Vorher/Nachher je Runde; die drei
   „not yet device-tuned“-Konstanten sind kalibriert und dokumentiert.
7. **Ankommen garantiert:** Catalog-/Reseed-Invarianten als Tests; jede Datenrunde ist am
   Bestandsgerät nachweisbar (Import-Check im Protokoll, D-580-Muster).

Nicht-Ziele: Neuaufbau des DE-Korpus von Null; Bundled-Trigramme (S-07 bleibt personal-only);
Tier-3-Mini-LLM; die anderen Sprachpakete außer dem M12-Rollout-Rahmen.

---

## 3. Maßnahmen

### M1 — Markup-Artefakt- und Typability-Sweep (DE+EN) — D-581, sofort

- **DE:** `nbsp`, `lt`, `amp`, `reg`, `copy`, `deg`, `Trade`/`Bull`-Klasse entfernen; die
  333 Leerzeichen-/Klammer-Zeilen entfernen (Review-Liste vor dem Anwenden; einzelne wie
  `der Venus` als Compound-Kandidaten prüfen, nicht restaurieren); lowercase-NOUN-Hygiene
  (`text`→`Text`-Klasse, klein halten); Archaik-Rest `aßt`/`buk`/`wob`/`gor` blacklisten
  (D-206-Politik, nicht purgen).
- **EN:** `nbsp`, `GT`, `Lt`, `ndash`, `mdash`, `amp` entfernen — Erweiterung der D-575-Denylist.
- **Review-Klasse (entschieden 2026-11-26, §4):** tippbare Token-Fragmente `jpg` (Rang 115),
  `www`, `http`, `de` werden **gesenkt behalten** (Frequenz ≤ ~200, OTHER-Tag — Nutzer tippen
  „jpg“ in Chats real), Denylist nur für die echte Markup-Klasse.
- **Gate:** `quality_gate.py` bekommt (a) die Denylist-Klasse sprachneutral als Basis-Check,
  (b) die Typability-Prüfung (kein Leerzeichen/`(``)` in der Oberfläche; Apostroph erlaubt),
  (c) für Kapitalisierungssprachen (`--capitalises-nouns`) die lowercase-NOUN-only-Prüfung.
  DE- und EN-Gate laufen danach grün; DE-Runde fährt als Pack 55 (version.txt + zip + Catalog + Push).

### M2 — Golden-Set-Harness (Messbarkeit zuerst) — D-582

- `GermanChatEvaluationTest` nach dem `FusionEvaluationTest`-Muster (reale `dict.tsv`+`bigram.tsv`
  über `DictionaryAssetParser` in den In-Memory-Store; `assumeTrue` wenn der Baum fehlt).
- Bestand: ~200–300 kuratierte Fälle aus echten Chat-Situationen — Gruß-/Abschlussformeln,
  Alltags-Partikel-Szenen, Typos mit erwarteter stiller Korrektur (`dakne`→`danke`-Klasse),
  Typos mit bewusst **erwartetem** Nicht-Eingriff (`knownInOtherLanguage`, `dur`-Klasse),
  Umlaut-/ß-Fälle, Compound-Prefix-Fälle, Kontraktions-Fälle („gehts“), Next-Word-Kontexte
  („Ich “, „hab “, „jetzt “). Fälle als kuratierte TSV im Test-Baum, jede mit Erwartung
  (Chip-Slot, still, kein Eingriff) und Kategorie.
- Metriken: chip@1/chip@3-Trefferquote, stille-Korrektur Precision/Recall je Kategorie;
  **Baseline-Messung auf dem Ist-Stand dokumentieren** (Zahlen in die History-Section der
  ersten Runde), danach Vorher/Nachher je Maßnahme.
- Dasselbe Harness erweitert das Tuning: `FUZZY_COST_DECAY`, `PREFIX_LENGTH_DECAY`,
  Trigram-Backoff und Wide-Fuzzy-Budget werden über den Fallbestand kalibriert (Ziel: die drei
  KDoc-„not yet device-tuned“-Marker in `DictionarySuggestionProvider.kt` werden zu dokumentierten,
  getesteten Werten); Device-Gegenprobe pro Tuning-Runde (§575-Muster).

### M3 — DE-Messaging-Register + Apostroph-Kontraktionen — D-583

- **Kuratierter Floors-Katalog** (~300–600 Einträge, dokumentierte Rangliste nach dem
  D-571-Muster — für Chat-Vokabular gibt es kein korpus-äquivalentes Formen-Paar-Muster):
  Gruß/Abschluss (`danke`, `bitte`, `hallo`, `tschüss`, `grüße`, `moin`, `ciao`, `servus`, `hey`,
  `hi`, `dankeschön`, `gerne`-Anhebung), Chat-Partikel/Alltag (`mal`, `halt`, `eben`, `wohl`,
  `irgendwie`, `eigentlich`, `wirklich`, `vielleicht`, `gestern`, `gleich`, `moment`),
  umgangssprachliche Formen (`kriegen`/`kriegst`/`kriegte`, `nix`, `deins`/`meins`, `haha`/
  `hahaha`/`hehe`, `okay`, `super`, `toll`, `cool`), Pronomen-Anhebung (`ich`, `du`, `wir`-Klasse
  an Chat-Realität koppeln). Lehnwörter bewusst erlaubt (`sorry`, `nice`, `ok` — die
  D-569-Whitelist-Philosophie für die Rückrichtung); Review-Liste vor dem Anwenden.
- **Apostroph-Kontraktionen:** `geht's`, `gibt's`, `ist's`, `war's`, `hat's`, `kommt's`,
  `bleibt's`, `mach's`, `gib's`, `sieh's` … als feste, dokumentierte Rangliste (Frequenz-Floors
  ≥ 1.000-Äquivalent), inkl. §6-Satzanfangs-Fall und D-196-Chip-Case-Test im Golden-Set.
- Oberflächen-Politik: ein Eintrag je Wort (wkey-Fold + D-196-Case-Match genügt);
  `Danke`-Satzanfang über §6-Auto-Caps, nicht über zweite Oberfläche.
- DE-Runde als Pack 56; Golden-Set-vorher/nachher mitliefern (M3 ist die erste Runde, an der
  sich der sichtbare Mehrwert zahlenmäßig zeigt).

### M4 — Bigramm-Revision (DE-Rebuild-Hygiene, EN-Refresh) — D-584

- **DE-Hygiene:** 1.199 verwaiste Rows aufteilen — Mehrwort-Splitter (`planck`, `udssr`,
  `arabien`) prüfen und die **Wörter** ins dict.tsv aufnehmen oder die Row entfernen;
  englische Leakage-Paare (`bar→from`, `university→of`, …) entfernen; `nbsp`-Kontexte fallen
  mit M1 mit; nicht-alpha-Schlüssel (`km²`-Klasse) in dict.tsv-Anhang oder entfernen.
- **Chat-Kontext-Abdeckung:** Anrede-/Gruß-/Alltags-Paare ergänzen (`wie geht's`, `hallo du`,
  `gute nacht`, `alles klar`, `bis bald`/`bis später`, `liebe grüße`, `viele grüße`,
  `macht sinn`, `ich habe`, `ich bin`, `hab dich` …) — als feste dokumentierte Ergänzungsliste
  mit Floors, keine Korpus-Erfindung.
- **Verfahren:** Bigramm-Rebuild mit Satzgrenzen-Wächter und Hygiene-Gate (Verwaiste = 0,
  Nicht-alpha = 0, fremdsprachige-Leakage-Prüfung gegen die eigenen Kernvokabulare) im
  `Language-Contribution-Guide` dokumentieren; EN-Bigramm-Refresh (M10-Rest des alten Plans)
  nach demselben Verfahren, Ziel-Aufwand klein halten (Refresh statt Neuaufbau).
- DE-Runde als Pack 57 (oder mit M3 kombiniert, wenn die Review-Listen gleichzeitig fertig sind).
- **Erledigt 2026-11-28 (§590), vor M3 (Nutzer-Call):** als Pack 56 (M3 erbt 57). Die
  Kontraktions-Paare (`wie geht's`-Klasse) sind bewusst nach M3 verschoben — `geht's` existiert
  erst nach M3s dict-ADDs; alle übrigen Paare der Liste sind gelandet (113, fenster-kalibriert).
  Messung: Orphans 44.916 exakt vs. **1.628 runtime-gefoldet** (Lookup-Semantik des Stores ist
  die messende), verwaiste Rows sind **lebende Junk-Chips** (`nextWords`-Fallthrough), Q11
  de+en gebucht, nextword_chat @12 39 % → 100 %.

### M5 — Register-Kalibrierung als Verfahren (alle Sprachen) — D-585

- M3 heilt Deutsch mit kuratierten Floors; M5 macht daraus ein **reproduzierbares Verfahren**:
  dokumentierte Mischformel aus Enzyklopädie- und Umgangsregister. Entschieden (2026-11-26, §4):
  **kuratierte Floors pro Sprache als Standard** (bewährt, billig, transparent); der Build-Zeit-Blend
  mit einem informalen Korpus (z. B. OpenSubtitles-Frequenzlisten oder `wordfreq`-Daten, Lizenz und
  Attribution in `CREDITS.md`, App bleibt offline) wird nur als **dokumentierte Option** geführt —
  keine Korpus-Anbindung in dieser Planrunde.
- Formel, Schwellen und Review-Listen als neue Sektion im `Language-Contribution-Guide`;
  de ist Referenz-Beispiel. Synergie: die `NOUN_REFERENCE_FREQUENCY`-Sättigung (D-227) trifft
  nach der Kalibrierung tatsächlich seltene Nomen statt enzyklopädisch überhöhter Alltagswörter;
  der D-545-Handbump („jetzt“) wird zum Regelfall mit Verfahren.
- **Erledigt 2026-11-29 (§599):** das Verfahren steht als Guide-§7d (9 Regeln: Register-Zensus,
  Floors-Leiter je Klasse mit de-Ankerbändern, Pflicht-Nachbar-Check gegen die
  CorrectionConfidence-Ratio-Mathematik, ein-Eintrag-je-wkey, Review-Liste vor jedem
  dict.tsv-Schrieb, Golden-Set-Rot-Guards mit Headroom, Ledger-/Push-Disziplin, Blend-Option mit
  CREDITS.md-Lizenz+Attribution und Build-Zeit-only, D-227-Wurzelheilung); Q12s Klassen-Sektion
  und die §7c-Verweis-Stelle zeigen auf §7d. Bewusst keine Ledger-Buchung (Regel 7 — Prozess wie
  M2), keine Daten-/Pack-Änderung; Golden-Set unverändert gemessen, beide Gate-Cuts PASS, Suite
  2.046 grün. Bump 1.3.41/641 + Release-APK (Nutzer-Ruf; Doku-Runden bumpen normal nicht —
  Abweichung dokumentiert). Nächste Runde: M6.

### M6 — DE-Konfusables-Audit (D-573-Präzedenz) — D-586

- `confusables_scan.py`-Methode auf dem QWERTZ-Grid gegen das aktuelle DE-Wörterbuch; seltene
  Seite anheben (`ceil(safe/75)`-Muster), Junk-Paare entfernen, strittige Fälle in die
  Review-Liste; Ergebnis in die Gate-Invariante (DE: 0 stille Paare außerhalb der kuratierten
  Blacklist `GermanRules.bundledConfusablesBlacklist()`).
- Kalibrierfälle (`aks`/`als`, `konnen`/`kannen`, `dir`/`dur`-Klasse) in den Golden-Set aufnehmen.

### M7 — Veto-Restklasse: Frequenz-Schwelle (entschieden: bauen) — D-587

- Die 34 whitelisteten legitimen EN-Wörter (§1.8) blockieren deutsche stille Korrekturpfade auf
  ihren Oberflächen. Pruning ist erschöpft; Datenheilung ist falsch (legitime EN-Lesarten).
  Übrig bleibt nur der Code-Weg: `knownInOtherLanguage` wird frequenzskaliert (Entwurf M10 des
  alten Plans: Veto erst ab Fremdfrequenz ≥ Schwellwert, Kalibrierung über `CorrectionConfidence`-
  Konstanten-Muster; Verdrahtung `AdaptKeyService.kt` ~Zeile 5617/8910).
- Gegenrisiko benennen und mit Kalibrierfällen pinnen: ein seltenes englisches Wort, das 1-Edit
  von einem deutschen Wort entfernt ist, verliert seinen Schutz (`sue`/`die`-Klassik, D-164).
  Entschieden (2026-11-26, §4): Schwelle bauen. Code-Runde mit Bump; der Schwellwert wird über
  die M2-Golden-Set-Gegenfälle kalibriert, bevor er festgezogen wird.

### M8 — Deployment-Pins + Sichtbarkeit — D-588, begleitend ab Runde 1

- **Test-Pins:** (a) `LanguagePackCatalog`-Version == `version.txt` je gepinnter Sprache
  (D-579-Regression); (b) `BUNDLED_DICTIONARY_VERSION` == `dictionaries/en/version.txt`
  (D-578-Regression — jede EN-Asset-Änderung erzwingt beide Dateien im selben Commit);
  (c) EN-Gate-Artefakt-Erweiterung aus M1 übernimmt die Denylist-Pflege.
- **Protokoll:** je Datenrunde der Nachweis „erreicht Bestandsgerät“ (Pack-Import am Gerät,
  D-580-Muster); die formal noch nicht gerätebestätigten EN-Runden (D-568–D-576) in den
  nächsten Gerätetest mit aufnehmen.
- **Sichtbarkeit:** je Runde eine changelog-fähige Zeile; Interplay mit `feature-tips.md`
  (die Auto-Korrektur-Tipps machen stille Verbesserungen für den Nutzer sichtbar); dem
  1.3.18-Tester das Update + Pack-54-Import als erste Maßnahme zurichten — sein Feedback nach
  dem Update ist die echte Baseline des „minderwertige Chips“-Berichts.

### M9 — Verb-Schwanz: Purge + Lemma-Erbe (entschieden) — D-589

- 5.591 freq-1-Verbzeilen (§1.9). Entschieden (2026-11-26, §4): **(c) Purge + Ersatz durch das
  M10-Runtime-Erbe** — die nie attestierten Formen fliegen (B1/B2-Analyse aus D-462 als
  Grundlage für die Review-Liste), echte seltene Formen werden über D-590 bedient. Die Runde
  ist eine Datenrunde (Purge) mit direkt anschließender M10-Code-Runde.
- **Erledigt 2026-11-29 (§603):** Stand bei Umzug 5.372 Zeilen (100 % VERB; D-586 hatte echte
  Freq-1-Formen angehoben und gemintete Falschformen entfernt). 5.363 gepurgt, dict
  189.586 → 184.223; die 9 D-584-Chat-Leiter-Formen (`du →`-Bigramme, Masse 100–260) bleiben
  und heben auf max(Bigramm-Masse, 200) — chip-freigegebene Abweichung zur „alle fliegen“-
  Formulierung, sonst Gate-Orphans + D-584-Rollback. Ledger Q17 (de 37→40, en n), Guide §7c
  Q17-Sektion, Pack 60 (byte-verifiziert), Golden-Set Vorher=Nachher, beide Gates grün,
  Suite 4.100; Bump 1.3.45/645 + APK. M10 (D-590) folgt als die §4-2-Paarung.

### M10 — Lemma-Familien-Ranking (optional, nach M9) — D-590

- Chip-only Frequenz-Erbe über die bestehende Lemma-Spalte: für Kandidaten mit niedriger
  Eigenfrequenz und gültigem Lemma-Link fließt ein gedämpfter Anteil der Lemma-Frequenz
  in den Ranking-Score (`max(own, β·F(lemma))`, β device-tuniert über M2). Kein Build-Zeit-Minting
  (die D-568-`ands`-Lektion), keine Änderung an `CorrectionConfidence` — stille Korrektur bleibt
  own-frequenz-basiert, deshalb regressionsarm. Guardrails: kein Erbe in PROPER_NOUN-Familien,
  Cap gegen Top-Frequenz-Dominanz. M10 ist der Ausgleich für die in M9 gepurgen seltenen, aber
  echten Flexionsformen (`kämen`, `gegangen`-Klasse) — der Nutzer hat Purge + Erbe gemeinsam
  entschieden (2026-11-26, §4).
- **Erledigt 2026-11-29 (§604):** die chipScore-Completion-Wurzel im `DictionarySuggestionProvider`
  (Präfix-Pfade + D-116-Compound erben; Fuzzy-Pools und Fold-gleiche Exakt-Flächen bewusst nicht,
  `bestCorrection`/`diacriticRestoration` bleiben auf dem plain `score`); β 0,1, Cap 5.000 (unter
  jedem kuratierten Floor), PROPER_NOUN- und Selbst-Link-Guard. Die Kalibrierung fischte zwei echte
  Kreuzungen (Cap 10.000: `Macht`/`machen` über `mach's`; danach `Machs`/`Mach` und `Siebs`/`sieben`)
  und formte daraus die Completion-only-Eingrenzung - final alle Floors Vorher=Nachher. Der
  Plan-Beispiel-Fall `kämen` hat real keinen Lemma-Link (D-586/D-589-Vorlauf) — dokumentiert, kein
  Minting; eine kleine Link-Vervollständigungs-Datenrunde (inkl. Link-Hygiene) ist der
  Nachzieh-Hebel. Golden-Set 241 → 252 (lemma_family 11 Fälle, @3 18 % → 63 %), Suite grün, Gates
  beide Cuts PASS, keine Ledger-Buchung (Regel 7), Bump 1.3.46/646 + APK.
  Device-confirmed 2026-11-29 (§604-Addendum).

### M11 — EN-Umgangssprache-Runde — D-591

- Kleine Floors-Runde: `gonna`, `wanna`, `ok`, `okay`, `really`-Klasse anheben; `btw`, `idk`,
  `fyi`, `thx`, `pls`, `y'all` (Kontraktion nach D-571-Ranglisten-Muster) ergänzen; Review-Liste;
  EN-Gate um Colloquial-Floors erweitern. Fährt mit dem nächsten Code-Bump als Reseed 3→4
  (D-578-Muster, vom M8-Pin erzwungen).
- **Erledigt 2026-11-29 (§605), als Guide-§7d-Runde nach dem D-583-Präzedenz:** der Zensus
  (scratchpad/d591_census.py) setzte den EN-Chat-Kern auf Rang 20.900-60.854 gegen die
  EN-Ankerbänder (well 18.471 Rang 106 / now 10.526 / very 9.077 / just 5.846 / always 3.552);
  25 chip-freigegebene Aktionen (scratchpad/d591_review_list.md): 14 Anhebungen auf bestehender
  Zeile (ein Eintrag je wkey, keine Umbenennungen - de-D-583-Präzedenz; Junk-Tags → OTHER:
  OK/okay/LOL/THX/PLs/IMO/BRB/NGL) + 11 Adds (btw/idk/fyi/y'all/omg/haha/nope/dunno/c'mon/tbh/
  asap, kanonische lowercase-OTHER-Flächen). Messung (Probe, 28 Fälle, Vorher/Nachher): die
  zehn fehlenden Flächen Rang 0 → 1, `thx` 2 → 1 (vor dem Fuzzy-Riesen `the`), `realy` Chip
  6 → 2 **und** der stille Flip drehte von `real` (falsch) auf `really` - die Anhebung heilte
  eine falsche stille Korrektur; `nope` verlor das falsche stille `hope`; die bereits
  vorhandenen Anhebungen sind Rang-1-Rot-Guards mit Headroom (Vorher = Nachher); `yall` →
  y'all ab Rang 5 sichtbar - dokumentierter Rest: die Cost-1-Substitutionsklasse (Hall/tall/
  -all-Reime) bleibt vor der INDEL-Apostroph-Fläche, der falsche Hall-Silent ist Vorher=
  Nachher; Kalibrier-Iteration 12.000 maß identisch, zurück auf den freigegebenen Floor 6.000.
  Nachbar-Check alle Konkurrenten < 100×-Override; Veto-Zensus 44 → 43 (THX verließ die
  ≤-20-Bande), Whitelist intakt; DE-Golden-Set Vorher = Nachher. Gate +D-591-COLLOQUIAL_FLOORS
  (25 Flächen, fold-insensitiv, en-Cut; §7d-Regel-6-Promotion gelandet), build_en_dict.py
  spiegelt (Stage 10), Evaluation-Rot-Guards (Floors, Rang-1-Klasse, realy/nope-Heilungen,
  y'all-Pins). Ledger Q12 en zuerst (21 → 26), version.txt 5 → 6 (der Planstext „3→4" war
  seit D-584 überholt - D-588 heilte den Stamp auf 5), BUNDLED_DICTIONARY_VERSION 6, Catalog
  v6 · Q26 + coreMissing {Q07}; beide Gates PASS, Verify PASS (88.744 Rows), Suite 2.062 je
  Variante; Bump 1.3.47/647 + APK. Offen bleibt für en nur Q07.
- **Device-confirmed 2026-11-29 (Nutzer-Zyklus auf 1.3.47/647, „Alles bestätigt“): die
  Rang-1-Completions (fyi/omg/btw/asap/tbh-Klasse), die realy→really-Stillheilung, thx vor
  the, yall→y'all auf der Leiste und die v6 · Q26-Zeile lesen sich sauber; die
  Regressionssonden (dont→don't, de-Kontraktionsklasse) unverändert, kein Irritant, nichts
  wieder geöffnet.**

### M12 — Blaupausen-Rollout auf die Sprachpakete — D-592

- **Neu gefasst 2026-11-28:** das Qualitäts-Ledger aus `pack-quality-indicator.md` (D-597) übernimmt
  die Rollout-Disposition dieses Meilensteins — die Maßnahmeklassen des Ledgers sind die
  verallgemeinerte Blaupause (Deutsch bleibt ihr Referenz-Beispiel, nicht ihr Inhalt). „Was fehlt
  in Sprache X" ist eine Spaltenlese: alle Klassen mit `-` in Xs Spalte, priorisiert nach Nutzung
  (de, en fertig; dann el, es, fr …). Die **ausführliche Verfahrens-Doku je Klasse** ist Teil von
  D-597 (dort im Contribution-Guide gelandet) — nicht mehr Aufgabe dieses Meilensteins. M12
  restriert sich damit auf zwei Teile: (1) das **Buchungs-Audit**: prüfen, ob die Runden M1–M11
  ihre Maßnahmen sauber ins Ledger gebucht haben — die Runden-Sessions kennen den Ledger nicht,
  M1 (D-581, Q09 de+en) ist retrospektiv gebucht, M2 (D-582, Golden-Set-Harness) ist Prozess ohne
  Buchung; (2) das **Abarbeiten der offenen Zellen** Sprache für Sprache. Gate-Defaults
  (Typability, Denylist, Verwaiste-Bigramme), Register-Floors und Konfusables-Audit bleiben die
  ersten auszubuchenden Klassen; jede Anwendung bucht im selben Commit wie
  version.txt/Catalog/Push. Der Native-Speaker-Review-Umbrella (Progress) bleibt davon unberührt
  und offen.
- **ERLEDIGT 2026-11-29 (§606): Teil 1 (Buchungs-Audit) sauber — eine Lücke gefunden und
  geschlossen (Q13 en, der D-513-Phase-E-Rest am gebündelten Asset, retro gebucht;
  `BUNDLED_ENGLISH_QUALITY` 26 → 27); Teil 2 (offene Zellen) an das Ledger übergeben: Spaltenlese
  je Sprache, Anwendungen als eigene Datenrunden nach Klassen-Prozedur (§7c/§7d). Plan DONE,
  wandert in den done-Ordner.**

---

## 4. Entscheidungen (alle getroffen am 2026-11-26, je der Empfehlung)

1. **Veto-Frequenzschwelle (M7):** ~~ja/nein?~~ — **entschieden: bauen.** `knownInOtherLanguage`
   wird frequenzskaliert (Schwellwert ~50, kalibriert über die `CorrectionConfidence`-Konstanten und
   die D-164-Gegenfälle als Regression im M2-Golden-Set).
2. **Verb-Schwanz (M9):** ~~Purge / Behalten mit Floor / Purge + M10-Erbe?~~ — **entschieden:
   (c) Purge + M10-Erbe.** Die D-568-Minting-Lektion bleibt respektiert (kein Build-Zeit-Minting),
   die echten Formen werden trotzdem bedient.
3. **Register-Verfahren (M5):** ~~Floors oder Korpus-Blend?~~ — **entschieden: Floors als Standard,
   Blend nur Doku.** Kuratierte Floors je Sprache; der Blend wird als Verfahrensoption im Guide
   dokumentiert und erst angeschaltet, wenn ein Pack die Floors-Manpower nicht hergibt.
4. **Tippbare Fragment-Klasse (M1):** ~~behalten oder entfernen?~~ — **entschieden: gesenkt
   behalten.** `jpg`/`www`/`http`/`de` bleiben (Frequenz ≤ ~200, OTHER-Tag), Denylist nur für die
   echte Markup-Klasse.

## 5. Vorgeschlagene Reihenfolge

1. **M1** (D-581) sofort — Quick Win, Gate-Verankerung, DE-Pack 55. — **ERLEDIGT 2026-11-28 (§581):
   DE 189.430/79.393, EN 88.732/79.839, Pack 55 gepusht, Reseed 4, `amp`-Abweichung dokumentiert.**
2. **M2** (D-582) direkt danach — Baseline auf dem bereinigten Stand, dann gilt Vorher/Nachher
   für alle weiteren Runden.
3. **M3** (D-583) — der sichtbare Kern (Register + Kontraktionen), **jetzt Pack 57** (M4 hat
   Pack 56 genommen, Nutzer-Call 2026-11-28); M3 übernimmt zusätzlich die Kontraktions-Paare
   aus M4s Chat-Kontext-Liste (`wie geht's`-Klasse).
4. **M4** (D-584) — Bigramm-Revision, ~~Pack 57~~ **Pack 56**; EN-Refresh parallel klein.
   — **ERLEDIGT 2026-11-28 (§590), vor M3: DE 189.592/78.260, EN 88.733/76.719, Pack 56
   gepusht, Reseed 5, Q11 de+en gebucht, nextword_chat @12 39 → 100.**
5. **M5** (D-585) — Verfahrensdokumentation (Blend nur als dokumentierte Option, §4-3 entschieden).
   — **ERLEDIGT 2026-11-29 (§599): Guide-§7d steht (9 Regeln), Blend dokumentiert, bewusst keine
   Ledger-Buchung (Prozessrunde), Bump 1.3.41/641 + APK auf Nutzer-Ruf.**
6. **M6** (D-586) — DE-Konfusables-Audit.
   - **ERLEDIGT 2026-11-29 (§600): 658 stille Paare -> 0 außerhalb der Blacklist,
   DE 189.698 -> 189.586 Zeilen/78.254 Bigramm-Rows, Pack 59, Q10 de 34 -> 37,
   Gate-Invariante im de-Cut, Golden-Set 210 -> 238.**
7. **M7** (D-587) — entschieden (Schwelle bauen), kleine Code-Runde mit Bump.
8. **M8** (D-588) begleitend ab Runde 1; der 1.3.18-Tester bekommt als allererstes das
   Update + Pack-Import und testet danach erneut. — **ERLEDIGT 2026-11-29 (§602): die drei Pins
   stehen (`DeploymentPinsTest`: Catalog == version.txt == Archiv 31/31, BUNDLED_DICTIONARY_VERSION
   == en-Stamp), die en-Stamp-Drift 1→5 ist geheilt, Suite 2.050; Tester-Pfad jetzt 1.3.44 + Pack 59.**
9. **M9/M10** (D-589/D-590) — entschieden (Purge + Erbe), Datenrunde + direkt anschließende
    Code-Runde.
    - **M9 ERLEDIGT 2026-11-29 (§603): 5.363 freq-1-Verbzeilen raus (9 D-584-Leiter-Formen
    gehalten + angehoben), DE 189.586 → 184.223 Zeilen, Pack 60, Q17 de gebucht (37 → 40),
    Golden-Set Vorher=Nachher, Gates grün, Suite 4.100; Bump 1.3.45/645 + APK. M10 (D-590)
    ist die nächste Runde.**
    - **M10 ERLEDIGT 2026-11-29 (§604): das chip-only Lemma-Erbe steht - Completion-Pfade only
    (β 0,1, Cap 5.000 unter jedem kuratierten Floor, PROPER_NOUN/Selbst-Link-Guard; Fuzzy-Pools und
    Fold-gleiche Exakt-Flächen erben bewusst nicht), lemma_family 11 Fälle neu (@3 18 % → 63 %),
    alle übrigen Floors Vorher=Nachher, Suite grün, Gates PASS, keine Ledger-Buchung (Regel 7);
    Bump 1.3.46/646 + APK. Device-confirmed 2026-11-29 („Klappt alles“).
    Offen: M11 (D-591), M12 (D-592).**
10. **M11** (D-591) — kleine EN-Runde auf dem Wege.
    — **ERLEDIGT 2026-11-29 (§605): 14 Anhebungen + 11 Adds mit dokumentierten Floors,
    Gate +COLLOQUIAL_FLOORS, Q12 en gebucht (21 → 26), Reseed 6, Catalog v6 · Q26,
    die zehn fehlenden Flächen Rang 0 → 1, realy-Silent-Heilung real → really; Bump
    1.3.47/647 + APK. Device-confirmed 2026-11-29 („Alles bestätigt“).
    Offen: nur noch M12 (D-592).**
11. **M12** (D-592) — Rollout, wenn die Blaupause steht; Tracking/Disposition über das
    Qualitäts-Ledger (`pack-quality-indicator.md`, D-597), siehe M12-Sektion.
    — **ERLEDIGT 2026-11-29 (§606): Buchungs-Audit grün (eine Lücke: Q13 en, retro gebucht,
    en 26 → 27), die offenen Zellen ledger-getrieben an Folge-Runden übergeben; Plan DONE.**

Jede Runde: eigene D-Nummer, eigener Commit, History/Progress je Runde (ab §581), Review-Liste
vor jedem Datensweep, Golden-Set-Zahlen je Runde (ab M2). Code-Runden bumpen (ab 1.3.30/630),
DE-Datenrunden fahren als Pack 55/56/57 mit Catalog+Push, EN-Asset-Runden erzwingen Reseed-Bump
(M8-Pin).

**Chips-Betrieb:** jede Runde läuft in ihrer eigenen, ruhenden Session (Seitenleisten-Gruppe
„Wörterbuch-Runden“). Ein Chip führt seine Runde nur auf ausdrücklichen Start-Befehl im Chip
aus; davor hält er sich an den Bereitschafts-Protokolltext aus seiner Ersteinrichtung. Parallel-
Runden am gleichen Wörterbuch sind verboten (Review-Listen und Pack-Versionen kollidieren) —
eine Runde nach der anderen, in der Reihenfolge oben.

---

## 6. Referenzen (name-only / projektwurzel-relativ)

- `english-dictionary-quality.md` — der abgeschlossene EN-Zyklus, dessen Muster (Review-Listen,
  Gate-Denylist, reale Daten-Regressionstests, Device-Protokoll) dieser Plan verallgemeinert.
- `feature-tips.md` — Sichtbarkeitskanal für still wirkende Verbesserungen (M8).
- `doc/books/AdaptKey-Progress.md` — Open-TODOs: D-462-Rest (Verb-Tail), Homograph-Sweep
  (D-368-Nachsatz), Native-Review-Umbrella, EN-Gerätebestätigungs-Stubs.
- `doc/recipes/AdaptKey-Language-Contribution-Guide.md` — Pack-/Pipeline-Prozess; M5/M4/M12
  ergänzen ihn (Register-Kalibrierung, Bigramm-Verfahren, Rollout).
- `pack-quality-indicator.md` — das Qualitäts-Ledger (D-597): Rollout-Tracking und Disposition für
  M12 (siehe M12-Sektion); jede Runde dieses Plans bucht ihre Maßnahme je Sprache im selben Commit
  wie version.txt/Catalog/Push.
- `dictionaries/quality_gate.py`, `dictionaries/confusables_scan.py`, `dictionaries/lemma_check.py`
  — die Gate-/Scan-Werkzeuge, die M1/M4/M6 erweitern.
- `dictionaries/de/` (Pipeline: `extract_wiktionary_nouns.py`/`extract_wiktionary_verbs.py`/
  `extract_wiktionary_adjektive.py`, `konjugation.py`,
  `build_zip.py`), `dictionaries/en/build_en_dict.py` (Verify-Muster für M11).
- `app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt`
  (Ranking, nicht-getunte Konstanten — M2), `CorrectionConfidence.kt` (Frequenz-Sättigung — M5/M7),
  `AdaptKeyService.kt` ~Zeile 5617/8910 (D-106-Veto — M7), `SqliteDictionaryStore.kt` (Lemma-/POS-
  Konsum — M10), `LanguagePackCatalog.kt` + `DictionaryLoader.kt` (Deployment-Pins — M8).
- Tests: `FusionEvaluationTest.kt` (Harness-Muster für M2), `EnglishDictionaryQualityEvaluationTest.kt`
  (Daten-Pin-Muster für M1/M6/M11), `JetztRankingEvaluationTest.kt` (Einzelfall-Muster).
