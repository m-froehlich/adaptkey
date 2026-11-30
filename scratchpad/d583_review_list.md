# D-583 (M3) Review-Liste — DE Messaging-Register + Apostroph-Kontraktionen

**Stand vor der Anwendung:** dicts/de/dict.tsv nach D-581 (Artefakt-Sweep) + D-584 (Bigramm-Revision),
Pack 56 → diese Runde fährt als **Pack 57**. Maschinenformat: `scratchpad/d583_actions_final.tsv`.
Anwenden erst nach Chip-Freigabe (`scratchpad/d583_apply.py apply`).

## Vorher (gemessen 2026-11-28, GermanChatEvaluationTest auf dem Ist-Stand)

- `gap_lexicon` (tschüss/tschüs/ciao/okay/haha/krass/deins): **0 % hit@1/@3/@12** — alle 7 Miss
- `contraction` (gehts/gibts/ists/wars/hats/machs): **0 %** — z. B. `gehts → got: Gents geht gehrst`
- `greeting`-Miss: `grü → grün/Grüne` (`Grüße` 18 zu schwach), `gru → Grund` (`Gruß` 55)
- `particle`-Miss: `eh → Ehe eher` (23)
- `typo_chat` silent recall **0,44** / precision 0,89 — dankw→danke, hallp→hallo, bittn→bitte,
  gester→gestern, moinn→moin … alle ohne Eingriff (Ziele zu niedrigfrequent für die MEDIUM-Bar)
- unverändert sauber: veto_en 8/8, silent_pinned (dur→dir) 2/2, umlaut 10/10, safe_known 19/19

## Politik (aus dem Plan + Store-Mechanik)

- **Ein Eintrag je wkey** (Store-Key = `word.lowercase()`, PRIMARY KEY). Kandidaten mit Case-Variante
  (`Hallo`, `Mal`, `Bitte`, `Super`, `Moment` …) werden als **Anhebung der existierenden Zeile**
  gebucht — Frequenz max(ist, Floor), POS-Tag um OTHER erweitert (Register-Lesart, `danke`-Präzedenz
  NOUN,VERB,OTHER). Keine zweite Oberfläche, kein `Danke`-Doppelposten (§6-Auto-Caps + D-196-Chip-Case).
- NEU-Zeilen nur auf freiem wkey. Lemma-Spalten bestehender Zeilen bleiben unangetastet.

## Aktionsliste — 213 Aktionen (106 NEU, 107 ANHEBEN; Welle 2 nach Chip-Call „Katalog breiter")

### A) Gruß/Abschluss/Bedanken — 21
Anheben: danke 49→**15000**, Bitte 472→**15000**, Hallo 165→**10000**(+OTHER), Hey 28→**10000**(+OTHER),
Hi 115→**10000**, Moin 18→**6000**(+OTHER), Grüße 18→**4000**(+OTHER), Gruß 55→**2500**,
gerne 511→**4000** · Neu: tschüss **10000**, tschau/ciao/servus/dankeschön **6000**,
bitteschön/merci/tschö **2500**, grüezi/ade/hallöchen **1500**

### B) Zustimmung/Reaktion — 12
Anheben: OK 800→**4000**, Super 275→**4000**(+OTHER), Cool 39→**2500**, Toll 27→**2500**,
Nice 20→**2500**(+OTHER), sorry 33→**2500**, Mega 48→**1500**(+OTHER), Top 874→**1500**
· Neu: okay **10000**, krass **2500**, wow **2500**

### C) Lachen/Interjektion — 30
Anheben: Lol 8→**1500**, OMG 11→**1500**(+OTHER), HM 25→**1500**, ah 60→**1500**, OH 284→**1500**,
Ach 118→**1500**, och 31→**1000**, Na 369→**1500**, naja 900→**1500**, joa 350→**1000**, Jo 83→**1000**,
tja 500→**1500**, NÖ 18→**1500**(+OTHER), ne 253→**1500**, jein 150→**1000**, ey 21→**1000**, Yo 34→**1000**
· Neu: haha **2500**, hahaha/hehe/hihi/ähm/öhm/ohje/hmm **1500**, hmpf/äh/hä/häh/joa-los/boah/digga **1000**
(genau: hmpf 1000, äh 1000, hä 1000, häh 1000, boah 1000, digga 1000)

