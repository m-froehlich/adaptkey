# AdaptKey — Plan: Gelernte Wörter beim Wörterbuch-Install/Update bereinigen

**Status: ABGESCHLOSSEN (2026-12-10, device-confirmed auf 1.4.44/680: "Klappt. Bitte abschließen.").
Umsetzung als Reihenfolge-Chip 8 von 11: exakte Stock-Deckung nach jedem Reseed gelöscht (beide
Reseed-Branches in loadStores, Pending-Reset direct, X-01 hinter dem DiagnosticLog-Gate), Editor-Korrekturen
per user_edited-Provenienz-Flag verschont, Gelernt-Editor mit `!`-Marker + Popup-Notiz samt Stock-Kategorien
und dem vorhandenen Vergessen-Weg; 7 neue Robo-Pins, Vollsuite je Variante grün (2.391, 0 Fehler),
Abschluss-Bump als eigener Commit vor dem Release-Glance-Build (sha256 3f872fa8…).**

Origin: Nutzer-Anfrage (2026-12-07): "Die Gelernten Wörter sollten mit einem neuen Wörterbuch automatisch
bereinigt werden. Wenn ein Wort gelernt wurde und es mit einem Wörterbuch Update genau so auch im Stock
existiert, sollte das gelernte Wort sofort entfernt werden oder der Teil, der durch Stock abgedeckt wird."

---

## 0. Kurzfassung

- Neuer wiederkehrender Sweep an zwei Anlässen: nach jedem Sprachpaket-Install/Update und nach jedem
  gebündelten Reseed (BUNDLED_DICTIONARY_VERSION-/Paket-Reseed). Er löscht gelernte Wort-Zeilen, deren
  Fold-Key im Bündel existiert und deren Schreibweise **exakt** der gebündelten entspricht ("genau so").
- Bewusst NICHT gelöscht:
  (a) gelernte Einträge, die nur in der Schreibweise abweichen — Großschreibungs-Overrides sind legitime
      Nutzer-Entscheidungen (D-264/D-439/D-606-Schutz: "Groß gelernt" bleibt groß);
  (b) Bigramm-/Trigramm-Zeilen, die auf den wkey zeigen — sie behalten ihren persönlichen Kontext-Wert;
      `canonicalWordFor` fällt auf den gebündelten Eintrag zurück. Der "durch Stock abgedeckte Teil" ist
      genau die Wort-Zeile;
  (c) Blacklist/pending-blacklist — Ablehnungen bleiben Ablehnungen;
  (d) Lern-Anwärter-Zähler werden dagegen zurückgesetzt: pending counts für jetzt-gebündelte Wörter
      verfallen (das Stock-Wort braucht keine Promotion mehr).
- Präzedenz: D-186s einmalige, versions-gate'te `purgeBundledDuplicatesFromLearned()`
  (`dictionary/SqliteDictionaryStore.kt:476-487`) wird zur wiederkehrenden, versionslosen Variante
  verallgemeinert — mit zwei bewussten Abweichungen: D-186 matcht nur über den wkey (kein
  Schreibweisen-Vergleich) und löscht heute auch learned_bigram-Zeilen auf gebündelte wkeys; dieser
  Sweep hier bleibt beim exakten Wort-Vergleich und lässt Bigramm-Zeilen stehen (§0b). D-547
  (frisch gelernte Einträge für bereits gebündelte Wörter bekommen die gebündelten Lesarten)
  reduziert die Zielmenge zusätzlich — Schnittmenge im Chip dokumentieren.
- Diagnose: eine X-01-Zeile mit der Säuberungs-Zahl je Sweep; sonst still (D-178-Präzedenz: kein UI).
- Gelernt-Editor-Marker (Nutzer-Anforderung 2026-12-10, Teil des Features): eine learned-Zeile, deren
  Wort EXAKT im Stock liegt und deren Kategorien von den Stock-Kategorien abweichen, bekommt im
  Gelernt-Editor ein Ausrufezeichen am Wort und im Edit-Popup eine Notiz, die das erklärt — der Nutzer
  sieht, warum die Zeile das Aufräumen überlebt hat, und kann sie dort ohnehin manuell löschen.
- Kein Feature-Tip.

## 1. Befund (Analyse 2026-12-07; Zeilen- und Aufrufstellen-Refresh 2026-12-10, siehe §4)

