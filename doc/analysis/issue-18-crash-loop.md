# Issue #18: crash loop on a fresh install with a large language pack

Status: CLOSED (analysis only, no code change - the fix predates the report).

| | |
|---|---|
| Report | GitHub issue #18 ("app crash"), misibacsi, 2026-11-01 |
| Device | Nothing Phone 3a, Nothing OS 5.0, Android 17 (SDK 37) |
| Install | Fresh install from F-Droid (Droid-ify/Fdroid-ify), version 1.2.87 (versionCode 583, tagged 2026-10-27) |
| Symptom | ~4 s after typing begins the IME process dies, restarts once, dies again after ~4 s; manual start possible; cache clear / app stop / reboot ineffective; host apps Cx File Explorer (txt) and Reddit |
| Language context | Hungarian user/UI translation; Hungarian language pack probably imported before the crashes ("Maybe I installed the Hungarian package before the crash", unconfirmed) |
| Diagnosis | 2026-12-21, from the `v1.2.87` tag (chat analysis session) |
| Outcome | Owner comment 2026-12-21, reporter reply same day: "The problem was solved some version ago ... Now it is at 1.4.24" - closed as completed 2026-12-21. No logcat needed. |
| Root cause topic | D-505 (Import Streaming) - the fix, shipped v1.2.91 (2026-10-28, commit `f6c9eea8`), one day after the reporter's version |

## Root cause (reconstruction from the v1.2.87 tag)

The reported loop is an **OutOfMemoryError on the dictionary seeding background thread** for an
installed large language pack - the second, "unreported" OOM site that D-505 (Import Streaming)
describes for `fi/uk/it/pl` and closed for the import+seed pipeline as a whole.

1. First text input starts the IME service. `onCreate()` (`AdaptKeyService.kt:902` at v1.2.87) calls
   `loadDictionariesAsync()` (`AdaptKeyService.kt:1130`): a bare `Thread { ... }` - an uncaught
   Throwable there kills the process.
2. `DictionaryLoader.loadStores()` (`DictionaryLoader.kt:104-136` at v1.2.87) seeds the bundled
   English store first (small asset: 2.9 MB dict.tsv, 116k rows), then every installed pack whose
   store `isEmpty()`.
3. `seed()` (`DictionaryLoader.kt:138-153` at v1.2.87) materialises both pack files as **whole
   UTF-16 strings** (`LanguagePackStorage.readWords/readBigrams` = `readText(Charsets.UTF_8)`) and
   builds **complete entry lists** (`DictionaryAssetParser.parseWords/parseBigrams`,
   `DictionaryAssetParser.kt:26/51` - no `runCatching` around the parse).
4. The Hungarian pack is in the fatal size class: `dictionaries/hu/dict.tsv` 31.9 MB (985,299
   rows) + `bigram.tsv` 30.9 MB = ~63 MB raw, ~126 MB as UTF-16, plus ~1 M `WordEntry` and ~1.5 M
   bigram objects - several hundred MB against the ~256 MiB app heap (`largeHeap` deliberately
   declined; see the D-505 KDoc). The OOM escapes uncaught -> process death.
5. `bulkImport` is **one all-or-nothing transaction** (`SqliteDictionaryStore.kt:338-346` at
   v1.2.87): the OOM rolls back, the store stays empty, `installedPackVersion` is only recorded
   after a successful seed (`DictionaryLoader.kt:110-112`) - so **every process restart repeats the
   identical path**. Cache clearing cannot help: pack (`LanguagePackStorage.packDir` =
   `context.filesDir`) and database live in internal storage, not in the cache.
6. Timing: English seeds first (~1-2 s), then the hu read+parse runs ~2-4 s under GC pressure
   before the heap collapses - the death lands ~3-6 s into the first typing session, i.e. the
   reported "after 4 sec".
7. Restart pattern: the system re-binds a crashed IME once (the reported "restarts once"), gives up
   after the second immediate death (reported "I can start it with hand"), and the deterministic
   loop repeats on every session ("The same symptom repeats").

Why only this reporter: the German pack (6.4 MB total) never leaves comfortable heap territory,
the Russian pack (214 MB inflated) already died at the *import* ("Import failed", the report
behind D-505), and Hungarian sits in the band where the **import succeeds (~63 MB of inflated
bytes fits) but the seed dies**. Pre-D-505 the two stages had different memory profiles - "a pack
that imports fine can still OOM at seed" is the transferable lesson.

## Alternatives checked and ruled out (all against the v1.2.87 tag)

- Hungarian UI strings: format-placeholder sets identical to the default file, 362/362 strings.
- Dictionary routing into a language without a store: `resolveDict()` has the English early return
  (`AdaptKeyService.kt:8014-8016` at v1.2.87) and the `providers.containsKey` guard (`:8005`);
  the D-130 promotion can therefore never reach a storeless language; both
  `providers.getValue(Language.GERMAN)` sites are gated on German being installed/active.
- Tier-3/LLM (ONNX era): inert without an imported model (`OnnxTier3Provider.createIfAvailable`
  returns null), auto-download impossible (no INTERNET permission in the manifest).
- Feature tips / gesture tips: did not exist yet (D-559/D-626 landed December 2026).
- Main-thread ANR candidates: onCreate's asset loads are small; the insets recheck loop is bounded
  (5 x 500 ms) and null-safe; suggestions run on executors with the store swap posted after seeding.
- Android 17 itself: issue #20's diagnostic log (Pixel 9a) shows `sdk=37` typing normally - no
  SDK-gated crash path exists in 1.2.87, and `Build.MANUFACTURER` is only read for a log line.

## Evidence gap, and why the closure still counts

No stack trace exists: the in-app diagnostic protocol is a memory-only 60 s ring buffer
(`DiagnosticLog.kt`) and dies with the process, so it cannot capture a crash by design; a
`logcat -b crash` capture was requested but became unnecessary. The diagnosis is therefore a
code-based reconstruction - but the reporter's confirmation that the problem was gone after
updating to the current F-Droid release (1.4.24, versionCode 660, which includes D-505) matches it
exactly. The current pipeline keeps both stages streaming with constant heap use
(`DictionaryLoader.kt` `SEED_CHUNK_SIZE = 20_000` chunked transactions, `LanguagePackInstaller.kt`
readVersion/extract/write staging) and records the pack version only after a fully successful seed.

## Side note parked for a possible future look

The reporter saw a transient black-on-black font issue in Proton Mail (set "black background",
font stayed black/invisible; self-resolved after a day, now running black-on-white). Not
reproduced, reporter suspects Proton Mail itself; recorded here as the only lead if a similar
host-app colour report ever returns.