### D) Pronomen-Anhebung (Chat-Realität) — 8
ich 5153→**15000**, du 2226→**12000**, wir 2536→**10000**, mich 888→**8000**, mir 1162→**8000**,
dich 2275→**8000**, uns 1167→**6000**, euch 219→**6000** (dir bleibt 12713 — Floor hält)

### E) Chat-Partikel/Modal — 21
Anheben: Mal 4147→**8000**(+OTHER — der Partikel), Halt 192→**4000**(+OTHER), Moment 494→**4000**(+OTHER),
eh 23→**4000**, eben 586→**4000**, wirklich 646→**4000**, gestern 49→**4000**, eigentlich 1513→**3000**,
vielleicht 964→**3000**, irgendwie 73→**3000**, gleich 2765→**3000**, genau 2733→**3000**, klar 1300→**3000**,
echt 118→**3000**, egal 134→**2500**, übrigens 79→**2000**, evtl 126→**1500**, VLT 8→**1500**(+OTHER)
· Neu: ehrlich **2000** (ADJECTIVE), eig **1000**
· dokumentiert ohne Änderung (schon über Floor): wohl 3380, bestimmt 2995

### F) Chat-Abkürzungen — 7
Anheben: LG 57→**1500**, HD 172→**1000**(+OTHER), HDL 19→**1000**(+OTHER), ka 109→**1000**, KP 107→**1000**
· Neu: mfg **1500**, ild **1000**

### G) Umgangsverben/Imperative — 44
Anheben: Kriegen 333→**2500** (wkey kriegen), kriegst/kriegt/kriegte/gekriegt je →**1500**,
Chatten 44→**2500**, chatte/chattest/chattet/gechattet je →**1000**, Mach 220→**3000** (wkey mach),
GiB 95→**3000** (wkey gib), Posten 413→**2000**, Poste 15→**1000**(+VERB), postest 1→**1000**,
postet 1→**1000**, gepostet 1→**1000**
· Neu: checken **2500**, zocken **2500**, chillen **2000**, labern **2000**, googeln **2000**,
simsen/spammen/mailen **1500** — je mit 3–5 kuratierten Formen (1000, lemma-Verweis auf den Infinitiv):
checke/checkst/checkt/gecheckt · zocke/zockst/zockt/gezockt · chille/chillst/chillt/gechillt ·
laber/laberst/labert/gelabert · googel/googelt/gegoogelt · simst/gesimst · spamme/spammt/gespammt ·
maile/mailst/mailt/gemailt

### H) Umgangspronomen/Substantive — 4
nix 29→**2500**, nich 9→**1500** · Neu: deins **2500**, Meins 9→**2500**

### I) Apostroph-Kontraktionen (Plan-Rangliste, 1.000-Äquivalent als Untergrenze) — 12 NEU
geht's **15000** (> geht 4983 → hit@1) · gibt's **12000** · ist's **8000** · mach's **6000**
(mach fehlte → hit@1) · war's **5000** · hat's **5000** · kommt's **4000** · gib's **3000**
(gib/GiB-Registereintrag → hit@1) · bleibt's **3000** (> bleibt 2099 → hit@1) · sieh's **2000** ·
läuft's **2000** (> läuft 554 → hit@1) · tut's **1500** (> tut 201 → hit@1)

