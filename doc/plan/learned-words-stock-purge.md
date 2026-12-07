# AdaptKey — Plan: Gelernte Wörter beim Wörterbuch-Install/Update bereinigen

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 8 von 10, Umsetzung noch nicht begonnen.**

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
  (`dictionary/SqliteDictionaryStore.kt:441-451`) wird zur wiederkehrenden, versionslosen Variante
  verallgemeinert. D-547 (frisch gelernte Einträge für bereits gebündelte Wörter bekommen die gebündelten
  Lesarten) reduziert die Zielmenge zusätzlich — Schnittmenge im Chip dokumentieren.
- Diagnose: eine X-01-Zeile mit der Säuberungs-Zahl je Sweep; sonst still (D-178-Präzedenz: kein UI).
- Kein Feature-Tip.

## 1. Befund (Analyse 2026-12-07)

- Heute passiert beim Install NICHTS mit den gelernten Wörtern: D-334 entfernte das alte `deleteDatabase`;
  der Reseed leert nur `words`/`bigrams` (`resetBundledWords()`, `SqliteDictionaryStore.kt:365-370`) —
  learned/blacklist bleiben unberührt. Reseed-Anlässe: BUNDLED_DICTIONARY_VERSION (jetzt 7,
  `dictionary/DictionaryLoader.kt:82`, `:155-158`) und Paket-Versionswechsel (`:159-164`).
- Store-Struktur: `learned (wkey, word, freq, pos, last_touched)` (`:93`), `learned_bigrams`/
  `learned_trigrams`, `pending_blacklist` (`:108`); Promotion über PendingLearnStore /
  `promoteOrCountPending()` (`AdaptKeyService.kt:8744-8770`); pending counts leben in einer separaten
  SharedPreferences-Datei (`dictionary/PendingLearnStore.kt:34-36`). Der D-389-Tages-Sweep
  (`maybeRunDailyExpirySweeps()`, `:1332-1342`) ist das Muster für Sweep-Anbindung — dieser neue Sweep hängt
  aber an den Install-Anlässen selbst ("sofort", wie gefordert), nicht am Kalender.
- `bundledEntryOf(wkey)` liefert die gebündelte Schreibweise zum exakten Vergleich.

## 2. Umsetzung

1. `SqliteDictionaryStore.purgeLearnedCoveredByBundled(): List<String>` — SELECT learned, deren wkey im
   Bündel liegt UND `learned.word == bundled.word` (exakt, Casing-sensitiv) → DELETE je Zeile; Rückgabe der
   betroffenen wkeys (die der Aufrufer für die Pending-Reset braucht); alles in einem Transaction.
2. Aufrufstellen: `importPack()` nach erfolgreichem Install (`settings/LanguagePacksActivity.kt:410-489`)
   und nach Reseed in `DictionaryLoader` (`:155-164`) — je Sprache, idempotent (mehrfacher Aufruf harmlos).
3. Pending-Reset: Zähler der betroffenen wkeys aus `PendingLearnStore` entfernen (Zugriff vom Aufrufer aus,
   Store gibt nur die wkeys zurück).
4. X-01-Diagnose-Zeile (Zahl je Sprache).
5. Tests (Robo-Store-Tests): exakte Deckung gelöscht; Casing-Override bleibt; Bigramm-Zeile bleibt und
   zeigt danach auf den gebündelten Eintrag (Chip zeigt die gebündelte Schreibweise); pending zurückgesetzt;
   Blacklist unberührt; Idempotenz (Doppel-Aufruf); D-547-Interaktion gepinnt.

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-639 im Einführungs-Commit gebucht; History § + Progress D-639 am Rundenende.
- **`rules/version-bump.md` lesen und befolgen:** ein Abschluss-Bump als eigener Commit nach grünem Build
  (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: ein Wort lernen, das nach einem Pack-Update auch im Stock existiert → nach dem Install ist es im
  Gelernt-Editor verschwunden; persönliche Groß-Overrides bleiben; Bigramm-Chips auf das Wort funktionieren
  weiter (jetzt mit Stock-Schreibweise).
