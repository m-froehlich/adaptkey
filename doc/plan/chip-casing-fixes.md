# AdaptKey — Plan: Chip-Casing-Fixes (Bigram-Caps-Regression + Akronym-Casing in Chips)

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 1 von 10, Umsetzung noch nicht begonnen.
Befund am 2026-12-07 gegen Code und Korpora verifiziert; der MSCI-Mechanismus der Erstfassung war falsch
und ist in §1/§2 korrigiert (der Dank-Fall bleibt wie beschrieben). Nutzer-Call (2026-12-07): falsche
Schreibweisen auch am Stock selbst reparieren — neuer §3a (D-643). Umsetzung wartet auf das Go.**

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

- **D-629:** die D-617-Provenienzregel der Next-Word-Casing-Auflösung bekommt eine persönliche Oberstufe:
  existiert zum Kontext `(prev, wkey)` ein **eigenes gelerntes Bigramm**, gewinnt die gelernte Schreibweise —
  auch wenn der Bündel-Korpus dieselbe Wortfolge kennt. Das ist die Regression (Mechanik in §1 verifiziert
  und gegenüber der Erstfassung korrigiert): der Dank-Fall wird per Korpus-Bigramm übermalt, der MSCI-Fall
  fällt heute durch den bündellosen Zweig, der die gelernte Surface nie fragt — in beiden Fällen gewinnt
  künftig das persönliche Bigramm an genau diesem Kontext.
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

## 2. D-629 — persönliche Bigramm-Oberstufe in der Casing-Resolution

Die Auflösung in `DictionarySuggestionProvider.kt:768-796` bekommt vor der D-617-Frage eine eigene Stufe:

1. `learnedBigramFrequency(prev, wkey) > 0` → **gelernte Surface** (persönliche Evidenz an genau diesem
   Kontext schlägt alles — diese Wortfolge hat der Nutzer bewusst so getippt),
2. sonst `bundledBigramFrequency(prev, wkey) > 0` → Bündel-Surface (§597 unverändert),
3. sonst (personal-only) → gelernte Surface (D-617 unverändert).

- Wirksam nur dort, wo gelernte und gebündelte Schreibweise auseinanderlaufen; Identitätsfälle bleiben
  bytengleich. `learnedBigramFrequency` existiert bereits (D-617 hat `bundledBigramFrequency` als dessen
  Spiegel gebaut) — der Zusatz-Lookup ist derselbe indizierte `(prevkey, wkey)`-Lesungstyp.
- **Mechanik (korrigierte Fassung):** der `learnedCasingOf`-Lookup wird bedingungslos geführt (heute an
  `bundledSurface != null` gekoppelt, Provider :789) und die Stufenordnung herrscht in beiden Zweigen — auch
  im bündellosen (`bundledSurface == null`), der heute per `-> word` (:791) an der gelernten Surface
  vorbeiläuft. Gelernte Surface null → unveränderter `word`-Fallback (Bigramme tragen keine Schreibweise,
  §1); Stufe 2 greift nur bei `bundledSurface != null` (eine verwaiste Bündel-Bigramm-Zeile ohne
  Wörterbuch-Eintrag fällt nie auf ein null-Surface). D-603-Dedup unberührt: `nextWords` liefert Wkeys,
  ein Slot pro Fold sowieso.
- Pins bleiben grün: §594-Dedup, §596-Bündel-Rest, §597-Gerätebefund ("etwa geht der/das" — reine
  Korpus-Kontexte ohne gelerntes Bigramm laufen über Stufe 2), D-617 ("Marvin → Fröhlich": persönliches
  Bigramm → Stufe 1, gleiches Ergebnis), D-606-"Groß gelernt"-Bestätigungschip unberührt.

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

## 3a. D-643 — Stock-Korrektur: Continuation-Surfaces am de-Korpus reparieren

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

- `NextwordWindowDedupTest` +3: (a) bündelloser Zweig — gelerntes "World" plus gelerntes Bigramm
  "msci"→"world", kein Bündel-Eintrag für "world", kein de-msci-Bigramm → Chip "World" (heute: "world"),
  (b) Korpus-Bigramm-Zweig — gelerntes "Dank" gegen Bündel-"dank" samt `vielen→dank` (600) → Chip "Dank",
  (c) der §597-Pin bleibt daneben unverändert grün (Korpus-Kontext ohne gelerntes Bigramm bleibt bündelig).
- Provider-Tests +2: "etfs"-Token zeigt den Chip "ETFs" (Fixture lernt "ETF"/"ETFs"); nach "etf" rangt
  "ETF" vor "ETFs".
- Provider-Test +1 (Stock-only, D-643): korrigierter Stock in der Fixture, OHNE gelernte Zeilen → nach
  "vielen" Chip "Dank" — der Nutzer-Satz "keinesfalls die falsche Schreibweise vorschlagen", gepinnt ohne
  persönliche Evidenz.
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
