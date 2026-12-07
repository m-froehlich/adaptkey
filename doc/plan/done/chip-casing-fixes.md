# AdaptKey — Plan: Chip-Casing-Fixes (Bigram-Caps-Regression + Akronym-Casing in Chips)

**Status: ABGESCHLOSSEN — Umsetzung + Geräteabnahme abgeschlossen (2026-12-07): die Nachrunde 1.4.28/664
(D-629b Schild-Verengung + D-630 Score-Boost) vom Nutzer auf dem Gerät bestätigt — "Jetzt passt alles. Das
Thema können wir abhaken."; Code + Tests grün (2.142 je Variante), de pack 65 byte-verifiziert.
Reihenfolge-Chip 1 von 10 des Batch vom 2026-12-07. Befund am 2026-12-07 gegen Code und Korpora verifiziert;
der MSCI-Mechanismus der Erstfassung war falsch und ist in §1/§2 korrigiert (der Dank-Fall bleibt wie
beschrieben). Nutzer-Call (2026-12-07): falsche Schreibweisen auch am Stock selbst reparieren — §3c
(D-643), Apply gebucht; 1. Gerätezyklus (§3b) mit zwei Fehlschlägen führte zu D-629b und der
Score-Boost-Korrektur (§3).**

Origin: Nutzer-Anfrage (2026-12-07) — zwei Casing-Funde in der Vorschlagsleiste, in einer Runde, weil beide
die Frage "zeigt der Chip die richtige Schreibweise?" betreffen:

1. **Caps-Bigrams kaputt (Regression):** "MSCI " muss immer "World" liefern — es kommt nur "world". Ebenso
   "Vielen Dank": der Dank-Chip ist immer klein. Das Bigramm lautet definitiv groß ("World"). "Irgend ein Fix
   der letzten ein, zwei Wochen hat hier eine kleine Regression eingebracht. Das sollten wir beheben, ohne die
   anderen Fixes wieder zu beeinträchtigen."
2. **"etfs" bietet kein korrektes "ETFs" an:** nur "Etfs". Bis "etf" erscheinen "ETFs" und "ETF" — dabei sogar
   in falscher Reihenfolge ("ETF" ist definitiv relevanter). Viel wichtiger: dass die Schreibweise überhaupt
   korrekt angeboten wird.

---

## 0. Kurzfassung

- **D-629:** die D-617-Provenienzregel der Next-Word-Casing-Auflösung hatte eine Lücke im bündellosen
  Zweig: der gelernte Casing-Lookup war an einen gebündelten Eintrag gekoppelt und lief nie — ein
  Kandidat, dessen wkey das Bündel gar nicht kennt ("MSCI" → "World": de trägt weder ein msci-Bigramm
  noch "world"), fiel auf den rohen Klein-Wkey zurück. Künftig gewinnt dort die gelernte Surface; der
  Dank-Fall wird über die Stock-Reparatur des §3c gelöst, nicht über die Regel (Begründung in §2).
- **D-630:** die D-612-Akronym-Kanonisierung wandert (auch) in die Chip-Vorschau: ein Token, dessen Fold-
  Eintrag (gelernt oder gebündelt) akronymförmig ist, zeigt die kanonische Schreibweise ("etfs" → Chip
  "ETFs"). Zusätzlich eine enge Rang-Feile: unter All-Caps-Geschwistern schlägt der exakte Eintrag
  (`wkey == Token`) rein längere Prefix-Completions ("ETF" vor "ETFs" nach "etf").
- **D-643:** der Stock selbst wird korrigiert — wo der gebündelte Korpus auf einen Kontext mit geforderter
  Großschreibung eine kleine Fortsetzung bereithält ("vielen dank"), wird die Stock-Surface am Korpus
  repariert (dict.tsv, de). Das Bigramm soll die falsche Schreibweise nie vorschlagen, auch ohne
  persönliche Evidenz.
- Kein Feature-Tip (Bugfixrunde; Tips des Kanals `done/feature-tips.md` unberührt).
- Ein gemeinsamer Abschluss-Bump für die Runde (D-617-Präzedenz: drei Funde, ein Bump).