- Heute passiert beim Install NICHTS mit den gelernten Wörtern: D-334 entfernte das alte `deleteDatabase`;
  der Reseed leert nur `words`/`bigrams` (`resetBundledWords()`, `SqliteDictionaryStore.kt:399-410`) —
  learned/blacklist bleiben unberührt. Reseed-Anlässe: BUNDLED_DICTIONARY_VERSION (jetzt 7,
  `dictionary/DictionaryLoader.kt:82`, `:155-158`) und Paket-Versionswechsel (`:159-167`).
- Store-Struktur: `learned (wkey, word, freq, pos, lemma, last_touched)` (`SqliteDictionaryStore.kt:126`,
  Zusatzspalten per guarded ALTER in `:171-198`/`:243ff`), `learned_bigrams`/`learned_trigrams`,
  `pending_blacklist` (`:141`), dazu D-606s `blacklist_casing` (`:148-150`); Promotion über
  PendingLearnStore / `promoteOrCountPending()` (`AdaptKeyService.kt:9546-9574`); pending counts leben in
  einer separaten SharedPreferences-Datei (`dictionary/PendingLearnStore.kt:34-36`). Der
  D-389-Tages-Sweep (`maybeRunDailyExpirySweeps()`, `AdaptKeyService.kt:1455-1465`) ist das Muster für
  Sweep-Anbindung — dieser neue Sweep hängt aber an den Install-Anlässen selbst ("sofort", wie gefordert),
  nicht am Kalender.
- `bundledEntryOf(wkey)` liefert die gebündelte Schreibweise zum exakten Vergleich.
- learnWord-Verzweigung 2026-12-10 präzisiert: ein gebündeltes Wort in EXAKT gebündelter Schreibweise
  bekommt heute NIE eine learned-Zeile mehr (D-186/D-327-Skip-Branch, `AdaptKeyService.kt:9429-9441` —
  nur learnContext). Die Zielmenge dieses Sweeps sind also praktisch nur Zeilen, die entstanden sind, BEVOR
  das Wort gebündelt war (Pending-Promotion über ein Pack-Update hinweg, oder aus einer älteren
  Pack-Version mit anderem Stock) und deren Schreibweise jetzt exakt dem neuen Stock entspricht.

## 2. Umsetzung

1. `SqliteDictionaryStore.purgeLearnedCoveredByBundled(): List<String>` — SELECT learned, deren wkey im
   Bündel liegt UND `learned.word == bundled.word` (exakt, Casing-sensitiv) → DELETE je Zeile; Rückgabe der
   betroffenen wkeys (die der Aufrufer für die Pending-Reset braucht); alles in einem Transaction.
2. Aufrufstellen (Stand 2026-12-10 korrigiert): `importPack()` (`settings/LanguagePacksActivity.kt:410-490`)
   berührt die DB selbst NICHT mehr — es delegiert an `LanguagePackInstaller.install()` und schreibt nur
   die Version in `InstalledLanguagesStore`; der eigentliche Reseed läuft in `DictionaryLoader.loadStores()` (`:155-167`, beide Branches),
   sofort ausgelöst über den `installedLanguagesPrefsListener` (`AdaptKeyService.kt:545-547`). Der Sweep
   hängt daher an denselben Reseed-Stellen in `loadStores` bzw. direkt daneben im Service-Lade-Pfad
   (`loadDictionariesAsync`) — je Sprache, idempotent (mehrfacher Aufruf harmlos).
3. Pending-Reset: Zähler der betroffenen wkeys aus `PendingLearnStore` entfernen (Zugriff vom Aufrufer aus,
   Store gibt nur die wkeys zurück).
4. X-01-Diagnose-Zeile (Zahl je Sprache).
5. Tests (Robo-Store-Tests): exakte Deckung gelöscht; Casing-Override bleibt; Bigramm-Zeile bleibt und
   zeigt danach auf den gebündelten Eintrag (Chip zeigt die gebündelte Schreibweise); pending zurückgesetzt;
   Blacklist unberührt; Idempotenz (Doppel-Aufruf); D-547-Interaktion gepinnt.
