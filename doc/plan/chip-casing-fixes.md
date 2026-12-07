# AdaptKey — Plan: Chip-Casing-Fixes (Bigram-Caps-Regression + Akronym-Casing in Chips)

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 1 von 10, Umsetzung noch nicht begonnen.**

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
  auch wenn der Bündel-Korpus dieselbe Wortfolge kennt. Das ist die Regression: der Korpus kennt Folgen der
  Klasse "msci world"/"vielen dank" und übermalt seither das bewusst gelernte großgeschriebene "World"/"Dank"
  — genau dort, wo das persönliche Bigramm die stärkste Evidenz ist.
- **D-630:** die D-612-Akronym-Kanonisierung wandert (auch) in die Chip-Vorschau: ein Token, dessen Fold-
  Eintrag (gelernt oder gebündelt) akronymförmig ist, zeigt die kanonische Schreibweise ("etfs" → Chip
  "ETFs"). Zusätzlich eine enge Rang-Feile: unter All-Caps-Geschwistern schlägt der exakte Eintrag
  (`wkey == Token`) rein längere Prefix-Completions ("ETF" vor "ETFs" nach "etf").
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
  **Die Lücke:** die Regel ignoriert, ob gerade zum diesem Kontext ein persönliches Bigramm existiert. Ein
  Korpus-Bigramm macht den Kontext "corpus-owned" und übermalt damit das bewusst gelernte große Surface —
  exakt die gemeldete Regression. Nebenbefund: "dank" liegt als kleingeschriebene Konposition im Bündel
  neben dem Substantiv "Dank" — derselbe Fold-Key, Bündel-Surface gewinnt heute.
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
- Im Chip verifizieren (Datenbefund, kein Muss für die Regel): ob `dictionaries/de/bigram.tsv` Zeilen der
  Klasse `msci→world` / `vielen→dank` trägt — die Regel muss in beiden Fällen stimmen.

## 2. D-629 — persönliche Bigramm-Oberstufe in der Casing-Resolution

Die Auflösung in `DictionarySuggestionProvider.kt:768-796` bekommt vor der D-617-Frage eine eigene Stufe:

1. `learnedBigramFrequency(prev, wkey) > 0` → **gelernte Surface** (persönliche Evidenz an genau diesem
   Kontext schlägt alles — diese Wortfolge hat der Nutzer bewusst so getippt),
2. sonst `bundledBigramFrequency(prev, wkey) > 0` → Bündel-Surface (§597 unverändert),
3. sonst (personal-only) → gelernte Surface (D-617 unverändert).

- Wirksam nur dort, wo gelernte und gebündelte Schreibweise auseinanderlaufen; Identitätsfälle bleiben
  bytengleich. `learnedBigramFrequency` existiert bereits (D-617 hat `bundledBigramFrequency` als dessen
  Spiegel gebaut) — der Zusatz-Lookup ist derselbe indizierte `(prevkey, wkey)`-Lesungstyp.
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

## 4. Tests

- `NextwordWindowDedupTest` +2: (a) persönliches Bigramm behält gelernte Caps gegen ein Bündel-Bigramm
  desselben Kontexts ("msci" → "World" trotz bündeliger Rivalen, "vielen" → "Dank"), (b) der §597-Pin
  bleibt daneben unverändert grün (Korpus-Kontext ohne gelerntes Bigramm bleibt bündelig).
- Provider-Tests +2: "etfs"-Token zeigt den Chip "ETFs" (Fixture lernt "ETF"/"ETFs"); nach "etf" rangt
  "ETF" vor "ETFs".
- Vollsuite je Variante als Runden-Gate; kein Service-Harness (D-612/D-614/D-617/D-618-Präzedenz).

## 5. Docs, Nummern, Commits, Version

- Topics-Zeilen D-629/D-630 sind im Einführungs-Commit dieses Plans gebucht (`doc/books/AdaptKey-Topics.md`).
- Docs-Runde am Rundenende: History §-Eintrag, Progress D-629/D-630; Spec-Addendum, falls die
  D-603/D-617-Casing-Dokumentation berührt wird.
- **`rules/version-bump.md` lesen und befolgen:** ein gemeinsamer Abschluss-Bump als eigener Commit NACH
  grüner Vollsuite (beide Varianten) und VOR dem Device-Glance-Build; die aktuellen versionCode/versionName-
  Zahlen beim Umsetzen aus `app/build.gradle.kts` ablesen (Planungsstand: 1.4.26/662).
- Plan nach Abschluss per `git mv` nach `done/` verschieben, Status-Header anpassen
  (`doc/plan/README.md`, Präzedenz `done/verbatim-chip-setting.md`).
- Gerät (Nutzer-Zyklus): "MSCI " → Chip "World"; "Vielen " → "Dank"; "etfs" → "ETFs"; nach "etf" → "ETF"
  vor "ETFs".