## 1. Befund (Analyse 2026-12-07)

- Bigramm-/Trigramm-Tabellen speichern nur Fold-Keys (`prevkey`/`wkey`, immer `word.lowercase()`); die
  Schreibweise lebt allein in der `word`-Spalte von `words`/`learned` (`app/src/main/kotlin/de/froehlichmedia/
  adaptkey/dictionary/SqliteDictionaryStore.kt`). Chip-Casing = `canonicalWordFor(wkey)` = gelernter Eintrag
  ?: gebündelter Eintrag ?: wkey (`SqliteDictionaryStore.kt:1191-1193`).
- §597 (D-603-Abschluss) löste jedes Fenster-Surface **unbedingt** auf Bündel-Casing auf; D-617 Teil 1
  machte das provenienzbewusst (`dictionary/DictionarySuggestionProvider.kt:768-796`):
  `bundledBigramFrequency(prev, wkey) > 0` → Bündel-Surface, sonst gelernte Surface ("Fröhlich" überlebt).
  **Die Lücke (verifiziert — zwei Wege):** die Regel ignoriert, ob gerade zu diesem Kontext ein persönliches
  Bigramm existiert, und sie überspringt die gelernte Surface im bündellosen Zweig ganz: der `learnedCasingOf`-
  Lookup ist an `bundledSurface != null` gekoppelt (Provider :789) und `bundledSurface == null -> word` (:791)
  zeigt den rohen Klein-Wkey. Genau dort fällt "MSCI world" heute rein: **ein Store pro Sprache**
  (`DictionaryLoader.kt:19/116/146` — `adaptkey_dictionary_<code>.db`, `TABLE_BIGRAMS` nur aus dem eigenen
  bigram.tsv), de trägt weder ein msci-Bigramm noch "world" (dict.tsv: 0 Treffer) — der gelernte "World"-
  Eintrag wird schlicht nie gefragt. Der Dank-Fall ist der beschriebene Korpus-Bigramm-Weg: "dank" liegt als
  kleingeschriebene Konposition im Bündel (de dict.tsv:2298, freq 945, einzige Zeile zum Fold-Key) neben dem
  gelernten Substantiv "Dank" — de/bigram.tsv:5596 `vielen→dank` (600) macht den Kontext "corpus-owned",
  Bündel-Surface gewinnt heute. Das nl-Corpus kennt zwar `msci→world` (10), erreicht den de-Store aber nie.
- D-630: "etfs" ist ein eigener wkey; de `dict.tsv` trägt keine ETF-Zeilen (verifiziert) — "ETF"/"ETFs"
  leben gerätepersistent als gelernte All-Caps-Einträge. Prefix-Completion mergt gebündelt + gelernt pro
  wkey, gelernte Schreibweise gewinnt (`unigramsByPrefix()`, `SqliteDictionaryStore.kt:1013-1031`); ein Chip
  zeigt kanonische Schreibweise also nur, wenn ein Eintrag mit dem **getippten** wkey existiert. Ohne eigenen
  "etfs"-Eintrag fällt der Token in die §6-Kapitalisierung → "Etfs". D-612
  (`capitalisation/CapitalisationEngine.capitalise()`:111-116) kanonisiert jede Tipp-Schreibweise eines
  bekannten All-Caps-Eintrags — aber erst am Commit, nicht in der Chip-Vorschau.
- Ranking der Prefix-Candidates: `obviousCandidates()` / `chipScoreWithPrefixDistance`
  (`DictionarySuggestionProvider.kt:171-180`) — reine Frequenz-/Prefix-Distanz-Konkurrenz, keine
  Akronym-Sonderregel. Wer "ETFs" öfter getippt hat, rangt nach "etf" über "ETF".