6. Gelernt-Editor (Nutzer-Anforderung 2026-12-10, Stand verifiziert in `settings/LearnedWordsActivity.kt`):
   - Listen-Marker: genau die Klasse "Wort exakt im Stock (`bundledCasingOf(word) == word`) UND
     learned-pos ≠ Stock-pos" bekommt ein Ausrufezeichen am Wort — gleiche trailing-Glyph-Konvention wie
     D-404s `*` für "unbekannt" (`refresh()`, `:404`); feste Reihenfolge `*` dann `!` (Kombination möglich).
   - Popup-Notiz: im Edit-Dialog (`showEntryDialog`) eine Notiz-Zeile, die den Zustand erklärt
     (inkl. der Stock-Kategorien zum Vergleich — kleiner neuer Store-Read, da `bundledEntryOf` privat ist;
     `partsOfSpeech()` ist ein Merged-Read und für den Vergleich unbrauchbar).
   - Löschen: bereits vorhanden — der Dialog-Neutral-Button forget't; für einen Stock-abgedeckten Wort
     ohne Pending-Mark (D-488-Zweig, `:299-309`), und der D-186/D-327-Skip-Branch verhindert das
     Wiederanlernen durch Tippen. Kein neuer Löschpfad nötig.
   - Randfälle (Default, vom Nutzer bei Bedarf zu verschieben): nur-Lemma-Abweichung → kein Marker
     (Notiz-Text ist kategorie-zentriert); geflaggte Zeile mit pos == Stock-Union (stiller Überlebender)
     → kein Marker.

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-639 im Einführungs-Commit gebucht; History § + Progress D-639 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: ein Wort lernen, das nach einem Pack-Update auch im Stock existiert → nach dem Install ist es im
  Gelernt-Editor verschwunden; persönliche Groß-Overrides bleiben; Bigramm-Chips auf das Wort funktionieren
  weiter (jetzt mit Stock-Schreibweise). Ein Stock-Wort im Editor mit eigener Kategorie-Änderung trägt das
  Ausrufezeichen, die Popup-Notiz nennt die Stock-Kategorien, und der vorhandene Entfernen-Button löscht es
  auf Wunsch.

## 4. Verifikations-Addendum (2026-12-10, uncommitted — Diskussionschip 8, vor Nutzer-Go)

Verifikation gegen den Code-Stand 1.4.43/679 (Perf-PRs 24/26/27/28/29/30/33 integriert):

- **DictionaryWriter (PR 33)** lebt im Service (`AdaptKeyService.kt:962`), Single-Thread-Executor,
  `submit(keys) { store.inWriteTransaction { ... } }` (Muster: `queueDictionaryWrite`, `:9379-9388`).
  `DictionaryLoader`/`LanguagePacksActivity` nutzen ihn NICHT — der Sweep läuft an den Lade-Stellen
  außerhalb des Writers. Das D-389-Muster (Tages-Sweep läuft direkt im Lade-Thread nach `loadStores`,
  `:1455-1465`) ist der passende Präzedenz; optional `dictionaryWriter.awaitIdle()` vor dem Sweep,
  um hängende Learn-Writes gegen die alte Store-Instanz zu verdrängen (Race-Fenster, siehe Chat).
- **Cache-Invalidierung (PR 28)** kommt kostenlos, wenn der Sweep-Write über
  `SqliteDictionaryStore.inWriteTransaction` läuft: `noteWrite()` bumpt die Shared-Write-Generation
  (`:1499-1526`), die den Word-Row-LRU (`:53-61`, `:1666-1697`) und über `store.writeGeneration()`
  das ContinuationMemo (`DictionarySuggestionProvider.kt:769-791`) invalidiert. Blacklist-Key-Set
  (`BlacklistSnapshot`, `:47-51`) ist nicht berührt (der Sweep schreibt keine Blacklist).
- **D-547-Präzisierung**: D-547-Zeilen entstehen nur bei Promotion eines gebündelten Worts in
  ABWEICHENDER Schreibweise (exakte Schreibweise = Skip-Branch, keine Zeile) — sie sind per
  Definition Casing-Overrides und überleben den exakten Sweep-Match. Der Sweep zielt also genau auf
  die "vor der Bündelung gelernt"-Klasse (§1). Tests entsprechend pinnen.
- **Sprachpaket-Entfernung**: `removePack()` löscht die komplette DB (`deleteDatabase`,
  `LanguagePacksActivity.kt:504-510`) — gelernte Wörter sterben dort ohnehin mit; ein Sweep ist dort
  gegenstandslos.