### Welle 2 (nach Chip-Call „Katalog breiter") — 45 zusätzliche Aktionen
· Neu: vllt/idl/pff/mhm/öh/pfui/igitt/bäh **1000**, geil **2500** (ADJECTIVE), scheiße **3000**
(ADJECTIVE, kuratiert), gratuliere **2000**, adieu/grüßle **1000**, nervst/nervt/genervt/mecker/
meckerst/meckert/gemeckert/daddle/daddelt/gedaddelt **1000** (lemma-Verweis), meckern **1500**,
daddeln **1500**
· Anheben: Huch 20→**1000**(+OTHER), witzig 17→**1500**, nett 12→**2000**, schade 33→**2000**,
verdammt 62→**2500**, Prost 117→**1500**(+OTHER), Mahlzeit 63→**1000**(+OTHER), Salut 17→**1500**,
bald 2789→**3000**, sofort 1014→**2000**, stimmt 201→**2500**, einverstanden 135→**1000**,
logisch 162→**2000**, ggf 427→**1000**, klicken 20→**2000** + klicke/klickst/klickt/geklickt 1→**1000**
(M9-Vorsorge), Nerven 107→**1500**(+VERB — Verb-Lesart „nerv nicht!“)
· dokumentiert ohne Änderung (schon über jedwedem Floor): später 16296, bzw 14776

## Randfälle und ehrliche Anmerkungen

1. **@1-Geometrie der Kontraktionen:** geht's/gib's/bleibt's/sieh's/läuft's/tut's/mach's schlagen ihren
   Verbform-Nachbarn und treffen @1. gibt's/kommt's landen @2–3, ist's/war's/hat's @3 (Nachbarn
   ist 169180 / war 81209 / hat 31433 — die Frequenzskala wird nicht zugunsten von @1-Pins
   verzerrt). Golden-Set-Floor daher **hit@3 ≥ 80 %** für `contraction` (Vorher 0 % überall).
2. **Umfang 213 < Plan-Band ~300–600:** kuratiert konservativ — alle im Plan genannten Klassen
   vollständig (Gruß/Abschluss, Partikel, Umgangsformen, Pronomen, Lehnwörter, Kontraktionen) plus
   Welle 2 nach Chip-Call, keine Füllkandidaten. Nachschub-Klassen (z. B. mehr regionaler
   Wortschatz, dritte Verb-Welle) bleiben als Q12-Veredelung offen.
3. **Case-Kollisions-Befunde:** `GiB` (Gibibyte-Einheit, wkey gib) und `Mach` (Mach-Zahl, wkey mach)
   bekommen die Imperativ-Lesart über die Frequenz-Anhebung (VERB-Tag ist jeweils schon vorhanden),
   Oberflächen bleiben `GiB`/`Mach`. Chip-Anzeige via D-196/capitalise.
4. **Lemma-Befund (dokumentiert, nicht geändert):** `kriegst/kriegt/kriegte/gekriegt` tragen
   Lemma **Krieg** statt kriegen-Verb-Stamm (historischer D-577-Stand, wkey-basiert kein Orphan).
   Korrektur gehört in die M10-Lemma-Familien-Runde, nicht in diese Datenrunde.
5. **M9-Vorsorge:** die freq-1-Formen `chatte/chattest/chattet/gechattet/postest/postet/gepostet`
   werden auf 1000 angehoben und entziehen sich damit dem geplanten M9-Purge (freq ≤ 1) — kuratiert
   gewollt.
6. **Veto-Rückrichtung:** die Lehnwörter (ok, nice, sorry, cool, wow, hi, yo …) legen DE-Existenz auf
   EN-Shared-Surfaces — genau die D-569-Whitelist-Philosophie für die Rückrichtung (Plan-Text).

## Nachher-Verifikation (nach Freigabe, in dieser Runde)

1. `scratchpad/d583_apply.py apply` → dict.tsv (~189.430 + 81 Zeilen)
2. GermanChatEvaluationTest: Nachher-Zahlen; Golden-Set erweitert um 6 Kontraktions-/§6-Fälle
   (bleibts/siehs/läufts/tuts + Satzanfangs-Cases `Gehts`/`Machs`); `gap_lexicon`→Floor, `contraction`→Floor
3. `quality_gate.py de --capitalises-nouns` grün, `en --lang en` grün
4. **Ledger zuerst:** Q08 (de x) + Q12 (de x) → de 26 → **34** · `version.txt` 57 · `build_zip.py` +
   Byte-Verify · LanguagePackCatalog de: version 57, quality 34, Kommentar erweitert · PackQualityLedgerTest
5. History §592, Progress D-583, Plan-Status-Header
6. Danach auf Wunsch: Version-Bump 1.3.35 → 1.3.36 + APK + Commit (du pushst)