- Datenbefund (2026-12-07 verifiziert, ersetzt die offene Chip-Frage der Erstfassung): `vielen→dank` steht
  im de-Corpus (600), `msci→world` nur im nl-Corpus (10; Nebenfunde fi/pl) — für den de-Store irrelevant.
  de dict.tsv: "dank" (klein, 945, einzige Zeile), "world"/"World" gar nicht. Die Regel muss beide Wege
  abdecken: den bündellosen Zweig (MSCI) und den Korpus-Bigramm-Zweig (Dank).
- Nutzer-Call-Datenbefund (2026-12-07): die bigram.tsv-Zeile trägt selbst keine Schreibweise (Fold-Keys
  only) — `vielen→dank` ist in dieser Form weder richtig noch falsch; die falsche Schreibweise entsteht in
  der Surface-Auflösung aus dem gebündelten Wörterbuch-Eintrag zum Fold-Key ("dank", OTHER, 945 — das
  Substantiv "Dank" fehlt im Stock komplett). `putWordInternal` schreibt CONFLICT_REPLACE
  (`SqliteDictionaryStore.kt:1585`): ein Fold-Key trägt genau EINE Bündel-Surface, die Korpus-Reparatur
  entscheidet pro Fold-Key. Die falsche Klasse ist eng: die übrigen "vielen→"-Fortsetzungen sind korrekt
  kleine Dativ-Plurale ("Fällen", "Ländern", ...), "besten→film" ist korrekt klein (Dativ), "herzlichen"
  hat gar keine Bigramm-Zeilen — der Sweep klassifiziert über POS/Kontext und entscheidet im Review, nicht
  pauschal.

## 2. D-629 — die bündellose Zweiglücke: gelernte Surface statt roher Wkey

Die Auflösung in `DictionarySuggestionProvider.kt:787-796` bekommt genau eine Regeländerung (Umsetzungs-
Verfeinerung 2026-12-07 nach Learn-Flow-Analyse; die Erstfassung wollte eine persönliche Oberstufe vor der
D-617-Frage — die kollidiert mit den Pins, siehe den Verwerfungs-Absatz unten):

1. **Bündelloser Zweig:** der `learnedCasingOf`-Lookup wird bedingungslos geführt (heute an `bundledSurface
   != null` gekoppelt, Provider :789); bei `bundledSurface == null` gewinnt die gelernte Surface statt des
   rohen Klein-Wkeys ("MSCI" → "World"). Die gelernte Surface ist dort die einzige Casing-Evidenz — der
   Nutzer hat die Folge selbst getippt ("MSCI World ist von mir gelernt"), das Bündel hat nichts
   entgegenzusetzen.
2. **Korpus-eigener Zweig unverändert (D-617):** `bundledBigramFrequency(prev, wkey) > 0` → Bündel-Surface,
   sonst (personal-only) → gelernte Surface. Der Dank-Fall wird bewusst NICHT über die Regel gelöst,
   sondern über die Stock-Reparatur des §3c — nach der korrigierten dict.tsv-Surface ist das gebündelte
   "Dank" ohnehin korrekt, für jeden Nutzer und jeden Kontext.

- **Warum KEINE persönliche Oberstufe (Erstfassung verworfen):** ordinäres Tippen eines gebündelten Worts
  in dessen eigener Schreibweise schreibt nur den n-Gramm-Kontext (`learnContext`, Service :8643-8655) —
  jedes "wie der"-Tippen erzeugt also eine gelernte Bigramm-Zeile, und die gelernten Überschreibungs-
  Surfaces "Der"/"Das"/"In" existieren auf dem Gerät nachweislich (§593-Gerätebefund: die die/Der-Flut).
  Eine Stufe "gelerntes Bigramm > 0 → gelernte Surface" hätte exakt diese Flut wieder aufgemacht:
  "wie→der" (Korpus-Bigramm + gelerntes Bigramm + gelerntes "Der") und "vielen→dank" (Korpus-Bigramm +
  gelerntes Bigramm + gelerntes "Dank") haben datenseitig IDENTISCHE Form — keine Regel kann sie
  unterscheiden, und der D-617-Pin-Test (sein `learn("Der", "wie")` erzeugt beide Zeilen) wäre rot
  geworden. Der Nutzer-Satz "keinesfalls die falsche Schreibweise" entscheidet die Klasse daher am Stock
  selbst (§3c), nicht an der Regel.