- **X-01-Gating**: Konvention seit PR 28 = `DiagnosticLog.active` (debuggable Build → logcat immer,
  Release nur mit Aufzeichnungs-Toggle `d_diag_enabled`, Default aus; `diagnostics/DiagnosticLog.kt:41-64`,
  Service-Muster `diag()` `AdaptKeyService.kt:2341-2354`). Die Sweep-Zeile sollte dasselbe Gate nutzen;
  `DiagnosticLog` ist ein prozessweiter Singleton und auch vom Loader/Lade-Pfad aus aufrufbar.
- **Nebenstelle**: `BackupExporter` öffnet die Stores ebenfalls über `DictionaryLoader.loadStores()`
  (`backup/BackupExporter.kt:24`) — ein Sweep IN den Reseed-Branches hätte denselben Blast Radius wie
  der Reseed selbst (idempotent, harmlos); ein Sweep daneben im Service-Lade-Pfad wäre enger gesteckt.
- **Open Points für den Nutzer-Call**: exakt vs. Fold-Deckung; Sweep bei Pack-Entfernung (s.o. — moot);
  Pending-Reset direct statt über den Writer (`PendingLearnStore.clear()` ist heute schon das direkte
  Aufrufer-Muster, `:9492`/`:9521`/`:9557`); stiller Sweep + Diagnosezeile als Default;
  neu: Schicksal von SAME-Spelling-Zeilen mit User-Personalisierung (freq-Boost, per Editor gesetzte
  Kategorien via `setLearnedCategories`, `SqliteDictionaryStore.kt:717-721`) — Plan-Default löscht sie.
- **Nutzer-Call 2026-12-10 (Diskussionschip, kein Go):**
  1. Same-Spelling-Zeilen mit **Kategorie-Edits verschonen** (kein Plan-Default-Löschen).
     **Teilentscheidung 2026-12-10: Variante (A) Provenienz-Flag** — additive Spalte (D-488-Muster,
     guarded ALTER), gesetzt ausschließlich im Editor-Save (`LearnedWordsActivity.kt:278-280`, der
     Kategorien+Lemma gemeinsam schreibt); der Sweep löscht nur exakt-passende UNFLAGGED Zeilen,
     Editor-edited Zeilen überleben dauerhaft (bis der Nutzer sie selbst vergisst). Konsequenzen,
     im Chip mitzunehmen: das Flag muss ins Backup-Format (learnedWords tragen heute nur
     word/freq/pos — ein Restore ohne Flag würde den Schutz verlieren; Lemma fährt heute ohnehin
     nicht im Backup); reine Freq-Boost-Zeilen ohne Flag werden weiterhin gelöscht (vom Nutzer
     so akzeptiert).
  2. **UI-Anforderung 2026-12-10 (in §0/§2/Gerät eingearbeitet):** Gelernt-Editor zeigt für
     "exakt im Stock, nur Kategorien anders" ein Ausrufezeichen am Wort und eine erklärende
     Popup-Notiz (inkl. Stock-Kategorien); Löschen läuft über den vorhandenen Dialog-Button.
     Gehört zu D-639 (gleiches Feature, gleicher Chip) — keine eigene D-Nummer.
  3. **Umsetzung 2026-12-10 (nach Nutzer-Go):** `user_edited INTEGER NOT NULL DEFAULT 0` auf
     TABLE_LEARNED (guarded ALTER, Flag nur vom Editor-Save gesetzt, Carry durch learn/unlearn/recase),
     `purgeLearnedCoveredByBundled()` über `inWriteTransaction`, `LearnedStockPurge.sweep(context, store)`
     (Pending-Reset direct + X-01-Zeile, Gate `DiagnosticLog.active`) an beiden Reseed-Branches in
     `DictionaryLoader.loadStores`, Editor-Marker `!` (nach D-404s `*`, feste Reihenfolge) + Popup-Notiz
     inkl. Stock-Kategorien (neuer Read `bundledPartsOfSpeechOf`), Strings EN + alle 30 Locale-Dateien
     (UiLocaleConsistencyTest zwingt die volle Abdeckung). 7 neue Robo-Pins in
     SqliteDictionaryStoreRoboTest; Suite grün 2.391 je Variante (vorher 2.384), Bump 1.4.44/680 als
     eigener Commit. Offen: Geräteabnahme; der Move nach done/ fährt bei der Nutzer-Bestätigung.
