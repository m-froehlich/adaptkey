// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteStatement
import java.io.Reader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Persistent {@link DictionaryStore} backed by SQLite (A-04: survives app updates).
 * 
 * A thin data-access layer: all ranking and policy live in {@link DictionarySuggestionProvider}.
 * Case-insensitive matching uses an explicit lower-cased key column (rather than {@code COLLATE
 * NOCASE}, which does not fold German umlauts). This class is exercised by instrumented tests; the
 * store-independent logic is unit-tested through {@link InMemoryDictionaryStore}.
 * 
 * D-177: the bundled dictionary ({@link #TABLE_WORDS} / {@link #TABLE_BIGRAMS}, seeded once from the
 * asset) and the user's own learned vocabulary ({@link #TABLE_LEARNED} / {@link #TABLE_LEARNED_BIGRAMS},
 * written only by {@link #learn}/{@link #unlearn}/{@link #forget}) are kept in entirely separate
 * tables, by direct instruction - the bundled tables must stay untouched by adaptive learning, so a
 * future dictionary-asset update can replace them cleanly without resetting anything the user has
 * personally taught the keyboard. Every read that represents "does the keyboard know this word"
 * (frequency, known-ness, part of speech, prefix/fuzzy candidate search, bigram successors) merges both
 * sources; only {@link #isBundledWord} and {@link #learnedWords} look at a single source deliberately,
 * since callers need exactly that distinction (a real dictionary word must be permanently blacklisted to
 * be suppressed; a purely self-taught one can simply be forgotten - see {@link #forget}).
 */
class SqliteDictionaryStore(context: Context, databaseName: String = DATABASE_NAME) :
    SQLiteOpenHelper(context, databaseName, null, DATABASE_VERSION), DictionaryStore {
    
    private val db: SQLiteDatabase
        get() = writableDatabase
    
    // Read caches. Every instance opened on the same database file (the service's own store and the
    // settings editors' instances) shares one pair of counters, so a write through any of them
    // invalidates the caches of all. A cached value is tagged with the counter read BEFORE its query
    // and the counter is bumped AFTER each committed write, so a racing read can never outlive a write.
    private val counters: SharedCounters = SHARED_COUNTERS.computeIfAbsent(databaseName) { SharedCounters() }
    
    // The blacklist table is small and consulted per candidate on every correction scan, so it is held
    // as an immutable key set, swapped atomically.
    private class BlacklistSnapshot(val generation: Long, val keys: Set<String>)
    
    @Volatile
    private var blacklistSnapshot: BlacklistSnapshot? = null
    private val blacklistLock = Any()
    
    // Bundled + learned rows per lower-cased key, LRU, cleared once the write generation moves on.
    private class WordRows(val bundled: WordEntry?, val learned: WordEntry?, val learnedLastTouched: Long) {
        val merged: WordEntry? = mergeEntries(bundled, learned)
    }
    
    private val rowCache = object : LinkedHashMap<String, WordRows>(ROW_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WordRows>?): Boolean = size > ROW_CACHE_SIZE
    }
    private var rowCacheGeneration = -1L // guarded by rowCache
    
    // Compiled point lookups per table; a statement is not thread-safe, so each use holds the map's lock.
    private val bigramStatements = HashMap<String, SQLiteStatement>()
    private var statementDatabase: SQLiteDatabase? = null // guarded by bigramStatements
    
    // D-688: the inflection patterns, loaded on the first question about word forms and again after an import.
    // `patterns` is null when the installed dictionary has no complete form layer.
    private class LoadedForms(val generation: Long, val patterns: FormPatterns?)
    
    @Volatile
    private var loadedForms: LoadedForms? = null
    private val formsLock = Any()
    
    init {
        // D-177/D-178: additive and idempotent (CREATE TABLE IF NOT EXISTS), so it reaches an
        // already-installed device's existing database - whose onCreate() ran long before these tables
        // existed - without any destructive DATABASE_VERSION bump/reimport, exactly like §107's
        // bundled-blacklist seeding. Also covers the ordinary fresh-install path, where onCreate() below
        // already created everything and this is a harmless no-op.
        ensureAdditiveSchema(db)
        ensureLastTouchedColumn(db)
        ensureLemmaColumn(db)
        ensureLearnedLemmaColumn(db)
        ensureLearnedUserEditedColumn(db)
        ensureBigramLastTouchedColumn(db)
        ensureTrigramLastTouchedColumn(db)
        ensureSpellingColumns(db)
        ensureBlacklistProvenanceColumns(db)
        // Loaded at open (the stores are opened off the main thread), so the first lookup never queries.
        blacklistKeys()
    }
    
    /**
     * D-212: enables write-ahead logging - without it, SQLite's default rollback-journal mode serialises
     * *every* access to this connection across threads, so [de.froehlichmedia.adaptkey.AdaptKeyService]'s
     * D-211 background suggestion search (reading via [correctionCandidates]) would still block the main
     * thread's own per-keystroke prefix-completion read ([unigramsByPrefix]) behind the same lock -
     * confirmed as the likely cause after D-211 alone showed no measured improvement (a fresh device log
     * looked no better, in places worse, right after D-209 made the background read itself larger). WAL
     * allows genuine concurrent readers, which is exactly this situation: one thread reading in the
     * background while another reads (and occasionally writes, e.g. [learn]) on the main thread.
     */
    override fun onConfigure(database: SQLiteDatabase) {
        super.onConfigure(database)
        database.enableWriteAheadLogging()
    }
    
    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE $TABLE_WORDS (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, lemma TEXT)"
        )
        database.execSQL(
            "CREATE TABLE $TABLE_BIGRAMS (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (prevkey, wkey))"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_BLACKLIST (wkey TEXT PRIMARY KEY, category TEXT NOT NULL, origin TEXT, added_at INTEGER)"
        )
        ensureAdditiveSchema(database)
    }
    
    /**
     * D-688: only the stock tables are rebuilt; [DictionaryLoader] then finds an empty store and seeds it again. Everything
     * personal - learned words and their context, the blacklists - is left alone: it exists nowhere else.
     */
    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        STOCK_TABLES.forEach { database.execSQL("DROP TABLE IF EXISTS $it") }
        onCreate(database)
        database.delete(TABLE_META, "key = ?", arrayOf(META_KEY_FORMS_COMPLETE))
    }
    
    private fun ensureAdditiveSchema(database: SQLiteDatabase) {
        // D-639: `user_edited` is the row's provenance flag for the learned-stock purge - set (to 1) only
        // by the Learned Words editor's own Save, never by the learning pipeline, so [purgeLearnedCoveredByBundled]
        // can tell a deliberate user correction apart from anything that arrived by ordinary typing.
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_LEARNED (wkey TEXT PRIMARY KEY, word TEXT NOT NULL, freq INTEGER NOT NULL, pos TEXT NOT NULL, user_edited INTEGER NOT NULL DEFAULT 0)"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_LEARNED_BIGRAMS (prevkey TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY (prevkey, wkey))"
        )
        // D-246: S-07 trigram support - personal-only (no bundled counterpart, unlike the bigram tables),
        // so there is only ever a single "learned" table here, not a bundled/learned pair. Additive/
        // idempotent like every other table in this method, reaching an already-installed device without a
        // DATABASE_VERSION bump.
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_LEARNED_TRIGRAMS " +
                "(w1key TEXT NOT NULL, w2key TEXT NOT NULL, wkey TEXT NOT NULL, count INTEGER NOT NULL, " +
                "PRIMARY KEY (w1key, w2key, wkey))"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_PENDING_BLACKLIST (wkey TEXT PRIMARY KEY, ts INTEGER NOT NULL)"
        )
        // D-606: the casing-scoped blacklist - exact surfaces only (the column is literally named
        // `surface`: unlike TABLE_BLACKLIST's `wkey`, its value is never lowered). Additive/idempotent
        // like every other table in this method, reaching an already-installed device without a
        // DATABASE_VERSION bump. A rejected "Fröhlich" lives here while the bundled stock word
        // "fröhlich" stays completely untouched in TABLE_WORDS/TABLE_BLACKLIST terms.
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_BLACKLIST_CASING (surface TEXT PRIMARY KEY, origin TEXT, added_at INTEGER)"
        )
        // D-178: tracks the bundled dictionary content version so DictionaryLoader can tell an
        // already-seeded store apart from one still holding pre-D-177 words that were learned straight into
        // TABLE_WORDS, back when learn() had no separate table to write to yet.
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_META (key TEXT PRIMARY KEY, value TEXT NOT NULL)"
        )
        // D-688: the form layer (see FormPatterns). Additive like everything here, so no DATABASE_VERSION bump.
        database.execSQL("CREATE TABLE IF NOT EXISTS $TABLE_FORM_BUNDLES (id INTEGER PRIMARY KEY, bundles TEXT NOT NULL)")
        database.execSQL("CREATE TABLE IF NOT EXISTS $TABLE_FORM_PATTERNS (id INTEGER PRIMARY KEY, cells TEXT NOT NULL)")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_LEXEMES (rank INTEGER PRIMARY KEY, stemkey TEXT NOT NULL, stem TEXT NOT NULL, " +
                "pattern INTEGER NOT NULL, pos TEXT NOT NULL, features TEXT NOT NULL)"
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS ${TABLE_LEXEMES}_stemkey ON $TABLE_LEXEMES (stemkey)")
    }
    
    /**
     * D-388: adds [TABLE_LEARNED]'s `last_touched` column (epoch millis, stamped on every write - see
     * [putWordInternal]) when this database predates it - guarded, not blindly re-run every open, since
     * SQLite's own `ALTER TABLE ADD COLUMN` fails outright if the column already exists (unlike
     * [ensureAdditiveSchema]'s `CREATE TABLE IF NOT EXISTS` calls, which are naturally idempotent).
     * Existing rows are seeded with strictly increasing timestamps, one second apart, in alphabetical
     * order - not the arbitrary order SQLite would otherwise leave them in - so a fresh "most recently
     * used" view over already-existing data reads as a stable, alphabetically-ordered block (the
     * oldest-looking entries) rather than looking shuffled. Any word actually learned after this
     * migration gets a real [System.currentTimeMillis] timestamp, astronomically larger than this seed
     * range, so it naturally sorts above every seeded row without any further work.
     */
    private fun ensureLastTouchedColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_LEARNED)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "last_touched" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_LEARNED ADD COLUMN last_touched INTEGER NOT NULL DEFAULT 0")
        val wkeys = ArrayList<String>()
        database.rawQuery("SELECT wkey FROM $TABLE_LEARNED", null).use { cursor ->
            while (cursor.moveToNext()) {
                wkeys.add(cursor.getString(0))
            }
        }
        database.beginTransaction()
        try {
            wkeys.sorted().forEachIndexed { index, wkey ->
                database.execSQL(
                    "UPDATE $TABLE_LEARNED SET last_touched = ? WHERE wkey = ?",
                    arrayOf(index.toLong() * SEED_TIMESTAMP_STEP_MS, wkey)
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
    
    /**
     * D-412: adds [TABLE_WORDS]'s `lemma` column when this database predates it - same guarded-`ALTER
     * TABLE` pattern as [ensureLastTouchedColumn] (`PRAGMA table_info` presence check, since `ADD COLUMN`
     * fails outright if the column already exists). Unlike that migration, no existing-row backfill is
     * needed: [TABLE_WORDS] is entirely reseedable from the language-pack asset ([resetBundledWords] +
     * [bulkImport]), so a `NULL` default for every pre-existing row is simply correct until the next
     * reimport populates the real links - never [TABLE_LEARNED], whose own `lemma` column (added
     * separately by [ensureLearnedLemmaColumn]) this bundled-only migration must never touch.
     */
    private fun ensureLemmaColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_WORDS)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "lemma" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_WORDS ADD COLUMN lemma TEXT")
    }
    
    /**
     * D-404: adds [TABLE_LEARNED]'s own `lemma` column when this database predates it - same guarded-`ALTER
     * TABLE` pattern as [ensureLastTouchedColumn]/[ensureLemmaColumn]. Unlike [ensureLemmaColumn],
     * [TABLE_LEARNED] can never simply be reseeded - it holds the user's own accumulated, irreplaceable
     * typing history, which must never be wiped by this migration (explicit design constraint).
     *
     * Every pre-existing row therefore gets a one-time, maximally conservative consolidation pass right
     * here: after the `ALTER TABLE`, every row starts with `lemma = NULL`; this fills in only the links a
     * plain forward suffix-strip lookup ([LearnedLemmaLinking.findLemma]) can find among the OTHER rows
     * already present in this same table - lookup-only, never a guessed write, exactly the same check
     * [linkLemma] applies to every future [learn] call. Running the forward check for every row already
     * covers both directions (an inflected form's own row finds its base; a base form's own row is found
     * *by* the inflected form's row when that one runs its own check), so no separate reverse sweep is
     * needed here the way [linkLemma] needs one for a single freshly-learned word.
     */
    private fun ensureLearnedLemmaColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_LEARNED)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "lemma" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_LEARNED ADD COLUMN lemma TEXT")
        val words = ArrayList<String>()
        database.rawQuery("SELECT wkey FROM $TABLE_LEARNED", null).use { cursor ->
            while (cursor.moveToNext()) {
                words.add(cursor.getString(0))
            }
        }
        val wordSet = words.toHashSet()
        database.beginTransaction()
        try {
            words.forEach { key ->
                val base = LearnedLemmaLinking.findLemma(key) { candidate -> candidate != key && candidate in wordSet }
                if (base != null) {
                    database.execSQL("UPDATE $TABLE_LEARNED SET lemma = ? WHERE wkey = ?", arrayOf(base, key))
                }
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
    
    /**
     * D-639: adds [TABLE_LEARNED]'s `user_edited` column when this database predates it - same
     * guarded-`ALTER TABLE` pattern as [ensureLearnedLemmaColumn] (PRAGMA presence check, since ADD COLUMN
     * fails outright on an existing column; the NOT NULL DEFAULT 0 shape is D-388's own last_touched
     * precedent). No existing-row backfill is needed or wanted: every row learned before this column
     * existed arrived by ordinary typing, never through the editor's Save, so 0 ("not user-edited") is
     * simply correct for all of them - a user who wants an existing entry protected re-saves it once in
     * the editor and the flag is set.
     */
    private fun ensureLearnedUserEditedColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_LEARNED)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "user_edited" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_LEARNED ADD COLUMN user_edited INTEGER NOT NULL DEFAULT 0")
    }
    
    /**
     * D-429: adds [TABLE_LEARNED_BIGRAMS]'s `last_touched` column when this database predates it - same
     * guarded-`ALTER TABLE` pattern as [ensureLastTouchedColumn] (D-388), extended here so
     * [LearnedBigramBoost] can apply the same recency boost to a self-learned bigram that D-411 already
     * applies to an individual learned word (W-05's own "deliberately deferred, no timestamp column
     * exists yet" gap, closed). Existing rows are seeded with strictly increasing timestamps, in
     * `prevkey`/`wkey` order - the same "stable, not-shuffled" reasoning [ensureLastTouchedColumn]
     * documents for [TABLE_LEARNED].
     */
    private fun ensureBigramLastTouchedColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_LEARNED_BIGRAMS)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "last_touched" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_LEARNED_BIGRAMS ADD COLUMN last_touched INTEGER NOT NULL DEFAULT 0")
        val keys = ArrayList<Pair<String, String>>()
        database.rawQuery("SELECT prevkey, wkey FROM $TABLE_LEARNED_BIGRAMS", null).use { cursor ->
            while (cursor.moveToNext()) {
                keys.add(cursor.getString(0) to cursor.getString(1))
            }
        }
        database.beginTransaction()
        try {
            keys.sortedWith(compareBy({ it.first }, { it.second })).forEachIndexed { index, (prevkey, wkey) ->
                database.execSQL(
                    "UPDATE $TABLE_LEARNED_BIGRAMS SET last_touched = ? WHERE prevkey = ? AND wkey = ?",
                    arrayOf(index.toLong() * SEED_TIMESTAMP_STEP_MS, prevkey, wkey)
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
    
    /**
     * D-429: adds [TABLE_LEARNED_TRIGRAMS]'s `last_touched` column when this database predates it -
     * identical reasoning and pattern to [ensureBigramLastTouchedColumn], seeded in `w1key`/`w2key`/`wkey`
     * order.
     */
    private fun ensureTrigramLastTouchedColumn(database: SQLiteDatabase) {
        val hasColumn = database.rawQuery("PRAGMA table_info($TABLE_LEARNED_TRIGRAMS)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.any { it == "last_touched" }
        }
        if (hasColumn) {
            return
        }
        database.execSQL("ALTER TABLE $TABLE_LEARNED_TRIGRAMS ADD COLUMN last_touched INTEGER NOT NULL DEFAULT 0")
        val keys = ArrayList<Triple<String, String, String>>()
        database.rawQuery("SELECT w1key, w2key, wkey FROM $TABLE_LEARNED_TRIGRAMS", null).use { cursor ->
            while (cursor.moveToNext()) {
                keys.add(Triple(cursor.getString(0), cursor.getString(1), cursor.getString(2)))
            }
        }
        database.beginTransaction()
        try {
            keys.sortedWith(compareBy({ it.first }, { it.second }, { it.third })).forEachIndexed { index, (w1key, w2key, wkey) ->
                database.execSQL(
                    "UPDATE $TABLE_LEARNED_TRIGRAMS SET last_touched = ? WHERE w1key = ? AND w2key = ? AND wkey = ?",
                    arrayOf(index.toLong() * SEED_TIMESTAMP_STEP_MS, w1key, w2key, wkey)
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }
    
    /**
     * D-723: adds the columns of [NgramSpelling] to both learned n-gram tables. Older rows have no spelling; nothing recorded it.
     */
    private fun ensureSpellingColumns(database: SQLiteDatabase) {
        for (table in listOf(TABLE_LEARNED_BIGRAMS, TABLE_LEARNED_TRIGRAMS)) {
            val columns = database.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.toSet()
            }
            for (column in listOf("spelling", "rival")) {
                if (column !in columns) {
                    database.execSQL("ALTER TABLE $table ADD COLUMN $column TEXT")
                }
            }
        }
    }
    
    /**
     * D-488: adds [TABLE_BLACKLIST]'s `origin`/`added_at` provenance columns when this database predates
     * them - the same guarded-`ALTER TABLE` pattern as every other column migration here
     * (`PRAGMA table_info` presence check, since `ADD COLUMN` fails outright if the column already
     * exists). No existing-row backfill is needed or possible: a pre-D-488 row's provenance was simply
     * never recorded, so it stays `NULL` and reads back as [BlacklistOrigin.UNKNOWN] with timestamp 0 -
     * displayed as "unknown (from an earlier version)". The blacklist is tiny (a handful of rows), so
     * the two presence checks cost nothing on a store open.
     */
    private fun ensureBlacklistProvenanceColumns(database: SQLiteDatabase) {
        val columns = database.rawQuery("PRAGMA table_info($TABLE_BLACKLIST)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }.toSet()
        }
        if ("origin" !in columns) {
            database.execSQL("ALTER TABLE $TABLE_BLACKLIST ADD COLUMN origin TEXT")
        }
        if ("added_at" !in columns) {
            database.execSQL("ALTER TABLE $TABLE_BLACKLIST ADD COLUMN added_at INTEGER")
        }
    }
    
    override fun putWord(entry: WordEntry) {
        putWordInternal(TABLE_WORDS, entry.word, entry.frequency, entry.partsOfSpeech, lemma = entry.lemma)
    }
    
    /**
     * Bulk-imports a real dictionary (unigrams + bigrams) in a single transaction, for the one-time
     * first-run seeding from the bundled asset. Far faster than individual [putWord] / [putBigram]
     * calls for the ~100k-entry lexicons. Always the bundled tables - never the learned ones.
     * 
     * @param words the unigram entries to insert
     * @param bigrams the bigram rows to insert
     */
    fun bulkImport(words: List<WordEntry>, bigrams: List<DictionaryAssetParser.Bigram>) {
        val database = db
        database.beginTransaction()
        try {
            words.forEach { putWordInternal(TABLE_WORDS, it.word, it.frequency, it.partsOfSpeech, lemma = it.lemma) }
            bigrams.forEach { putBigramInternal(TABLE_BIGRAMS, it.previousWord, it.word, it.count) }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        noteWrite()
    }
    
    /**
     * D-178: wipes only the bundled tables ([TABLE_WORDS] / [TABLE_BIGRAMS]), leaving the learned overlay,
     * the blacklist, and the pending-blacklist marks untouched, so [DictionaryLoader] can reseed a clean
     * copy of the bundled asset - flushing out any word that was learned straight into [TABLE_WORDS] by a
     * pre-D-177 build, back before [learn] had a separate table of its own to write to, and that would
     * otherwise sit there forever, indistinguishable from a real dictionary entry.
     */
    fun resetBundledWords() {
        val database = db
        database.beginTransaction()
        try {
            database.execSQL("DELETE FROM $TABLE_WORDS")
            database.execSQL("DELETE FROM $TABLE_BIGRAMS")
            deleteForms(database)
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        noteWrite()
        counters.forms.incrementAndGet()
    }
    
    private fun deleteForms(database: SQLiteDatabase) {
        database.delete(TABLE_META, "key = ?", arrayOf(META_KEY_FORMS_COMPLETE))
        database.execSQL("DELETE FROM $TABLE_LEXEMES")
        database.execSQL("DELETE FROM $TABLE_FORM_PATTERNS")
        database.execSQL("DELETE FROM $TABLE_FORM_BUNDLES")
    }
    
    /**
     * D-688: replaces the form layer, in several transactions so that a large language does not block for long. The layer
     * only becomes visible with the last one: after an interrupted or failed import the store answers
     * [WordFormsResult.NoData] instead of working with half of the data.
     *
     * @param reader the content of a `forms.tsv` (closed by this call)
     * @param chunkSize how many lexemes one transaction carries
     *
     * @throws java.io.IOException if the content cannot be read or does not follow the format
     */
    fun importForms(reader: Reader, chunkSize: Int) {
        reader.use {
            try {
                inWriteTransaction { deleteForms(db) }
                counters.forms.incrementAndGet()
                WordFormsParser.parse(it, chunkSize, object : WordFormsParser.Target {
                    override fun bundles(texts: List<String>) = insertNumbered(TABLE_FORM_BUNDLES, texts)
                    
                    override fun patterns(texts: List<String>) = insertNumbered(TABLE_FORM_PATTERNS, texts)
                    
                    override fun lexemes(rows: List<LexemeRow>) = insertLexemes(rows)
                })
                putMeta(META_KEY_FORMS_COMPLETE, "1")
            } finally {
                counters.forms.incrementAndGet()
            }
        }
    }
    
    private fun insertNumbered(table: String, texts: List<String>) = inWriteTransaction {
        db.compileStatement("INSERT INTO $table VALUES (?, ?)").use { statement ->
            texts.forEachIndexed { id, text ->
                statement.bindLong(1, id.toLong())
                statement.bindString(2, text)
                statement.executeInsert()
            }
        }
    }
    
    private fun insertLexemes(rows: List<LexemeRow>) = inWriteTransaction {
        db.compileStatement("INSERT INTO $TABLE_LEXEMES VALUES (?, ?, ?, ?, ?, ?)").use { statement ->
            rows.forEach { row ->
                statement.bindLong(1, row.rank.toLong())
                statement.bindString(2, formKey(row.stem))
                statement.bindString(3, row.stem)
                statement.bindLong(4, row.pattern.toLong())
                statement.bindString(5, row.partOfSpeech)
                statement.bindString(6, row.features)
                statement.executeInsert()
            }
        }
    }
    
    /** The patterns of the current form layer, or null without one. */
    private fun formPatterns(): FormPatterns? {
        loadedForms?.let { if (it.generation == counters.forms.get()) return it.patterns }
        synchronized(formsLock) {
            val generation = counters.forms.get()
            loadedForms?.let { if (it.generation == generation) return it.patterns }
            val patterns = if (meta(META_KEY_FORMS_COMPLETE) == null) null else readPatterns()
            loadedForms = LoadedForms(generation, patterns)
            return patterns
        }
    }
    
    private fun readPatterns(): FormPatterns {
        val builder = FormPatterns.Builder()
        db.rawQuery("SELECT bundles FROM $TABLE_FORM_BUNDLES ORDER BY id", null).use { cursor ->
            while (cursor.moveToNext()) {
                builder.addBundles(cursor.getString(0))
            }
        }
        db.rawQuery("SELECT cells FROM $TABLE_FORM_PATTERNS ORDER BY id", null).use { cursor ->
            while (cursor.moveToNext()) {
                builder.addPattern(cursor.getString(0))
            }
        }
        return builder.build()
    }
    
    private fun readLexemes(query: String, arguments: Array<String>): List<LexemeRow> {
        val result = ArrayList<LexemeRow>()
        db.rawQuery(query, arguments).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(LexemeRow(cursor.getString(0), cursor.getInt(1), cursor.getString(2), cursor.getString(3), cursor.getInt(4)))
            }
        }
        return result
    }
    
    private fun lexemesByStem(stems: Set<String>): List<LexemeRow> {
        // SQLite allows 999 arguments per statement; a word of ordinary length has a handful of possible stems.
        return stems.chunked(MAX_SQL_ARGUMENTS).flatMap { part ->
            readLexemes(
                "SELECT stem, pattern, pos, features, rank FROM $TABLE_LEXEMES WHERE stemkey IN (${part.joinToString(",") { "?" }})",
                part.toTypedArray()
            )
        }
    }
    
    override fun readingsOf(word: String): WordFormsResult = withForms { patterns ->
        val readings = patterns.readingsOf(word, ::lexemesByStem)
        if (readings.isEmpty()) WordFormsResult.UnknownWord else WordFormsResult.Found(readings)
    }
    
    /** @return D-693: whether the dictionary has a complete form layer, which only the revised packs of D-688 have */
    fun hasWordForms(): Boolean = meta(META_KEY_FORMS_COMPLETE) != null
    
    override fun formsOf(lexeme: Lexeme): List<WordForm> = formPatterns()?.formsOf(lexeme) ?: emptyList()
    
    override fun lexemes(partOfSpeech: String, limit: Int): List<Lexeme> {
        val patterns = formPatterns() ?: return emptyList()
        val query = "SELECT stem, pattern, pos, features, rank FROM $TABLE_LEXEMES WHERE pos = ? ORDER BY rank LIMIT $limit"
        return readLexemes(query, arrayOf(partOfSpeech)).mapNotNull(patterns::lexemeOf)
    }
    
    override fun forms(word: String, features: Set<String>): WordFormsResult = withForms { patterns ->
        patterns.forms(word, features, ::lexemesByStem)
    }
    
    /**
     * Answers a question with the current patterns. If the dictionary was reseeded meanwhile, patterns and lexemes may stem
     * from different packs, so that answer is thrown away.
     */
    private fun withForms(question: (FormPatterns) -> WordFormsResult): WordFormsResult {
        val generation = counters.forms.get()
        val patterns = formPatterns() ?: return WordFormsResult.NoData
        val answer = question(patterns)
        return if (counters.forms.get() == generation) answer else WordFormsResult.NoData
    }
    
    private fun meta(key: String): String? {
        return db.rawQuery("SELECT value FROM $TABLE_META WHERE key = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
    
    private fun putMeta(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    /**
     * D-688: the data level of the language pack this store was last seeded from, see [LanguagePackDataLevel].
     *
     * @return the recorded level, [LanguagePackDataLevel.BASIC] if none is recorded
     */
    fun installedPackDataLevel(): Int {
        return meta(META_KEY_INSTALLED_PACK_DATA_LEVEL)?.toIntOrNull() ?: LanguagePackDataLevel.BASIC
    }
    
    /**
     * Records the data level this store was seeded from, so that the next start does not seed it again.
     *
     * @param level the level to record
     */
    fun setInstalledPackDataLevel(level: Int) {
        putMeta(META_KEY_INSTALLED_PACK_DATA_LEVEL, level.toString())
    }
    
    /**
     * D-178: the bundled dictionary content version last seeded into this store, or 0 if never recorded
     * (every store that predates this mechanism).
     * 
     * @return the recorded version, or 0 if none is recorded yet
     */
    fun bundledContentVersion(): Int {
        db.rawQuery("SELECT value FROM $TABLE_META WHERE key = ?", arrayOf(META_KEY_BUNDLED_VERSION)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: 0 else 0
        }
    }
    
    /**
     * Records the bundled dictionary content version this store now holds, so a later
     * [DictionaryLoader.loadStores] call does not reseed it again until the constant is bumped further.
     * 
     * @param version the version to record
     */
    fun setBundledContentVersion(version: Int) {
        val values = ContentValues().apply {
            put("key", META_KEY_BUNDLED_VERSION)
            put("value", version.toString())
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    /**
     * D-334: the version of the installed language-pack content last seeded into this store's
     * [TABLE_WORDS]/[TABLE_BIGRAMS], or 0 if never recorded (every store that predates this mechanism, or
     * a bundled-language store that is never tracked this way). Mirrors [bundledContentVersion]'s own
     * scheme, but for a D-280-installed pack rather than a bundled asset - lets [DictionaryLoader] reseed
     * only the seeded tables (leaving the learned overlay intact) when a newer pack was imported, instead of
     * the previous [android.content.Context.deleteDatabase] wipe that destroyed every learned word.
     * 
     * @return the recorded installed-pack version, or 0 if none is recorded yet
     */
    fun installedPackVersion(): Int {
        db.rawQuery("SELECT value FROM $TABLE_META WHERE key = ?", arrayOf(META_KEY_INSTALLED_PACK_VERSION)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: 0 else 0
        }
    }
    
    /**
     * Records the installed language-pack version this store now holds, so a later
     * [DictionaryLoader.loadStores] call does not reseed it again until [InstalledLanguagesStore.
     * installedVersion] moves further.
     * 
     * @param version the version to record
     */
    fun setInstalledPackVersion(version: Int) {
        val values = ContentValues().apply {
            put("key", META_KEY_INSTALLED_PACK_VERSION)
            put("value", version.toString())
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    /**
     * D-186: removes every [TABLE_LEARNED] / [TABLE_LEARNED_BIGRAMS] row whose key also exists in
     * [TABLE_WORDS] - a one-time flush for installs that accumulated bundled-word duplicates in the
     * learned overlay before [learn] stopped writing them there at all (see [learn]'s own KDoc). Never
     * touches [TABLE_WORDS]/[TABLE_BIGRAMS], the blacklist, or a genuinely self-taught word (one with no
     * bundled counterpart).
     */
    fun purgeBundledDuplicatesFromLearned() {
        val database = db
        database.beginTransaction()
        try {
            database.execSQL("DELETE FROM $TABLE_LEARNED WHERE wkey IN (SELECT wkey FROM $TABLE_WORDS)")
            database.execSQL("DELETE FROM $TABLE_LEARNED_BIGRAMS WHERE wkey IN (SELECT wkey FROM $TABLE_WORDS)")
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        noteWrite()
    }
    
    /**
     * D-639/D-691: removes the [TABLE_LEARNED] rows the bundled dictionary covers, as decided by [StockPurgeRule] -
     * the recurring, version-less generalization of [purgeBundledDuplicatesFromLearned] (D-186), run at the
     * dictionary-install occasions ([DictionaryLoader.loadStores]'s two reseed branches) instead of once
     * behind a version gate.
     *
     * Deliberately NOT touched: the bundled tables themselves (the stock entry is what the row duplicates),
     * learned bigram/trigram rows pointing at the covered wkey (the personal context keeps its value;
     * canonicalWordFor falls back to the bundled entry's surface), the blacklist and the pending-blacklist
     * (rejections stay rejections).
     *
     * @param thorough whether entries that differ from the stock go as well (the user's setting)
     *
     * @return the purged rows' wkeys (lower-cased), for the caller's pending-count reset
     *         ([PendingLearnStore]) - empty when nothing matched (the common case; also why this is
     *         safe to run idempotently on every reseed)
     */
    fun purgeLearnedCoveredByBundled(thorough: Boolean = false): List<String> {
        // Non-exclusive + noteWrite: same shape as every other write that must invalidate the word-row LRU
        // and the continuation memo across all instances of this database file.
        return inWriteTransaction {
            val purged = ArrayList<String>()
            db.rawQuery(
                "SELECT l.wkey, l.word, l.pos, l.user_edited, w.word, w.pos FROM $TABLE_LEARNED l " +
                    "JOIN $TABLE_WORDS w ON w.wkey = l.wkey",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val goes = StockPurgeRule.goes(
                        word = cursor.getString(1),
                        categories = parsePos(cursor.getString(2).orEmpty()),
                        userEdited = cursor.getInt(3) != 0,
                        stockWord = cursor.getString(4),
                        stockCategories = parsePos(cursor.getString(5).orEmpty()),
                        thorough = thorough
                    )
                    if (goes) {
                        purged.add(cursor.getString(0))
                    }
                }
            }
            purged.forEach { db.delete(TABLE_LEARNED, "wkey = ?", arrayOf(it)) }
            purged
        }
    }
    
    /**
     * D-186: the learned-overlay cleanup version last applied to this store, or 0 if never recorded -
     * mirrors [bundledContentVersion]'s own versioning scheme, but for [purgeBundledDuplicatesFromLearned]
     * instead of a bundled reseed.
     * 
     * @return the recorded version, or 0 if none is recorded yet
     */
    fun learnedCleanupVersion(): Int {
        db.rawQuery("SELECT value FROM $TABLE_META WHERE key = ?", arrayOf(META_KEY_LEARNED_CLEANUP_VERSION)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: 0 else 0
        }
    }
    
    /**
     * Records the learned-overlay cleanup version this store now holds, so a later
     * [DictionaryLoader.loadStores] call does not run [purgeBundledDuplicatesFromLearned] again until the
     * constant is bumped further.
     * 
     * @param version the version to record
     */
    fun setLearnedCleanupVersion(version: Int) {
        val values = ContentValues().apply {
            put("key", META_KEY_LEARNED_CLEANUP_VERSION)
            put("value", version.toString())
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    /**
     * D-327: removes the [previousWord] -> [word] bigram from BOTH the bundled table ([TABLE_BIGRAMS]) and
     * the personal learned table ([TABLE_LEARNED_BIGRAMS]) - a one-time, versioned purge for a specific
     * bundled bigram row that should never have shipped (e.g. "mein" -> "kampf", a Wikipedia-corpus
     * extraction artefact, not anything a user typed). Idempotent and a harmless no-op for a store that
     * never held the row, so it runs uniformly across every language store without a per-language guard.
     * Never touches unigrams, trigrams, the blacklist, or any other bigram.
     * 
     * @param previousWord the bigram's context word (any case)
     * @param word the predicted word (any case)
     */
    fun purgeBigram(previousWord: String, word: String) {
        val database = db
        database.beginTransaction()
        try {
            database.execSQL(
                "DELETE FROM $TABLE_BIGRAMS WHERE prevkey = ? AND wkey = ?",
                arrayOf(previousWord.lowercase(), word.lowercase())
            )
            database.execSQL(
                "DELETE FROM $TABLE_LEARNED_BIGRAMS WHERE prevkey = ? AND wkey = ?",
                arrayOf(previousWord.lowercase(), word.lowercase())
            )
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        noteWrite()
    }
    
    /**
     * D-327: the bigram-purge cleanup version last applied to this store, or 0 if never recorded -
     * mirrors [bundledContentVersion]'s own versioning scheme, but for [purgeBigram] instead of a bundled
     * reseed.
     * 
     * @return the recorded version, or 0 if none is recorded yet
     */
    fun bigramCleanupVersion(): Int {
        db.rawQuery("SELECT value FROM $TABLE_META WHERE key = ?", arrayOf(META_KEY_BIGRAM_CLEANUP_VERSION)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: 0 else 0
        }
    }
    
    /**
     * Records the bigram-purge cleanup version this store now holds, so a later
     * [DictionaryLoader.loadStores] call does not run [purgeBigram] again until the constant is bumped
     * further.
     * 
     * @param version the version to record
     */
    fun setBigramCleanupVersion(version: Int) {
        val values = ContentValues().apply {
            put("key", META_KEY_BIGRAM_CLEANUP_VERSION)
            put("value", version.toString())
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    override fun putBigram(previousWord: String, word: String, count: Long) {
        putBigramInternal(TABLE_BIGRAMS, previousWord, word, count)
    }
    
    override fun learn(
        word: String,
        previousWord: String?,
        previousPreviousWord: String?,
        seedFrequency: Long,
        categoryHint: PartOfSpeech?,
        spelling: SpellingEvidence
    ) {
        // D-177: always the learned table, regardless of whether word is also a bundled entry - reinforcing
        // an already-bundled word (e.g. "der") adds/updates a small personal overlay here rather than ever
        // touching TABLE_WORDS, so the bundled asset stays swappable. frequencyOf()/isKnownWord() etc. sum
        // both sources back together for ranking, so personalisation still works exactly as before from the
        // caller's perspective.
        val existing = learnedEntryOf(word)
        val familiar = listOfNotNull(existing?.word, bundledEntryOf(word)?.word)
        // D-264: a fresh learned entry uses the casing actually typed/committed, not the bundled entry's
        // own (if any) - letting a deliberately different-cased spelling (e.g. a preferred all-caps
        // acronym) become the one that wins in entryOf()/unigramsByPrefix() merges, instead of being
        // silently discarded in favour of whatever the bundled asset happens to store.
        val canonical = existing?.word ?: word
        // D-388: a genuinely new entry starts at seedFrequency (the caller's own choice - e.g. the pending
        // count already accumulated before promotion, see AdaptKeyService.learnWord()) rather than always
        // 1; an already-existing entry is reinforced exactly as before, ignoring seedFrequency entirely -
        // it only ever seeds a fresh row, never overrides an ongoing count.
        val frequency = existing?.let { it.frequency + 1L } ?: seedFrequency
        // D-404: a category is only ever set once, from whichever categoryHint call first supplies one -
        // never overridden afterwards, and never defaulted to anything when no hint is given (stays the
        // empty set, read by the editor as "unbekannt").
        // D-547: a *fresh* entry for a word the bundled dictionary already knows never stands on its own
        // hint alone - the bundled reading(s) ride along at creation, so the learned entry carries the same
        // union entryOf() merges anyway (the capitalised "Jetzt" over bundled OTHER is born NOUN,OTHER:
        // the casing override stays, D-264, but the entry is no longer nailed to noun-only capitalisation
        // by its own tags alone, and the Learned Words editor shows the honest union). Stored in
        // PartOfSpeech declaration order per the D-404-followup convention (OTHER last).
        val pos = when {
            existing != null && existing.partsOfSpeech.isNotEmpty() -> existing.partsOfSpeech
            else -> {
                val bundled = bundledEntryOf(word)?.partsOfSpeech ?: emptySet()
                val tags = if (bundled.isNotEmpty()) bundled else existing?.partsOfSpeech ?: emptySet()
                if (categoryHint != null) (tags + categoryHint).sortedBy { it.ordinal }.toSet() else tags
            }
        }
        val lemma = existing?.lemma ?: linkLemma(canonical)
        putWordInternal(
            TABLE_LEARNED, canonical, frequency, pos, lastTouched = System.currentTimeMillis(), lemma = lemma,
            // D-639: a reinforcement rewrites the row wholesale - carry an editor save's provenance flag
            // across, or the next stock purge would strip the protection it stands for.
            userEdited = existing != null && learnedUserEdited(word)
        )
        if (existing?.lemma == null && lemma == null) {
            // D-404: word itself may be the base of an already-learned inflected form still missing its
            // own link - the reverse direction, needed for the opening example ("Hundes" already learned,
            // "Hund" learned afterwards).
            linkExistingInflectionsTo(canonical)
        }
        addContext(word, previousWord, previousPreviousWord, spelling, familiar)
    }
    
    /**
     * D-404: the forward half of [LearnedLemmaLinking] - whether [word] is itself a plausible inflected
     * form of an already-learned base, lookup-only (see that object's own KDoc).
     *
     * @param word the word just learned (its own canonical casing)
     * @return the matching already-learned base form's key, or null when none is found
     */
    private fun linkLemma(word: String): String? {
        val lower = word.lowercase()
        return LearnedLemmaLinking.findLemma(word, ::readingsOf) { candidate -> candidate != lower && learnedEntryOf(candidate) != null }
    }
    
    /**
     * D-404: the reverse half of [LearnedLemmaLinking] - links every already-learned word matching one of
     * [baseWord]'s own candidate inflected forms back to it, provided [LearnedLemmaLinking.findLemma] agrees and it has no
     * link yet. Lookup-only - never creates a new entry, only fills in the `lemma` column of a row already
     * present.
     *
     * @param baseWord the word just learned, suspected of being a base form (its own canonical casing)
     */
    private fun linkExistingInflectionsTo(baseWord: String) {
        val lower = baseWord.lowercase()
        for (candidate in LearnedLemmaLinking.candidateInflections(lower, this)) {
            val row = learnedEntryOf(candidate) ?: continue
            if (row.lemma == null && LearnedLemmaLinking.findLemma(row.word, ::readingsOf) { it == lower } != null) {
                setLearnedLemma(candidate, lower)
            }
        }
    }
    
    override fun setLearnedLemma(word: String, lemma: String?) {
        val values = ContentValues().apply { put("lemma", lemma) }
        db.update(TABLE_LEARNED, values, "wkey = ?", arrayOf(word.lowercase()))
        noteWrite()
    }
    
    /**
     * D-404: sets (or clears) an already-learned word's own category tags directly - the Learned Words
     * editor's own multi-select category field, letting a power user correct a category the capitalisation
     * heuristic got wrong (or never determined at all). A plain column update; a no-op when [word] is not
     * currently a learned entry.
     *
     * @param word the learned word to recategorise (any case)
     * @param categories the new category tags, or empty to reset back to "unbekannt"
     */
    fun setLearnedCategories(word: String, categories: Set<PartOfSpeech>) {
        val values = ContentValues().apply { put("pos", categories.joinToString(",") { it.name }) }
        db.update(TABLE_LEARNED, values, "wkey = ?", arrayOf(word.lowercase()))
        noteWrite()
    }
    
    /**
     * D-639: stamps [TABLE_LEARNED]'s `user_edited` provenance flag on [word]'s row. The ONLY writer of
     * this flag is the Learned Words editor's own Save ([de.froehlichmedia.adaptkey.settings.
     * LearnedWordsActivity], which deliberately writes categories and/or the base-form link in one
     * explicit user action) - never the learning pipeline. The flag is what [purgeLearnedCoveredByBundled]
     * keys its exemption on: a stock-covered row the user has deliberately corrected survives the stock
     * purge, everything that merely arrived by typing does not. A plain column update on the existing row
     * (no REPLACE, so nothing else about the entry changes); a no-op when [word] is not currently a
     * learned entry. Never cleared except by the row's own removal ([forget]) - a flag marks "the user
     * touched this once", not a transient state.
     *
     * @param word the learned word to flag (any case)
     */
    fun markLearnedUserEdited(word: String) {
        val values = ContentValues().apply { put("user_edited", 1) }
        db.update(TABLE_LEARNED, values, "wkey = ?", arrayOf(word.lowercase()))
        noteWrite()
    }
    
    override fun learnContext(word: String, previousWord: String?, previousPreviousWord: String?, spelling: SpellingEvidence) {
        // D-327: only the n-gram context, never the unigram. See the interface KDoc.
        addContext(word, previousWord, previousPreviousWord, spelling, listOfNotNull(learnedEntryOf(word)?.word, bundledEntryOf(word)?.word))
    }
    
    private fun addContext(word: String, previousWord: String?, previousPreviousWord: String?, evidence: SpellingEvidence, familiar: List<String>) {
        if (previousWord == null) {
            return
        }
        val now = System.currentTimeMillis()
        val inBigram = bigramSpelling(previousWord, word)
        putBigramInternal(
            TABLE_LEARNED_BIGRAMS, previousWord, word, learnedBigramFrequency(previousWord, word) + 1L,
            lastTouched = now, spelling = inBigram.after(word, evidence, familiar)
        )
        // D-246: S-07 trigram support - personal-only, so only ever written here, never seeded.
        if (previousPreviousWord != null) {
            putTrigramInternal(
                previousPreviousWord, previousWord, word,
                trigramFrequency(previousPreviousWord, previousWord, word) + 1L,
                trigramSpelling(previousPreviousWord, previousWord, word).after(word, evidence, inBigram.word?.let(::listOf) ?: familiar),
                lastTouched = now
            )
        }
    }
    
    private fun bigramSpelling(previousWord: String, word: String): NgramSpelling {
        return spellingIn("$TABLE_LEARNED_BIGRAMS WHERE prevkey = ? AND wkey = ?", previousWord, word)
    }
    
    private fun trigramSpelling(previousPreviousWord: String, previousWord: String, word: String): NgramSpelling {
        return spellingIn("$TABLE_LEARNED_TRIGRAMS WHERE w1key = ? AND w2key = ? AND wkey = ?", previousPreviousWord, previousWord, word)
    }
    
    private fun spellingIn(source: String, vararg words: String): NgramSpelling {
        db.rawQuery("SELECT spelling, rival FROM $source", words.map { it.lowercase() }.toTypedArray()).use { cursor ->
            return if (cursor.moveToFirst()) NgramSpelling(cursor.getString(0), cursor.getString(1)) else NgramSpelling.UNKNOWN
        }
    }
    
    override fun decideSpelling(word: String, previousWord: String) {
        val pair = arrayOf(previousWord.lowercase(), word.lowercase())
        val decided = ContentValues().apply {
            put("spelling", word)
            putNull("rival")
        }
        db.update(TABLE_LEARNED_BIGRAMS, decided, "prevkey = ? AND wkey = ?", pair)
        db.update(TABLE_LEARNED_TRIGRAMS, decided, "w2key = ? AND wkey = ?", pair)
        noteWrite()
    }
    
    /**
     * D-723: follows a casing corrected in the Learned Words editor in all n-grams that hold the old one.
     *
     * @param oldCasing the spelling so far
     * @param newCasing the corrected spelling of the same word
     */
    fun recaseSpellings(oldCasing: String, newCasing: String) {
        val values = ContentValues().apply {
            put("spelling", newCasing)
            putNull("rival")
        }
        for (table in listOf(TABLE_LEARNED_BIGRAMS, TABLE_LEARNED_TRIGRAMS)) {
            db.update(table, values, "wkey = ? AND spelling = ?", arrayOf(oldCasing.lowercase(), oldCasing))
        }
        noteWrite()
    }
    
    override fun unlearn(word: String, previousWord: String?, previousPreviousWord: String?) {
        val existing = learnedEntryOf(word)
        if (existing != null) {
            val frequency = existing.frequency - 1L
            if (frequency <= 0L) {
                db.delete(TABLE_LEARNED, "wkey = ?", arrayOf(word.lowercase()))
                noteWrite()
            } else {
                putWordInternal(
                    TABLE_LEARNED, existing.word, frequency, existing.partsOfSpeech,
                    lastTouched = System.currentTimeMillis(), lemma = existing.lemma,
                    // D-639: same wholesale-row rewrite as learn()'s reinforcement - carry the flag.
                    userEdited = learnedUserEdited(word)
                )
            }
        }
        unlearnContext(word, previousWord, previousPreviousWord)
    }
    
    override fun unlearnContext(word: String, previousWord: String?, previousPreviousWord: String?) {
        if (previousWord != null) {
            val count = learnedBigramFrequency(previousWord, word) - 1L
            if (count <= 0L) {
                db.delete(TABLE_LEARNED_BIGRAMS, "prevkey = ? AND wkey = ?", arrayOf(previousWord.lowercase(), word.lowercase()))
                noteWrite()
            } else {
                putBigramInternal(
                    TABLE_LEARNED_BIGRAMS, previousWord, word, count,
                    lastTouched = System.currentTimeMillis(), spelling = bigramSpelling(previousWord, word).without(word)
                )
            }
            if (previousPreviousWord != null) {
                val trigramCount = trigramFrequency(previousPreviousWord, previousWord, word) - 1L
                if (trigramCount <= 0L) {
                    db.delete(
                        TABLE_LEARNED_TRIGRAMS, "w1key = ? AND w2key = ? AND wkey = ?",
                        arrayOf(previousPreviousWord.lowercase(), previousWord.lowercase(), word.lowercase())
                    )
                    noteWrite()
                } else {
                    putTrigramInternal(
                        previousPreviousWord, previousWord, word, trigramCount,
                        trigramSpelling(previousPreviousWord, previousWord, word).without(word),
                        lastTouched = System.currentTimeMillis()
                    )
                }
            }
        }
    }
    
    override fun forget(word: String) {
        db.delete(TABLE_LEARNED, "wkey = ?", arrayOf(word.lowercase()))
        noteWrite()
    }
    
    override fun isBundledWord(word: String): Boolean {
        return cachedRows(word).bundled != null
    }
    
    override fun bundledCasingOf(word: String): String? {
        return cachedRows(word).bundled?.word
    }
    
    /**
     * D-639: the bundled dictionary's own category tags for [word]'s exact stock entry, or null when the
     * word has no bundled entry at all. The Learned Words editor compares this against a row's own learned
     * tags to decide its stock-override marker and note - the merged [partsOfSpeech] read cannot serve
     * that, it folds both sources together. Cache-backed like [bundledCasingOf] (both ride the same
     * cachedRows point lookup).
     *
     * @param word the word to look up (any case)
     * @return the stock entry's own tags (possibly empty - a stock row with no tags), or null when not bundled
     */
    fun bundledPartsOfSpeechOf(word: String): Set<PartOfSpeech>? {
        return cachedRows(word).bundled?.partsOfSpeech
    }
    
    override fun learnedCasingOf(word: String): String? {
        return cachedRows(word).learned?.word
    }
    
    override fun learnedFrequencyOf(word: String): LearnedFrequency? {
        val rows = cachedRows(word)
        val learned = rows.learned ?: return null
        return LearnedFrequency(learned.frequency, rows.learnedLastTouched)
    }
    
    /**
     * D-292: updates an already-learned word's own stored casing, keeping its frequency and part-of-speech
     * tags exactly as they were - the Learned Words editor's own "fix only the casing" action. A no-op when
     * [word] is not currently a learned entry at all. The caller is responsible for ensuring [newCasing] is
     * case-insensitively identical to [word] before calling - this method itself does not re-check that,
     * matching every other store method's "caller enforces intent" contract; since both share the same
     * lower-cased key, the underlying row is updated in place rather than creating a second entry.
     * 
     * @param word the learned word to re-case (any case)
     * @param newCasing the corrected spelling to store instead
     */
    fun recaseLearnedWord(word: String, newCasing: String) {
        val existing = learnedEntryOf(word) ?: return
        putWordInternal(
            TABLE_LEARNED, newCasing, existing.frequency, existing.partsOfSpeech,
            lastTouched = System.currentTimeMillis(), lemma = existing.lemma,
            // D-639: same wholesale-row rewrite as learn()'s reinforcement - carry the flag.
            userEdited = learnedUserEdited(word)
        )
    }
    
    override fun learnedWords(): List<WordEntry> {
        val result = ArrayList<WordEntry>()
        // D-641 M3: the lemma link travels with the export - the families were backup-blind before
        // (the codec's section carried word/frequency/pos only), which is exactly the export gap the
        // finale's M3 closes. The column has existed since D-412; the optional-key decode (D-606
        // precedent) keeps older backups' imports lemma-free as before.
        db.rawQuery("SELECT word, freq, pos, lemma FROM $TABLE_LEARNED ORDER BY freq DESC, word ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2)), cursor.getString(3)))
            }
        }
        return result
    }
    
    /**
     * D-388: [learnedWords] plus each entry's own `last_touched` stamp, originally built only for
     * [de.froehlichmedia.adaptkey.settings.LearnedWordsActivity]'s own sortable view. Not added onto
     * [WordEntry] itself, which is shared far too widely across the suggestion/correction engine to carry a
     * field only a couple of callers care about. Unordered - the caller decides the actual display/
     * processing order (alphabetical, by recency, or by family for [LearnedWordExpirySweep]).
     *
     * D-404: also carries each entry's own category ([PartOfSpeech] tags, possibly empty/"unbekannt") and
     * base-form link - the editor's own asterisk marker (empty category) and list consolidation (an entry
     * with a non-null [LearnedWordEntry.lemma] is a family member of another row, not shown as its own
     * top-level entry) both read directly off this. D-389-followup: [LearnedWordExpirySweep] uses the same
     * [LearnedWordEntry.lemma] link to keep a whole word family's expiry decided together.
     *
     * @return every learned entry with its own last-touched timestamp (epoch millis)
     */
    override fun learnedWordsWithTimestamp(): List<LearnedWordEntry> {
        val result = ArrayList<LearnedWordEntry>()
        db.rawQuery("SELECT word, freq, last_touched, pos, lemma FROM $TABLE_LEARNED", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    LearnedWordEntry(
                        cursor.getString(0), cursor.getLong(1), cursor.getLong(2),
                        parsePos(cursor.getString(3)), cursor.getString(4)
                    )
                )
            }
        }
        return result
    }
    
    
    /**
     * B-03/D-289: every learned hyphen-joined compound (e.g. "Trogata-Team") whose key starts with [prefix] -
     * the store side of the proactive compound-completion chip. A compound only ever exists in
     * [TABLE_LEARNED] once it has actually been promoted past [de.froehlichmedia.adaptkey.AdaptKeyService]'s
     * own compound threshold ([learn] is only ever called on promotion, never while merely pending), so no
     * separate "is this actually promoted" filter is needed here - the row's mere presence already means it
     * is.
     * 
     * @param prefix the current composing token (any case)
     * @param limit the maximum number of rows to return
     * @return matching compound entries, ordered by descending frequency
     */
    override fun learnedHyphenCompoundsByPrefix(prefix: String, limit: Int): List<WordEntry> {
        val result = ArrayList<WordEntry>()
        db.rawQuery(
            "SELECT word, freq, pos FROM $TABLE_LEARNED WHERE wkey LIKE ? AND wkey LIKE '%-%' ORDER BY freq DESC LIMIT ?",
            arrayOf(prefix.lowercase() + "%", limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2))))
            }
        }
        return result
    }
    
    /**
     * D-278: every learned bigram row, for the backup/export feature (§21). Keys are already lower-cased,
     * exactly as [nextWords] itself reads them; the user's casing is in [DictionaryAssetParser.Bigram.spelling] (D-723).
     * 
     * @return every row of [TABLE_LEARNED_BIGRAMS], in no particular order
     */
    fun learnedBigramEntries(): List<DictionaryAssetParser.Bigram> {
        val result = ArrayList<DictionaryAssetParser.Bigram>()
        db.rawQuery("SELECT prevkey, wkey, count, spelling FROM $TABLE_LEARNED_BIGRAMS", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(DictionaryAssetParser.Bigram(cursor.getString(0), cursor.getString(1), cursor.getLong(2), cursor.getString(3)))
            }
        }
        return result
    }
    
    /**
     * D-278: every learned trigram row (S-07), for the backup/export feature (§21).
     * 
     * @return every row of [TABLE_LEARNED_TRIGRAMS], in no particular order
     */
    fun learnedTrigramEntries(): List<TrigramEntry> {
        val result = ArrayList<TrigramEntry>()
        db.rawQuery("SELECT w1key, w2key, wkey, count, spelling FROM $TABLE_LEARNED_TRIGRAMS", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(TrigramEntry(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3), cursor.getString(4)))
            }
        }
        return result
    }
    
    /**
     * D-278: every [BlacklistCategory.USER] blacklist entry, for the backup/export feature (§21) - a bundled
     * category is deliberately excluded, since [de.froehlichmedia.adaptkey.AdaptKeyService] already reseeds
     * it idempotently on every service start (see [BlacklistCategory.BUNDLED]'s own KDoc), so it would only
     * bloat the exported file with data the target device already has. D-488: each entry travels with its
     * own provenance, so a backup round-trip preserves when/how it came to be.
     *
     * @return every user-added blacklist entry with its provenance, ordered alphabetically
     */
    fun userBlacklistEntries(): List<BlacklistEntry> {
        val result = ArrayList<BlacklistEntry>()
        db.rawQuery(
            "SELECT wkey, category, origin, added_at FROM $TABLE_BLACKLIST WHERE category = ? ORDER BY wkey ASC",
            arrayOf(BlacklistCategory.USER.name)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(blacklistEntryFromCursor(cursor))
            }
        }
        return result
    }
    
    /**
     * D-606: every casing-scoped rejection, for the backup/export feature (§21) - a rejected
     * "Fröhlich" must survive a device switch exactly like any other personal exclusion, or the
     * rejected surface silently becomes promotable again on the target device. Every row is
     * user-created by construction (the chip is the only writer), so no category filter is needed.
     *
     * @return every casing-scoped entry with its provenance, ordered alphabetically
     */
    fun userCasingBlacklistEntries(): List<BlacklistEntry> {
        val result = ArrayList<BlacklistEntry>()
        db.rawQuery("SELECT surface, origin, added_at FROM $TABLE_BLACKLIST_CASING ORDER BY surface ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    BlacklistEntry(
                        word = cursor.getString(0),
                        category = BlacklistCategory.USER,
                        origin = runCatching { BlacklistOrigin.valueOf(cursor.getString(1)) }.getOrDefault(BlacklistOrigin.UNKNOWN),
                        addedAtMillis = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    )
                )
            }
        }
        return result
    }
    
    /**
     * D-278: every provisional-pending-blacklist mark (G-04/W-01), for the backup/export feature (§21).
     * 
     * @return every row of [TABLE_PENDING_BLACKLIST], in no particular order
     */
    fun pendingBlacklistEntries(): List<PendingBlacklistEntry> {
        val result = ArrayList<PendingBlacklistEntry>()
        db.rawQuery("SELECT wkey, ts FROM $TABLE_PENDING_BLACKLIST", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(PendingBlacklistEntry(cursor.getString(0), cursor.getLong(1)))
            }
        }
        return result
    }
    
    /**
     * D-278: additive merge of one imported learned-word row (backup/export, §21) - adds [frequencyDelta] to
     * whatever this store already holds for [word] (0 if not yet known), the same resolution [learn] itself
     * uses, rather than overwriting outright. This is what lets two devices' independently-learned counts
     * combine on import instead of one clobbering the other.
     * 
     * @param word the word exactly as exported (canonical case)
     * @param frequencyDelta the exported frequency to add
     * @param partsOfSpeech the exported tags, merged into whatever this store already has (D-404: possibly
     *        non-empty since [learn]'s own categoryHint can set one - kept for fidelity with the exported row)
     */
    fun restoreLearnedWord(word: String, frequencyDelta: Long, partsOfSpeech: Set<PartOfSpeech>, lemma: String? = null) {
        val existing = learnedEntryOf(word)
        val canonical = existing?.word ?: word
        val frequency = (existing?.frequency ?: 0L) + frequencyDelta
        val mergedPos = (existing?.partsOfSpeech ?: emptySet()) + partsOfSpeech
        // D-641 M3: the lemma link travels with the row. A locally existing link is never overwritten -
        // the same caution as with manual editor corrections: the local link may
        // be the user's own "Grundform" dropdown decision, the imported one only fills the empty.
        putWordInternal(
            TABLE_LEARNED, canonical, frequency, mergedPos,
            lastTouched = System.currentTimeMillis(), lemma = existing?.lemma ?: lemma
        )
    }
    
    /**
     * D-278: additive merge of one imported learned-bigram row (backup/export, §21), mirroring
     * [restoreLearnedWord]'s own delta-merge resolution.
     * 
     * @param previousWord the bigram's context word, exactly as exported
     * @param word the predicted word, exactly as exported
     * @param countDelta the exported count to add
     * @param spelling D-723: the exported spelling, or null; one this store already has stays
     */
    fun restoreLearnedBigram(previousWord: String, word: String, countDelta: Long, spelling: String? = null) {
        val count = learnedBigramFrequency(previousWord, word) + countDelta
        val existing = bigramSpelling(previousWord, word)
        putBigramInternal(
            TABLE_LEARNED_BIGRAMS, previousWord, word, count,
            lastTouched = System.currentTimeMillis(), spelling = if (existing.word == null) NgramSpelling(spelling) else existing
        )
    }
    
    /**
     * D-278: additive merge of one imported learned-trigram row (S-07, backup/export §21), mirroring
     * [restoreLearnedWord]'s own delta-merge resolution.
     * 
     * @param previousPreviousWord the trigram's own first context word, exactly as exported
     * @param previousWord the trigram's own second context word, exactly as exported
     * @param word the predicted word, exactly as exported
     * @param countDelta the exported count to add
     * @param spelling D-723: the exported spelling, or null; one this store already has stays
     */
    fun restoreLearnedTrigram(previousPreviousWord: String, previousWord: String, word: String, countDelta: Long, spelling: String? = null) {
        val count = trigramFrequency(previousPreviousWord, previousWord, word) + countDelta
        val existing = trigramSpelling(previousPreviousWord, previousWord, word)
        putTrigramInternal(
            previousPreviousWord, previousWord, word, count,
            if (existing.word == null) NgramSpelling(spelling) else existing, lastTouched = System.currentTimeMillis()
        )
    }
    
    override fun markPendingBlacklist(word: String, timestampMillis: Long) {
        val values = ContentValues().apply {
            put("wkey", word.lowercase())
            put("ts", timestampMillis)
        }
        db.insertWithOnConflict(TABLE_PENDING_BLACKLIST, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    override fun pendingBlacklistedSince(word: String): Long? {
        db.rawQuery("SELECT ts FROM $TABLE_PENDING_BLACKLIST WHERE wkey = ?", arrayOf(word.lowercase())).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    }
    
    override fun clearPendingBlacklist(word: String) {
        db.delete(TABLE_PENDING_BLACKLIST, "wkey = ?", arrayOf(word.lowercase()))
    }
    
    override fun unigramsByPrefix(prefix: String, limit: Int): List<WordEntry> {
        val merged = LinkedHashMap<String, WordEntry>()
        queryByPrefix(TABLE_WORDS, prefix, limit).forEach { merged[it.word.lowercase()] = it }
        queryByPrefix(TABLE_LEARNED, prefix, limit).forEach { entry ->
            val key = entry.word.lowercase()
            val existing = merged[key]
            // D-264: the learned entry's own casing wins over a bundled one when both exist for the same
            // key (see learn()'s own note) - e.g. a preferred all-caps acronym spelling must be what the
            // suggestion bar actually offers, not a differently-cased bundled entry. D-412: lemma is
            // bundled-only, so the bundled entry's own value (if any) is kept rather than lost to the
            // learned entry's always-null one.
            merged[key] = if (existing != null) {
                entry.copy(frequency = existing.frequency + entry.frequency, lemma = existing.lemma)
            } else {
                entry
            }
        }
        return merged.values.sortedByDescending { it.frequency }.take(limit)
    }
    
    override fun wordsBetween(first: Set<Char>, last: Set<Char>): List<WordEntry> {
        val merged = HashMap<String, WordEntry>()
        for (table in listOf(TABLE_WORDS, TABLE_LEARNED)) {
            for (start in first) {
                db.rawQuery(
                    "SELECT word, freq, pos FROM $table WHERE wkey >= ? AND wkey < ? AND substr(wkey, -1) IN (${last.joinToString(",") { "?" }})",
                    arrayOf(start.toString(), start + PREFIX_RANGE_END) + last.map { it.toString() }
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val entry = WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2)))
                        // As in [unigramsByPrefix]: the learned spelling wins, the frequencies add up.
                        merged.merge(entry.word.lowercase(), entry) { bundled, learned -> learned.copy(frequency = bundled.frequency + learned.frequency) }
                    }
                }
            }
        }
        return merged.values.toList()
    }
    
    private fun queryByPrefix(table: String, prefix: String, limit: Int): List<WordEntry> {
        val hasLemma = table == TABLE_WORDS
        val columns = if (hasLemma) "word, freq, pos, lemma" else "word, freq, pos"
        val result = ArrayList<WordEntry>()
        // D-465: a half-open range, not `wkey LIKE 'prefix%'`. SQLite's LIKE is case-insensitive by default
        // while this table's own PRIMARY KEY index on wkey uses BINARY collation, so the well-known LIKE
        // index optimisation does not apply and the planner fell back to `SCAN <table>` - a full scan of the
        // whole lexicon (188,244 rows for German) on *every* call, confirmed via EXPLAIN QUERY PLAN, not
        // inferred. That is per keystroke, and D-328/D-453's own escalation issues up to two dozen of these
        // per pass. Measured against the real German dictionary with the identical schema and query: every
        // prefix cost the same ~12 ms regardless of how many rows it actually matched ("denk", 71 matches,
        // as expensive as "be", 6,002), against 0.04-1.9 ms for the range form - 5.6x to 1045x, and the
        // planner switches to `SEARCH <table> USING INDEX (wkey>? AND wkey<?)`.
        //
        // Equivalent by construction rather than by coincidence: wkey is always written as word.lowercase()
        // (see putWordInternal), so a BINARY range over lower-cased keys selects exactly what a
        // case-insensitive LIKE prefix did. Result equality was verified for every tested prefix before
        // this replaced the LIKE, not assumed.
        //
        // The upper bound appends U+FFFF, deliberately the simple form (explicit user decision - "halten wir
        // es einfach"). Exact for every key inside the BMP; a key whose very next character after the prefix
        // sits *above* the BMP (an emoji, UTF-8 F0...) would sort past this bound and be missed. Dictionary
        // keys are words, so this is theoretical - the alternative, incrementing the last code point, only
        // buys that case at the cost of real surrogate/edge handling.
        db.rawQuery(
            "SELECT $columns FROM $table WHERE wkey >= ? AND wkey < ? ORDER BY freq DESC LIMIT ?",
            arrayOf(prefix.lowercase(), prefix.lowercase() + PREFIX_RANGE_END, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val lemma = if (hasLemma) cursor.getString(3) else null
                result.add(WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2)), lemma))
            }
        }
        return result
    }
    
    override fun bigramFrequency(previousWord: String, word: String): Long {
        return bundledBigramFrequency(previousWord, word) + learnedBigramFrequency(previousWord, word)
    }
    
    override fun bundledBigramFrequency(previousWord: String, word: String): Long {
        return bigramFrequencyIn(TABLE_BIGRAMS, previousWord, word)
    }

    override fun learnedBigramFrequency(previousWord: String, word: String): Long {
        return bigramFrequencyIn(TABLE_LEARNED_BIGRAMS, previousWord, word)
    }
    
    override fun learnedBigramWithTimestamp(previousWord: String, word: String): LearnedNgram? {
        db.rawQuery(
            "SELECT count, last_touched, spelling FROM $TABLE_LEARNED_BIGRAMS WHERE prevkey = ? AND wkey = ?",
            arrayOf(previousWord.lowercase(), word.lowercase())
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            return LearnedNgram(cursor.getLong(0), cursor.getLong(1), cursor.getString(2))
        }
    }
    
    private fun bigramFrequencyIn(table: String, previousWord: String, word: String): Long {
        // A compiled statement instead of rawQuery: no cursor/window per lookup. COALESCE keeps the
        // "no row" case a plain 0 instead of a SQLiteDoneException.
        val database = db
        synchronized(bigramStatements) {
            if (statementDatabase !== database) {
                closeStatements()
                statementDatabase = database
            }
            val statement = bigramStatements.getOrPut(table) {
                database.compileStatement("SELECT COALESCE((SELECT count FROM $table WHERE prevkey = ? AND wkey = ?), 0)")
            }
            statement.bindString(1, previousWord.lowercase())
            statement.bindString(2, word.lowercase())
            return statement.simpleQueryForLong()
        }
    }
    
    // Caller holds bigramStatements.
    private fun closeStatements() {
        bigramStatements.values.forEach { runCatching { it.close() } }
        bigramStatements.clear()
        statementDatabase = null
    }
    
    override fun close() {
        synchronized(bigramStatements) {
            closeStatements()
        }
        super.close()
    }
    
    /** D-603-followup: the guaranteed bundled remainder in [nextWords]' learned-priority cut. */
    private val MIN_BUNDLED_NEXTWORD_SLOTS = 4

    override fun nextWords(previousWord: String, limit: Int): List<String> {
        if (previousWord.isEmpty() || limit <= 0) {
            return emptyList()
        }
        val key = previousWord.lowercase()
        // D-438: every learned continuation is always included below, never competing against the bundled
        // table's own top candidates for [limit]'s own cut - a habitual personal continuation (e.g. "vielen"
        // -> "dank") must never be silently excluded from the candidate pool just because [previousWord] also
        // has many high-frequency bundled (Wikipedia-derived) continuations, since the caller's own D-365
        // rescaling can only ever help a candidate that actually reaches it. Mirrors D-209's own "the word's
        // own bucket is uncapped" precedent for prefix-candidate selection.
        val counts = LinkedHashMap<String, Long>()
        val learnedWords = HashSet<String>()
        db.rawQuery("SELECT wkey, count FROM $TABLE_LEARNED_BIGRAMS WHERE prevkey = ?", arrayOf(key)).use { cursor ->
            while (cursor.moveToNext()) {
                val wkey = cursor.getString(0)
                counts[wkey] = cursor.getLong(1)
                learnedWords.add(wkey)
            }
        }
        db.rawQuery(
            "SELECT wkey, count FROM $TABLE_BIGRAMS WHERE prevkey = ? ORDER BY count DESC LIMIT ?",
            arrayOf(key, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val wkey = cursor.getString(0)
                counts[wkey] = (counts[wkey] ?: 0L) + cursor.getLong(1)
            }
        }
        val (kept, rest) = counts.entries.partition { it.key in learnedWords }
        // D-603-followup (user call 2026-11-29, "da ist etwas im Argen"): D-438's kept-priority had no
        // ceiling - on a mature device (>= [limit] learned continuations after a frequent word like
        // "wie") topRest shrinks to zero and the bundled rows - the curated chat-context ladder, pack
        // 58's wie->geht's - can structurally never reach the window again, even though
        // [rankingBigramFrequency] would rank them far above the learned shares. Once the learned set
        // actually fills the window, a guaranteed bundled remainder (only the long learned tail yields,
        // a habitual personal continuation still holds its slot) un-starves the curated rows; the
        // provider's own score (`rankingBigramFrequency`, both contributions in one comparable space)
        // does the final ordering. Below the window size the cut stays exactly D-438.
        val topRest = if (kept.size >= limit) {
            rest.sortedByDescending { it.value }.take(minOf(MIN_BUNDLED_NEXTWORD_SLOTS, limit))
        } else {
            rest.sortedByDescending { it.value }.take(limit - kept.size)
        }
        return (kept + topRest)
            .sortedByDescending { it.value }
            .map { (wkey, _) -> canonicalWordFor(wkey) }
    }
    
    override fun trigramFrequency(previousPreviousWord: String, previousWord: String, word: String): Long {
        db.rawQuery(
            "SELECT count FROM $TABLE_LEARNED_TRIGRAMS WHERE w1key = ? AND w2key = ? AND wkey = ?",
            arrayOf(previousPreviousWord.lowercase(), previousWord.lowercase(), word.lowercase())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }
    
    override fun trigramWithTimestamp(previousPreviousWord: String, previousWord: String, word: String): LearnedNgram? {
        db.rawQuery(
            "SELECT count, last_touched, spelling FROM $TABLE_LEARNED_TRIGRAMS WHERE w1key = ? AND w2key = ? AND wkey = ?",
            arrayOf(previousPreviousWord.lowercase(), previousWord.lowercase(), word.lowercase())
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            return LearnedNgram(cursor.getLong(0), cursor.getLong(1), cursor.getString(2))
        }
    }
    
    override fun nextWordsTrigram(previousPreviousWord: String, previousWord: String, limit: Int): List<String> {
        if (previousPreviousWord.isEmpty() || previousWord.isEmpty() || limit <= 0) {
            return emptyList()
        }
        val result = ArrayList<String>()
        db.rawQuery(
            "SELECT wkey FROM $TABLE_LEARNED_TRIGRAMS WHERE w1key = ? AND w2key = ? ORDER BY count DESC LIMIT ?",
            arrayOf(previousPreviousWord.lowercase(), previousWord.lowercase(), limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(canonicalWordFor(cursor.getString(0)))
            }
        }
        return result
    }
    
    override fun learnedFollowers(previousPreviousWord: String?, previousWord: String, limit: Int): List<String> {
        val result = ArrayList<String>()
        val cursor = if (previousPreviousWord == null) {
            db.rawQuery(
                "SELECT wkey FROM $TABLE_LEARNED_BIGRAMS WHERE prevkey = ? ORDER BY count DESC LIMIT ?",
                arrayOf(previousWord.lowercase(), limit.toString())
            )
        } else {
            db.rawQuery(
                "SELECT wkey FROM $TABLE_LEARNED_TRIGRAMS WHERE w1key = ? AND w2key = ? ORDER BY count DESC LIMIT ?",
                arrayOf(previousPreviousWord.lowercase(), previousWord.lowercase(), limit.toString())
            )
        }
        cursor.use {
            while (it.moveToNext()) {
                result.add(canonicalWordFor(it.getString(0)))
            }
        }
        return result
    }
    
    private fun canonicalWordFor(wkey: String): String {
        val rows = cachedRows(wkey)
        return rows.learned?.word ?: rows.bundled?.word ?: wkey
    }
    
    override fun frequencyOf(word: String): Long {
        return entryOf(word)?.frequency ?: 0L
    }
    
    override fun isKnownWord(word: String): Boolean {
        return entryOf(word) != null
    }
    
    override fun partsOfSpeech(word: String): Set<PartOfSpeech> {
        return entryOf(word)?.partsOfSpeech ?: emptySet()
    }
    
    override fun allKnownWords(): List<String> {
        val result = LinkedHashSet<String>()
        db.rawQuery("SELECT word FROM $TABLE_WORDS", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        db.rawQuery("SELECT word FROM $TABLE_LEARNED", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        return result.toList()
    }
    
    /**
     * Bounded candidate set for the single-edit autocorrect: words whose lower-cased key starts with the
     * token's first character (an edit-distance-1 match keeps the first character, save the rare first-char
     * typo) and whose length is within one of the token's. The `wkey` primary-key index makes the
     * first-character range scan fast, so this replaces the whole-lexicon scan that made per-keystroke
     * autocorrect unusable with the real ~120k-word dictionaries.
     */
    override fun correctionCandidates(token: String): List<String> {
        val key = token.lowercase()
        if (key.isEmpty()) {
            return emptyList()
        }
        return correctionCandidates(token, setOf(key[0]))
    }
    
    override fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> {
        // D-65 / D-63: order each bucket by descending frequency before the LIMIT cut. Without it the rows
        // come back in wkey order, and German umlaut letters (ö = U+00F6 etc.) sort after all of a-z, so a
        // common umlaut word like "können" fell past the LIMIT while a rare same-shape word ("kannen") stayed
        // - and "konnen" mis-corrected to "kannen". Frequency order keeps the umlaut words reachable.
        // D-609: the neighbour buckets additionally never drop below FIRST_CHAR_NEIGHBOUR_MIN_LIMIT - the
        // pure share formula (2000 / 9 buckets = 222 for "ofeffer") left the user's own reported candidate
        // "pfeffer" (157) at rank 217 of its p-bucket, five seats from starvation, so one further frequent
        // word or one more searched bucket would have silently removed the candidate before the confidence
        // gate ever saw it (the same shape as D-209's "Kita" starvation, reached from the neighbour side).
        // Worst case is 9 buckets x 300 = 2700 candidates vs the previous ~2000 - bounded, and confirmed
        // against the D-217/D-220 bestCorrectionMs timing on device.
        val perBucketLimit = maxOf(FIRST_CHAR_NEIGHBOUR_MIN_LIMIT, CANDIDATE_LIMIT / firstChars.size)
        // D-209: the token's own first-character bucket is never capped, unlike the keyboard-neighbour
        // buckets (reached only for a first-key typo, a much rarer case) - see correctionCandidatesInternal's
        // own KDoc for the reasoning and the real repro ("Kita", frequency 17, crowded out by 389 more
        // frequent same-letter/same-length-window words before ever reaching the edit-distance comparison).
        return correctionCandidatesInternal(token, firstChars, perBucketLimit, uncappedChars = setOfNotNull(token.lowercase().firstOrNull()))
    }
    
    /**
     * D-197: [correctionCandidates]' identical bucket search, but with two buckets left uncapped instead of
     * one - see [DictionaryStore.diacriticCandidates]'s own KDoc for why a frequency-truncated search
     * silently starved out a rare but correctly-spelled diacritic candidate (e.g. "Grüße", frequency 18,
     * behind hundreds of more common same-bucket words) before diacritic restoration ever got to compare it
     * against the token.
     * 
     * D-221: [correctionCandidatesInternal]'s own KDoc explains why the token's own literal first-character
     * bucket stays uncapped, exactly as for [correctionCandidates]. The *umlaut-variant* bucket (ä/ö/ü for a
     * token starting with a/o/u) is uncapped here too, though, unlike for [correctionCandidates] - that
     * variant bucket is not a rare edge case for diacritic restoration the way a keyboard-neighbour typo is:
     * it is the *expected*, ordinary path, since a user typing the ASCII-folded form of an umlaut word (e.g.
     * "uber" for "über") has their token classified under the plain letter while the real word lives under
     * its own umlaut. Capping that bucket would silently reintroduce the exact "Grüße" bug this function
     * exists to prevent, just reached via the umlaut-variant path instead of the primary-bucket path. The
     * ordinary keyboard-neighbour buckets stay capped, same as [correctionCandidates] - the double
     * coincidence of a first-key typo *and* that word also needing umlaut restoration is rarer still than a
     * first-key typo alone.
     */
    override fun diacriticCandidates(token: String, firstChars: Set<Char>): List<String> {
        val key = token.lowercase()
        val ownChar = key.firstOrNull()
        // Mirrors DictionarySuggestionProvider.candidateFirstChars()'s own a/o/u -> ä/ö/ü mapping - kept
        // local rather than shared, since threading it through the DictionaryStore interface for three fixed
        // character pairs would be a larger change than the mapping itself.
        val umlautVariant = when (ownChar) {
            'a' -> 'ä'
            'o' -> 'ö'
            'u' -> 'ü'
            else -> null
        }
        val perBucketLimit = maxOf(1, CANDIDATE_LIMIT / firstChars.size)
        return correctionCandidatesInternal(token, firstChars, perBucketLimit, uncappedChars = setOfNotNull(ownChar, umlautVariant))
    }
    
    /**
     * D-209 / D-221: every char in [uncappedChars] is searched without [perBucketLimit] at all - reserved
     * for the bucket(s) where silently dropping a rare-but-correct candidate would be most costly (see
     * [correctionCandidates]'s and [diacriticCandidates]'s own call sites for which chars each passes and
     * why). Deliberately scoped to only those buckets, not every searched first-char - uncapping every
     * keyboard-neighbour bucket too would reopen the exact per-keystroke cost concern D-160/D-208 already
     * address, for candidates that only ever matter for a first-key typo, a rarer case than an ordinary
     * same-letter one.
     */
    private fun correctionCandidatesInternal(
        token: String,
        firstChars: Set<Char>,
        perBucketLimit: Int,
        uncappedChars: Set<Char> = emptySet()
    ): List<String> {
        val key = token.lowercase()
        if (key.isEmpty() || firstChars.isEmpty()) {
            return emptyList()
        }
        // The length bounds and LIMIT are inlined as integers: bound as text they would sort below any
        // integer length() and the BETWEEN would never match. They are derived ints, so this is injection-safe.
        val minLen = key.length - 1
        val maxLen = key.length + 1
        // D-38: search each candidate first-character bucket (the token's own char plus its keyboard
        // neighbours / umlaut variant), so a first-key typo or a missing initial umlaut can still be found.
        // Each bucket is an indexed first-char range scan, so the total stays bounded and cheap.
        // D-177: also searched against the (small) learned table, deduplicated by exact canonical form - a
        // word reinforced in both tables shares the same canonical case (learn() resolves it from whichever
        // already exists), so a plain set is enough; frequencyOf() further downstream already merges both
        // sources' frequency for ranking regardless of which bucket a given candidate came from here.
        val result = LinkedHashSet<String>()
        for (firstChar in firstChars) {
            val codePoint = firstChar.code
            val lower = String(Character.toChars(codePoint))
            val upper = String(Character.toChars(codePoint + 1))
            val limit = if (firstChar in uncappedChars) Int.MAX_VALUE else perBucketLimit
            result.addAll(bucketQuery(TABLE_WORDS, lower, upper, minLen, maxLen, limit))
            result.addAll(bucketQuery(TABLE_LEARNED, lower, upper, minLen, maxLen, limit))
        }
        return result.toList()
    }
    
    private fun bucketQuery(table: String, lower: String, upper: String, minLen: Int, maxLen: Int, limit: Int): List<String> {
        val result = ArrayList<String>()
        db.rawQuery(
            "SELECT word FROM $table WHERE wkey >= ? AND wkey < ? AND length(wkey) BETWEEN $minLen AND $maxLen ORDER BY freq DESC LIMIT $limit",
            arrayOf(lower, upper)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        return result
    }
    
    override fun blacklist(word: String, category: BlacklistCategory, origin: BlacklistOrigin, addedAtMillis: Long) {
        val key = word.lowercase()
        // D-606 Nebenbefund (documented, deliberately NOT fixed in the D-606 round): this fold is the
        // one place where a rejection aimed at ONE casing silently hits BOTH. Every G-04/W-03/escalation
        // write routes through here, so today a user dragging the capitalized "Fröhlich" into the trash
        // (or forbidding it via the W-03 chip's deep zone) writes wkey "fröhlich" and thereby condemns
        // the bundled stock adjective "fröhlich" too - exactly the "a normal word is on the blacklist"
        // symptom class D-253/D-254 fought, just reached through the casing rather than the word.
        // D-606's own TABLE_BLACKLIST_CASING is the exact-match template for healing this: a future
        // round can either route casing-sensitive rejections there or teach this table a surface
        // column, but that changes the semantics of every existing row and all folded lookups at once
        // and was explicitly out of D-606's scope.
        // The DB write and the in-memory update happen under one lock, so concurrent writes on this
        // instance apply to the set in the same order as to the table.
        synchronized(blacklistLock) {
            if (blacklistEntryFromDb(key) != null) {
                // D-488: an existing row keeps its original provenance - only the category updates (see the
                // interface's own contract). The old INSERT OR REPLACE would have silently reset when/how the
                // row came to be on every idempotent D-278 reseed and on every repeat gesture.
                db.execSQL(
                    "UPDATE $TABLE_BLACKLIST SET category = ? WHERE wkey = ?",
                    arrayOf(category.name, key)
                )
            } else {
                val values = ContentValues().apply {
                    put("wkey", key)
                    put("category", category.name)
                    put("origin", origin.name)
                    put("added_at", addedAtMillis)
                }
                db.insertWithOnConflict(TABLE_BLACKLIST, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            noteBlacklistWrite(key, present = true)
        }
    }
    
    override fun unblacklist(word: String) {
        val key = word.lowercase()
        synchronized(blacklistLock) {
            db.delete(TABLE_BLACKLIST, "wkey = ?", arrayOf(key))
            noteBlacklistWrite(key, present = false)
        }
    }
    
    override fun isBlacklisted(word: String): Boolean {
        return blacklistKeys().contains(word.lowercase())
    }
    
    /**
     * Reloads the blacklist set if another instance wrote the table since it was loaded. Call off the
     * main thread (e.g. when the input view starts) so the per-key lookups find a fresh set.
     */
    override fun warmCaches() {
        blacklistKeys()
    }
    
    /** The blacklisted keys, reloaded only when some instance wrote the table since the last load. */
    private fun blacklistKeys(): Set<String> {
        val current = blacklistSnapshot
        if (current != null && current.generation == counters.blacklist.get()) {
            return current.keys
        }
        synchronized(blacklistLock) {
            val generation = counters.blacklist.get()
            blacklistSnapshot?.takeIf { it.generation == generation }?.let { return it.keys }
            val keys = HashSet<String>()
            db.rawQuery("SELECT wkey FROM $TABLE_BLACKLIST", null).use { cursor ->
                while (cursor.moveToNext()) {
                    keys.add(cursor.getString(0))
                }
            }
            blacklistSnapshot = BlacklistSnapshot(generation, keys)
            return keys
        }
    }
    
    /**
     * Called under [blacklistLock] after a committed blacklist write: applies it to this instance's set
     * in place when no other write slipped in since the set was loaded, otherwise leaves it to reload.
     */
    private fun noteBlacklistWrite(key: String, present: Boolean) {
        noteWrite()
        val before = blacklistSnapshot
        val generation = counters.blacklist.incrementAndGet()
        if (before != null && before.generation == generation - 1) {
            val keys = HashSet(before.keys)
            if (present) keys.add(key) else keys.remove(key)
            blacklistSnapshot = BlacklistSnapshot(generation, keys)
        }
    }
    
    private fun noteWrite() {
        counters.writes.incrementAndGet()
    }
    
    override fun writeGeneration(): Long = counters.writes.get()
    
    // SQLiteDatabase serialises connections itself; the caches here are synchronized or immutable.
    override val isThreadSafe: Boolean
        get() = true
    
    /**
     * Non-exclusive, so WAL readers on other threads keep reading the last committed state meanwhile.
     * The writes inside bump the generation before the commit is visible to those readers, so a reader
     * may cache pre-commit rows under the new generation; the bump after [SQLiteDatabase.endTransaction]
     * invalidates them.
     */
    override fun <T> inWriteTransaction(block: () -> T): T {
        val database = db
        database.beginTransactionNonExclusive()
        try {
            val result = block()
            database.setTransactionSuccessful()
            return result
        } finally {
            database.endTransaction()
            noteWrite()
        }
    }
    
    override fun blacklistCategory(word: String): BlacklistCategory? {
        return blacklistEntry(word)?.category
    }
    
    override fun blacklistEntry(word: String): BlacklistEntry? {
        val key = word.lowercase()
        if (key !in blacklistKeys()) {
            return null
        }
        return blacklistEntryFromDb(key)
    }
    
    private fun blacklistEntryFromDb(key: String): BlacklistEntry? {
        db.rawQuery(
            "SELECT wkey, category, origin, added_at FROM $TABLE_BLACKLIST WHERE wkey = ?",
            arrayOf(key)
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            return blacklistEntryFromCursor(cursor)
        }
    }
    
    override fun blacklistedEntries(): List<BlacklistEntry> {
        val result = ArrayList<BlacklistEntry>()
        db.rawQuery("SELECT wkey, category, origin, added_at FROM $TABLE_BLACKLIST", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(blacklistEntryFromCursor(cursor))
            }
        }
        return result
    }
    
    /**
     * D-488: maps one row of the blacklist table onto a [BlacklistEntry]. A pre-D-488 row (or an
     * unparseable origin value) reads back as [BlacklistOrigin.UNKNOWN] with timestamp 0 - the same
     * defensive `runCatching { valueOf(...) }` shape [blacklistCategory] historically used for the
     * category, so a foreign/corrupt value degrades to "unknown" rather than crashing a read.
     */
    private fun blacklistEntryFromCursor(cursor: android.database.Cursor): BlacklistEntry {
        val originIndex = cursor.getColumnIndex("origin")
        val addedAtIndex = cursor.getColumnIndex("added_at")
        return BlacklistEntry(
            word = cursor.getString(0),
            category = runCatching { BlacklistCategory.valueOf(cursor.getString(1)) }.getOrDefault(BlacklistCategory.USER),
            origin = if (originIndex >= 0 && !cursor.isNull(originIndex)) {
                runCatching { BlacklistOrigin.valueOf(cursor.getString(originIndex)) }.getOrDefault(BlacklistOrigin.UNKNOWN)
            } else {
                BlacklistOrigin.UNKNOWN
            },
            addedAtMillis = if (addedAtIndex >= 0 && !cursor.isNull(addedAtIndex)) cursor.getLong(addedAtIndex) else 0L
        )
    }
    
    override fun blacklistedWords(): List<String> {
        val result = ArrayList<String>()
        db.rawQuery("SELECT wkey FROM $TABLE_BLACKLIST ORDER BY wkey ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0))
            }
        }
        return result
    }
    
    override fun blacklistCasing(surface: String, origin: BlacklistOrigin, addedAtMillis: Long) {
        if (casingBlacklistEntry(surface) != null) {
            // D-606: an existing row keeps its original provenance - the same contract [blacklist]'s
            // own upsert follows (a repeat rejection cannot reset an entry's age).
            return
        }
        val values = ContentValues().apply {
            // Deliberately NOT lowered - [surface] is the exact rejected spelling, and every read in
            // this family matches it case-sensitively (see [casingBlacklistEntry]'s KDoc).
            put("surface", surface)
            put("origin", origin.name)
            put("added_at", addedAtMillis)
        }
        db.insertWithOnConflict(TABLE_BLACKLIST_CASING, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    
    override fun casingBlacklistEntry(surface: String): BlacklistEntry? {
        db.rawQuery(
            "SELECT surface, origin, added_at FROM $TABLE_BLACKLIST_CASING WHERE surface = ?",
            // Exact match, no lowering anywhere - that is the entire point of this table (D-606).
            arrayOf(surface)
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            return BlacklistEntry(
                word = cursor.getString(0),
                category = BlacklistCategory.USER,
                origin = runCatching { BlacklistOrigin.valueOf(cursor.getString(1)) }.getOrDefault(BlacklistOrigin.UNKNOWN),
                addedAtMillis = if (cursor.isNull(2)) 0L else cursor.getLong(2)
            )
        }
    }
    
    override fun casingBlacklistedEntries(): List<BlacklistEntry> {
        val result = ArrayList<BlacklistEntry>()
        db.rawQuery("SELECT surface, origin, added_at FROM $TABLE_BLACKLIST_CASING", null).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    BlacklistEntry(
                        word = cursor.getString(0),
                        category = BlacklistCategory.USER,
                        origin = runCatching { BlacklistOrigin.valueOf(cursor.getString(1)) }.getOrDefault(BlacklistOrigin.UNKNOWN),
                        addedAtMillis = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    )
                )
            }
        }
        return result
    }
    
    override fun unblacklistCasing(surface: String) {
        db.delete(TABLE_BLACKLIST_CASING, "surface = ?", arrayOf(surface))
    }
    
    override fun isCasingBlacklisted(surface: String): Boolean {
        return casingBlacklistEntry(surface) != null
    }
    
    override fun isEmpty(): Boolean {
        db.rawQuery("SELECT 1 FROM $TABLE_WORDS LIMIT 1", null).use { cursor ->
            return !cursor.moveToFirst()
        }
    }
    
    override fun entryOf(word: String): WordEntry? {
        return cachedRows(word).merged
    }
    
    /**
     * Both rows for [word]'s key, from the LRU when the write generation has not moved since they were
     * read. Only the public read paths use this; the write paths read the tables directly.
     */
    private fun cachedRows(word: String): WordRows {
        val key = word.lowercase()
        val generation = counters.writes.get()
        synchronized(rowCache) {
            if (generation > rowCacheGeneration) {
                rowCache.clear()
                rowCacheGeneration = generation
            }
            if (generation == rowCacheGeneration) {
                rowCache[key]?.let { return it }
            }
        }
        var learnedLastTouched = 0L
        val learned = db.rawQuery(
            "SELECT word, freq, pos, lemma, last_touched FROM $TABLE_LEARNED WHERE wkey = ?",
            arrayOf(key)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                learnedLastTouched = cursor.getLong(4)
                WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2)), cursor.getString(3))
            } else {
                null
            }
        }
        val rows = WordRows(entryOfIn(TABLE_WORDS, key), learned, learnedLastTouched)
        synchronized(rowCache) {
            if (generation == rowCacheGeneration && generation == counters.writes.get()) {
                rowCache[key] = rows
            }
        }
        return rows
    }
    
    private fun bundledEntryOf(word: String): WordEntry? {
        return entryOfIn(TABLE_WORDS, word)
    }
    
    private fun learnedEntryOf(word: String): WordEntry? {
        return entryOfIn(TABLE_LEARNED, word)
    }
    
    /**
     * D-639: whether [word]'s learned row carries the editor's `user_edited` provenance flag - read
     * directly, since [learnedEntryOf]'s [WordEntry] deliberately carries no such field (it is shared far
     * too widely to grow a column only the stock purge and its carry-forward writers care about). The
     * three row-rewriting writers ([learn]'s reinforcement, [unlearn]'s decrement, [recaseLearnedWord])
     * read this right before their `INSERT OR REPLACE` so the flag survives the rewrite; every other
     * learned write is either a plain column update (flag untouched) or the row's removal.
     */
    private fun learnedUserEdited(word: String): Boolean {
        db.rawQuery("SELECT user_edited FROM $TABLE_LEARNED WHERE wkey = ?", arrayOf(word.lowercase())).use { cursor ->
            return cursor.moveToFirst() && cursor.getInt(0) != 0
        }
    }
    
    /**
     * D-412/D-404: both [TABLE_WORDS] and [TABLE_LEARNED] carry their own `lemma` column - every other
     * table has none, so selecting it there would fail outright.
     */
    private fun entryOfIn(table: String, word: String): WordEntry? {
        val hasLemma = table == TABLE_WORDS || table == TABLE_LEARNED
        val columns = if (hasLemma) "word, freq, pos, lemma" else "word, freq, pos"
        db.rawQuery(
            "SELECT $columns FROM $table WHERE wkey = ?",
            arrayOf(word.lowercase())
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                return null
            }
            val lemma = if (hasLemma) cursor.getString(3) else null
            return WordEntry(cursor.getString(0), cursor.getLong(1), parsePos(cursor.getString(2)), lemma)
        }
    }
    
    /**
     * @param lastTouched D-388: epoch millis to stamp into [TABLE_LEARNED]'s own `last_touched` column -
     *        null for [TABLE_WORDS] (bundled), which has no such column at all. Every [TABLE_LEARNED]
     *        write is a full `INSERT OR REPLACE`, so this must always be passed explicitly for that table
     *        - an omitted value would silently reset the column back to its schema default instead of
     *        leaving it untouched.
     * @param lemma D-412/D-404: the base-form key to stamp into [table]'s own `lemma` column - ignored for
     *        any other table, which has no such column at all (mirrors [lastTouched] above). Every
     *        [TABLE_LEARNED] write is, like [lastTouched], a full `INSERT OR REPLACE` too - a caller
     *        writing to that table must always pass the entry's current lemma explicitly (its own newly
     *        resolved link, or the existing one carried forward unchanged), never omit it, or an
     *        already-established link would be silently wiped on the very next reinforcement.
     * @param userEdited D-639: the value for [TABLE_LEARNED]'s own `user_edited` provenance column -
     *        ignored for any other table, which has no such column. Like [lemma] and [lastTouched], every
     *        [TABLE_LEARNED] write rewrites the whole row, so the existing flag MUST be carried forward
     *        explicitly on a rewrite of an existing entry ([learn]'s reinforcement, [unlearn]'s decrement,
     *        [recaseLearnedWord]) - a caller that omits it writes 0 and silently strips an editor save's
     *        purge protection. Fresh rows (a brand-new promotion) pass nothing and start at 0, exactly
     *        right: nothing typed by the ordinary pipeline has ever been through the editor.
     */
    private fun putWordInternal(
        table: String,
        word: String,
        frequency: Long,
        pos: Set<PartOfSpeech>,
        lastTouched: Long? = null,
        lemma: String? = null,
        userEdited: Boolean = false
    ) {
        val values = ContentValues().apply {
            put("wkey", word.lowercase())
            put("word", word)
            put("freq", frequency)
            put("pos", pos.joinToString(",") { it.name })
            if (lastTouched != null) {
                put("last_touched", lastTouched)
            }
            if (table == TABLE_WORDS || table == TABLE_LEARNED) {
                put("lemma", lemma)
            }
            if (table == TABLE_LEARNED) {
                put("user_edited", if (userEdited) 1 else 0)
            }
        }
        db.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        noteWrite()
    }
    
    /** Replaces the whole row; [spelling] has to be handed on for the learned table and is null for the bundled one, which has none. */
    private fun putBigramInternal(table: String, previousWord: String, word: String, count: Long, lastTouched: Long? = null, spelling: NgramSpelling? = null) {
        val values = ContentValues().apply {
            put("prevkey", previousWord.lowercase())
            put("wkey", word.lowercase())
            put("count", count)
            // D-429: only the learned table has this column - TABLE_BIGRAMS (the bundled table) never
            // passes lastTouched, mirroring putWordInternal's identical null-means-omit convention.
            if (lastTouched != null) {
                put("last_touched", lastTouched)
            }
            if (spelling != null) {
                put("spelling", spelling.word)
                put("rival", spelling.rival)
            }
        }
        db.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        noteWrite()
    }
    
    private fun putTrigramInternal(
        previousPreviousWord: String,
        previousWord: String,
        word: String,
        count: Long,
        spelling: NgramSpelling,
        lastTouched: Long? = null
    ) {
        val values = ContentValues().apply {
            put("w1key", previousPreviousWord.lowercase())
            put("w2key", previousWord.lowercase())
            put("wkey", word.lowercase())
            put("count", count)
            put("spelling", spelling.word)
            put("rival", spelling.rival)
            if (lastTouched != null) {
                put("last_touched", lastTouched)
            }
        }
        db.insertWithOnConflict(TABLE_LEARNED_TRIGRAMS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        noteWrite()
    }
    
    private fun parsePos(raw: String): Set<PartOfSpeech> {
        if (raw.isBlank()) {
            return emptySet()
        }
        return raw.split(",")
            .mapNotNull { name -> runCatching { PartOfSpeech.valueOf(name) }.getOrNull() }
            .toSet()
    }
    
    /** Write counters shared by every instance on one database file (see [counters]). */
    private class SharedCounters {
        val writes = AtomicLong()
        val blacklist = AtomicLong()
        val forms = AtomicLong()
    }
    
    companion object {
        
        private val SHARED_COUNTERS = ConcurrentHashMap<String, SharedCounters>()
        
        private const val ROW_CACHE_SIZE = 512
        
        /**
         * The merged bundled+learned view of one key. D-264: the learned entry's own casing wins when both
         * exist for the same key. D-404: the learned entry's own lemma link (if any) wins too, falling back
         * to the bundled one otherwise.
         */
        private fun mergeEntries(bundled: WordEntry?, learned: WordEntry?): WordEntry? = when {
            bundled == null -> learned
            learned == null -> bundled
            else -> WordEntry(
                learned.word,
                bundled.frequency + learned.frequency,
                bundled.partsOfSpeech + learned.partsOfSpeech,
                lemma = learned.lemma ?: bundled.lemma
            )
        }
        
        private const val DATABASE_NAME = "adaptkey_dictionary.db"
        private const val DATABASE_VERSION = 1
        
        // D-388: the gap between consecutive migration-seeded last_touched values - see
        // ensureLastTouchedColumn's own KDoc.
        private const val SEED_TIMESTAMP_STEP_MS = 1000L
        
        // D-465: exclusive upper bound for queryByPrefix's half-open key range - see its own comment for
        // why a range replaced `LIKE 'prefix%'` and for this bound's one documented limitation.
        private const val PREFIX_RANGE_END = "￿"
        private const val TABLE_WORDS = "words"
        private const val TABLE_BIGRAMS = "bigrams"
        private const val TABLE_BLACKLIST = "blacklist"
        private const val TABLE_LEARNED = "learned"
        private const val TABLE_LEARNED_BIGRAMS = "learned_bigrams"
        private const val TABLE_LEARNED_TRIGRAMS = "learned_trigrams"
        private const val TABLE_PENDING_BLACKLIST = "pending_blacklist"
    private const val TABLE_BLACKLIST_CASING = "blacklist_casing"
        private const val TABLE_META = "meta"
        private const val TABLE_FORM_BUNDLES = "form_bundles"
        private const val TABLE_FORM_PATTERNS = "form_patterns"
        private const val TABLE_LEXEMES = "lexemes"
        
        // D-688: everything that comes from a pack or the APK and can be seeded again at any time.
        private val STOCK_TABLES = listOf(TABLE_WORDS, TABLE_BIGRAMS, TABLE_FORM_BUNDLES, TABLE_FORM_PATTERNS, TABLE_LEXEMES)
        private const val MAX_SQL_ARGUMENTS = 900
        private const val META_KEY_FORMS_COMPLETE = "forms_complete"
        private const val META_KEY_INSTALLED_PACK_DATA_LEVEL = "installed_pack_data_level"
        private const val META_KEY_BUNDLED_VERSION = "bundled_version"
        private const val META_KEY_INSTALLED_PACK_VERSION = "installed_pack_version"
        private const val META_KEY_LEARNED_CLEANUP_VERSION = "learned_cleanup_version"
        private const val META_KEY_BIGRAM_CLEANUP_VERSION = "bigram_cleanup_version"
        
        // Upper bound on autocorrect candidates scanned per keystroke (bounds worst-case latency).
        private const val CANDIDATE_LIMIT = 2000
        
        // D-609: the floor under [CANDIDATE_LIMIT]'s per-bucket share for the capped keyboard-neighbour
        // buckets - see [correctionCandidates]'s own comment above the perBucketLimit line for the worked
        // "pfeffer" case. The own-character (D-209) and umlaut-variant (D-221) buckets stay uncapped and
        // are unaffected.
        private const val FIRST_CHAR_NEIGHBOUR_MIN_LIMIT = 300
    }
}