- Fallback unverändert: gelernte Surface null im bündellosen Zweig → roher `word`-Wkey (Bigramme tragen
  keine Schreibweise, §1). Identitätsfälle bleiben bytengleich; D-603-Dedup unberührt (`nextWords` liefert
  Wkeys, ein Slot pro Fold sowieso).
- Pins bleiben grün: §594-Dedup, §596-Bündel-Rest, §597-Gerätebefund ("etwa geht der/das" — Korpus-Kontexte
  bleiben bündelig), D-617 ("Marvin → Fröhlich": bündeliger Fold-Eintrag "fröhlich" ohne Bündel-Bigramm →
  gelernte Surface, unverändert), D-606-"Groß gelernt"-Bestätigungschip unberührt.

## 3. D-630 — Akronym-Casing in der Vorschau + Geschwister-Ranking

- **Vorschau:** der Chip-/Preview-Pfad zeigt für einen Token mit fold-gleichem Eintrag (gelernt oder
  gebündelt) die kanonische Surface, wenn der Eintrag akronymförmig ist (`suggestion/Acronym.kt`,
  ≥ 2 Zeichen All-Caps) — dieselbe Mechanik wie D-612, eine Stufe früher. "etfs" → Chip "ETFs"; "etf" →
  Completion "ETF". Autocorrect-neutral: der Commit-Pfad kanonisiert ohnehin (D-612); sich ändert nur das
  Gezeigte, und Gezeigt = committed (S-02/D-196 "show = commit", D-440-followup) — die Vorschau-Verschiebung
  hält Chip und Commit synchron.
- **Ranking:** unter Prefix-Candidates, deren kanonische Surface All-Caps ist, schlägt der exakte
  Längen-Match (`wkey == getippter Token`) rein längere Completions ("ETF" vor "ETFs" nach "etf"). Enge
  Fassung: **nur** unter All-Caps-Geschwistern — kein allgemeines Exact-Override, das D-367s
  "natu"-Präzedenzfall oder gewöhnliche Completions umsortieren würde.
- **Gerätebefund 1. Zyklus (2026-12-07) — Mechanik korrigiert:** die erste Fassung drehte die
  Listenreihenfolge des Providers — die kam auf dem Gerät NICHT an: der Controller sortiert an mehreren
  Stellen neu nach Score (S-03-Anhang `appended.sortedByDescending { score }`, S-04-`resort()` strikt
  nach Score), die Reorder-Sortierung wurde beim ersten Resort wieder weggeworfen. Der Fix muss den
  **Score** heben, nicht die Reihenfolge: der exakte Geschwister-Match bekommt den höchsten
  Geschwister-Score (+ ε), rangschonend gekappt am niedrigsten Nicht-Gruppen-Score über ihm — die
  Gruppe gewinnt intern, außerhalb der Gruppe ändert sich kein Rang, und S-03/S-04 tragen die Ordnung
  selbst weiter.

## 3b. Gerätebefund 1. Zyklus (2026-12-07, 1.4.27/663 + de pack 65) — zwei Nachsteuerungen

Nutzer-Zyklus nach dem ersten Bump: "Vielen → Dank" ✓ und "etfs → ETFs" ✓ (die beiden
Capitalisation-/Stock-Seiten wirken), aber "MSCI → world" ✗ und "etf → ETFs ETF" ✗ — genau die beiden
Provider-Seiten. Diagnose:

1. **MSCI (die D-629-Fix hatte keine Surface zu zeigen):** `world` ist ein gebündeltes ENGLISCHES Wort
   (`app/src/main/assets/en/dict.tsv`: `world 26321 NOUN,VERB`). Jedes getippte "MSCI World" läuft im
   deutschen Keyboard in den **D-494-Schild** (`AdaptKeyService.kt:8656`: de-bundledCasing null +
   `knownInOtherLanguage` → nur `learnContext`, nie ein Wort-Eintrag) — das gelernte "World" existiert
   auf dem Gerät nur als casingsloses Bigramm, `learnedCasingOf("world")` ist null, und der bündellose
   Zweig fiel korrekt auf den rohen Wkey zurück. Die vom Plan unterstellte Wort-Lernung ist durch den
   Schild strukturell unmöglich — der Nutzer-Satz "MSCI World ist von mir gelernt" stimmt auf
   Bigramm-Ebene, kann aber auf Wort-Ebene nie wahr werden.
   **Nachsteuerung D-629b (Nutzer-Go 2026-12-07: "Schild verengen"):** der Schild wird auf gleich-schreibende Tippeungen
   verengt — `bundledCasing == null && knownInOtherLanguage && (tokenSentenceStart || word ==
   elsewhereCasing)` bleibt Schild (nur learnContext), jede mid-sentence ABWEICHende Schreibweise
   ("World" neben englischem "world") läuft in den ordentlichen Promotion-Pfad (Threshold + Kategorie-
   Hint; D-494s Flutklasse — englische Wörter in EIGENER Schreibweise — bleibt geschlossen).
   Nebeneffekt mit deutscher Orthografie im Einklang: substantivisch genutzte Anglizismen ("der
   Download", "das Meeting") lernen künftig ihre Großschreibung. Alternativen verworfen: Bigramm-
   Surface-Spalte (Schema-Change, Bootstrap-Rennen gegen den falschen Chip-Tap) und Editor-Only
   (manuelle Arbeit pro Wort).
2. **etf (die Rang-Feile griff nicht):** siehe §3 — Listen-Reorder vs. Score-Resort; Fix als
   rangschonender Score-Boost (§3).

## 3c. D-643 — Stock-Korrektur: Continuation-Surfaces am de-Korpus reparieren

Nutzer-Call (2026-12-07): "MSCI World" und "Vielen Dank" sind persönlich angelernt — die §2-Regel (D-629)
deckt genau das ab, ohne Stock-Bezug. Darüber hinaus soll der Stock selbst korrigiert werden: steht eine
Fortsetzung im Korpus in falscher Schreibweise bereit, wird sie dort repariert, samt anderer derartiger
Vorkommnisse — "das Bigramm sollte keinesfalls die falsche Schreibweise vorschlagen".

- **Ort der Reparatur:** `dictionaries/de/dict.tsv` (Surface/POS), nicht die bigram.tsv — sie trägt nur
  Fold-Keys (§1). Für `dank`: Substantiv-Surface "Dank" (NOUN) als Fold-Surface eintragen bzw. die
  Konposition ersetzen — ein Fold-Key trägt genau eine Bündel-Surface; wo beide Lesarten chat-real sind,
  entscheidet der Review-Liste-Eintrag.
- **Sweep:** alle de-Bigramm-Fortsetzungen censieren, deren Kontextklasse Großschreibung verlangt, während
  die aufgelöste Bündel-Surface klein ist oder die korrekte Surface fehlt. Kontextklassen über POS der
  Vorgänger (adjektivisch/artikelähnlich: "vielen", "besten", ...) plus NOUN-Klassifikation der Fortsetzung;
  Gegenrichtung (falsch groß mitten im Satz) mitcensieren und im Review mitentscheiden. D-616-Disziplin:
  census.tsv, review list, decisions.tsv — Nutzer-Review vor dem Apply.
- **Auslieferung:** `dictionaries/de/version.txt` 64 → 65 (D-334-Reseed auf installierten Geräten — nur die
  gebündelten Tabellen, Learned-Overlay unberührt), Catalog-Notiz im `LanguagePackCatalog`, Data-Commit
  (dict.tsv + version.txt) getrennt vom Code. Andere Sprachkorpora bleiben außen vor (Nutzerkontext de; das
  Sweep-Skript bleibt für Folgerunden wiederverwendbar).
- **Zusammenspiel:** D-629 bleibt die persönliche Oberstufe (der Nutzer verlässt sich ausdrücklich nicht
  auf das Stock-Bigramm). Nach dem Pack-Update räumt die D-639-Logik (Plan `learned-words-stock-purge.md`)
  eine nun stockgleiche gelernte Zeile ab — geplante Kollision, gewollt; die D-629-Stufe 1 bleibt für
  künftige Abweichungen wirksam.

## 4. Tests

- `NextwordWindowDedupTest` +2: (a) bündelloser Zweig — gelerntes "World" plus gelerntes Bigramm
  "msci"→"world", kein Bündel-Eintrag für "world", kein de-msci-Bigramm → Chip "World" (heute: "world"),
  (b) Stock-only (D-643): korrigierter Stock in der Fixture ("Dank" als NOUN-Surface, `vielen→dank` 600),
  OHNE gelernte Zeilen → Chip "Dank" — der Nutzer-Satz "keinesfalls die falsche Schreibweise vorschlagen",
  gepinnt ohne persönliche Evidenz. Der bestehende D-617-Pin (bundled Casing gewinnt gegen gelerntes
  "Der" bei Korpus-Bigramm) bleibt unverändert grün — er dokumentiert, warum es keine persönliche
  Oberstufe gibt (§2).
- Provider-Tests +2: "etfs"-Token zeigt den Chip "ETFs" (Fixture lernt "ETF"/"ETFs"); nach "etf" rangt
  "ETF" vor "ETFs".
- Umsetzungs-Feile D-630 (2026-12-07): `Acronym.isAcronym("ETFs")` ist false (kleines s) — die
  D-457/D-612-Wiederherstellung verfehlt genau den gemeldeten Plural-Fall. Neues `Acronym.isAcronymish`
  (All-Caps-Stamm plus optional klein angehängtes s: "ETFs", "PKWs") erweitert den Restore-Wächter in der
  CapitalisationEngine; der Chip-Pfad und der Commit-Pfad rufen dieselbe `capitalise()` (S-02/D-196), also
  ist der Fix mit einem Wächter in beiden wirksam. Tests: AcronymTest +3, CapitalisationEngineTest +2
  ("etfs"/"Etfs" → "ETFs"), Provider-Test +1 ("ETF" vor "ETFs" nach "etf" — die stabile In-Gruppe-Neu-
  ordnung unter akronymförmigen Geschwistern).
- Vollsuite je Variante als Runden-Gate; kein Service-Harness (D-612/D-614/D-617/D-618-Präzedenz).

## 5. Docs, Nummern, Commits, Version

- Topics-Zeilen D-629/D-630 sind im Einführungs-Commit dieses Plans gebucht; die D-643-Zeile kommt mit dem
  Plan-Commit dazu (freie Nummer gegen die Themenliste geprüft — das "next free D-642" aus der Zehn-Pläne-
  Commit-Message ist durch `space-update-shortcut-tip.md` überholt).
- Docs-Runde am Rundenende: History §-Eintrag, Progress D-629/D-630/D-643; Spec-Addendum, falls die
  D-603/D-617-Casing-Dokumentation berührt wird.
- **`rules/version-bump.md` lesen und befolgen:** ein gemeinsamer Abschluss-Bump als eigener Commit NACH
  grüner Vollsuite (beide Varianten) und VOR dem Device-Glance-Build; die aktuellen versionCode/versionName-
  Zahlen beim Umsetzen aus `app/build.gradle.kts` ablesen (Planungsstand: 1.4.26/662).
- Plan nach Abschluss per `git mv` nach `done/` verschieben, Status-Header anpassen
  (`doc/plan/README.md`, Präzedenz `done/verbatim-chip-setting.md`).
- Gerät (Nutzer-Zyklus): "MSCI " → Chip "World"; "Vielen " → "Dank"; "etfs" → "ETFs"; nach "etf" → "ETF"
  vor "ETFs". Stock-only (D-643): nach dem Pack-Update auch ohne persönliche Evidenz "Vielen " → "Dank".
