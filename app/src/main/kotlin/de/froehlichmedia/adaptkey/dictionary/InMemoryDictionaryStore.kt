// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * In-memory {@link DictionaryStore}, free of Android dependencies for unit testing and as a simple
 * reference implementation. Lookups are case-insensitive; entries keep their canonical case.
 * 
 * D-177: mirrors {@link SqliteDictionaryStore}'s split between the bundled dictionary ([unigrams] /
 * [bigrams], written by [putWord] / [putBigram]) and the user's own learned vocabulary ([learned] /
 * [learnedBigrams], written only by [learn] / [unlearn] / [forget]) - see that class's own KDoc for the
 * full reasoning. Every "does the keyboard know this word" read merges both sources.
 *
 * @param clock D-411: how [learnedTouch] stamps "now" - defaults to the real wall clock; tests inject a
 *        fixed/controllable value instead, mirroring [DictionarySuggestionProvider]'s own `now` parameter,
 *        so [LearnedFrequencyBoost]'s recency behaviour stays deterministic under test.
 */
class InMemoryDictionaryStore(private val clock: () -> Long = { System.currentTimeMillis() }) : DictionaryStore {
    
    private val unigrams = HashMap<String, WordEntry>()
    private val bigrams = HashMap<String, Long>()
    private val learned = HashMap<String, WordEntry>()
    private val learnedBigrams = HashMap<String, Long>()
    // D-246: personal-only, no bundled counterpart - unlike bigrams, no seeded "trigrams" map exists.
    private val learnedTrigrams = HashMap<String, Long>()
    private val blacklist = HashMap<String, BlacklistCategory>()
    // D-488: provenance per blacklist entry, mirroring SqliteDictionaryStore's own origin/added_at
    // columns. Kept in parallel maps the same way learnedTouch mirrors the last_touched column.
    private val blacklistOrigin = HashMap<String, BlacklistOrigin>()
    private val blacklistAddedAt = HashMap<String, Long>()
    private val pendingBlacklist = HashMap<String, Long>()
    // D-606: casing-scoped rejections - keyed by the EXACT surface, never lowered, unlike [blacklist]'s
    // folded keys. Mirrors SqliteDictionaryStore's own blacklist_casing table.
    private val casingBlacklist = HashMap<String, BlacklistEntry>()
    // D-411: last-touched epoch millis per learned entry, mirroring SqliteDictionaryStore's own
    // last_touched column - stamped by every learned/unlearn write, uniformly, same reasoning as there.
    private val learnedTouch = HashMap<String, Long>()
    // D-429: same last-touched tracking, extended to the bigram/trigram tables - mirrors
    // SqliteDictionaryStore's own learned_bigrams/learned_trigrams `last_touched` columns.
    private val learnedBigramTouch = HashMap<String, Long>()
    private val learnedTrigramTouch = HashMap<String, Long>()
    // D-723: by bigram and trigram key; the two never collide, as their number of words differs.
    private val spellings = HashMap<String, NgramSpelling>()
    private val generation = java.util.concurrent.atomic.AtomicLong()
    // D-688: the form layer, null without one.
    private var formPatterns: FormPatterns? = null
    private val lexemes = HashMap<String, MutableList<LexemeRow>>()
    
    override fun writeGeneration(): Long = generation.get()
    
    /** Runs one write and bumps [writeGeneration] afterwards (also on an early return). */
    private inline fun <T> write(block: () -> T): T {
        try {
            return block()
        } finally {
            generation.incrementAndGet()
        }
    }
    
    /**
     * D-688: replaces the form layer.
     *
     * @param reader the content of a `forms.tsv` (closed by this call)
     *
     * @throws java.io.IOException if the content does not follow the format; the store then has no form layer
     */
    fun importForms(reader: java.io.Reader): Unit = write {
        formPatterns = null
        lexemes.clear()
        val builder = FormPatterns.Builder()
        WordFormsParser.parse(reader, Int.MAX_VALUE, object : WordFormsParser.Target {
            override fun bundles(texts: List<String>) = texts.forEach(builder::addBundles)
            
            override fun patterns(texts: List<String>) = texts.forEach(builder::addPattern)
            
            override fun lexemes(rows: List<LexemeRow>) {
                rows.forEach { lexemes.getOrPut(formKey(it.stem)) { ArrayList() }.add(it) }
            }
        })
        formPatterns = builder.build()
    }
    
    private fun rowsByStem(stems: Set<String>): List<LexemeRow> = stems.flatMap { lexemes[it].orEmpty() }
    
    override fun readingsOf(word: String): WordFormsResult {
        val patterns = formPatterns ?: return WordFormsResult.NoData
        val readings = patterns.readingsOf(word, ::rowsByStem)
        return if (readings.isEmpty()) WordFormsResult.UnknownWord else WordFormsResult.Found(readings)
    }
    
    override fun formsOf(lexeme: Lexeme): List<WordForm> = formPatterns?.formsOf(lexeme) ?: emptyList()
    
    override fun lexemes(partOfSpeech: String, limit: Int): List<Lexeme> {
        val patterns = formPatterns ?: return emptyList()
        return lexemes.values.flatten().filter { it.partOfSpeech == partOfSpeech }.sortedBy { it.rank }.take(limit).mapNotNull(patterns::lexemeOf)
    }
    
    override fun forms(word: String, features: Set<String>): WordFormsResult {
        return formPatterns?.forms(word, features, ::rowsByStem) ?: WordFormsResult.NoData
    }
    
    override fun putWord(entry: WordEntry): Unit = write {
        unigrams[entry.word.lowercase()] = entry
    }
    
    override fun putBigram(previousWord: String, word: String, count: Long): Unit = write {
        bigrams[bigramKey(previousWord, word)] = count
    }
    
    override fun learn(
        word: String,
        previousWord: String?,
        previousPreviousWord: String?,
        seedFrequency: Long,
        categoryHint: PartOfSpeech?,
        spelling: SpellingEvidence
    ): Unit = write {
        val key = word.lowercase()
        val existing = learned[key]
        val familiar = listOfNotNull(existing?.word, unigrams[key]?.word)
        // D-264: a fresh learned entry uses the casing actually typed/committed, not the bundled entry's
        // own (if any) - letting a deliberately different-cased spelling (e.g. a preferred all-caps
        // acronym) become the one that wins in entryOf()/unigramsByPrefix() merges, instead of being
        // silently discarded in favour of whatever the bundled asset happens to store.
        val canonical = existing?.word ?: word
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
                val bundled = unigrams[word.lowercase()]?.partsOfSpeech ?: emptySet()
                val tags = if (bundled.isNotEmpty()) bundled else existing?.partsOfSpeech ?: emptySet()
                if (categoryHint != null) (tags + categoryHint).sortedBy { it.ordinal }.toSet() else tags
            }
        }
        // D-404: the base-form link is resolved once, the first time this entry's own lemma is still
        // unset - lookup-only, see LearnedLemmaLinking's own KDoc.
        val lemma = existing?.lemma ?: LearnedLemmaLinking.findLemma(canonical, ::readingsOf) { candidate -> learned.containsKey(candidate) }
        // D-388: a genuinely new entry starts at seedFrequency, not always 1 - see the interface's own KDoc.
        learned[key] = if (existing != null) {
            existing.copy(frequency = existing.frequency + 1L, partsOfSpeech = pos, lemma = lemma)
        } else {
            WordEntry(word = canonical, frequency = seedFrequency, partsOfSpeech = pos, lemma = lemma)
        }
        if (existing?.lemma == null && lemma == null) {
            // D-404: word itself may be the base of an already-learned inflected form still missing its
            // own link - the reverse direction, needed for the opening example ("Hundes" already learned,
            // "Hund" learned afterwards).
            linkExistingInflectionsTo(key)
        }
        learnedTouch[key] = clock()
        addContext(word, previousWord, previousPreviousWord, spelling, familiar)
    }
    
    /**
     * D-404: links every already-learned word matching one of [baseKey]'s own candidate inflected forms
     * ([LearnedLemmaLinking.candidateInflections]) back to it, provided [LearnedLemmaLinking.findLemma] agrees and it has no
     * link yet. Lookup-only - never creates a new entry, only fills in the `lemma` field of one already
     * present.
     */
    private fun linkExistingInflectionsTo(baseKey: String) {
        for (candidate in LearnedLemmaLinking.candidateInflections(baseKey, this)) {
            val row = learned[candidate] ?: continue
            if (row.lemma == null && LearnedLemmaLinking.findLemma(row.word, ::readingsOf) { it == baseKey } != null) {
                learned[candidate] = row.copy(lemma = baseKey)
            }
        }
    }
    
    override fun learnContext(word: String, previousWord: String?, previousPreviousWord: String?, spelling: SpellingEvidence): Unit = write {
        // D-327: only the n-gram context, never the unigram - see the interface KDoc.
        addContext(word, previousWord, previousPreviousWord, spelling, listOfNotNull(learnedCasingOf(word), bundledCasingOf(word)))
    }
    
    private fun addContext(word: String, previousWord: String?, previousPreviousWord: String?, evidence: SpellingEvidence, familiar: List<String>) {
        if (previousWord == null) {
            return
        }
        val bigramKey = bigramKey(previousWord, word)
        learnedBigrams[bigramKey] = (learnedBigrams[bigramKey] ?: 0L) + 1L
        learnedBigramTouch[bigramKey] = clock()
        val inBigram = spellings[bigramKey] ?: NgramSpelling.UNKNOWN
        spellings[bigramKey] = inBigram.after(word, evidence, familiar)
        if (previousPreviousWord != null) {
            val trigramKey = trigramKey(previousPreviousWord, previousWord, word)
            learnedTrigrams[trigramKey] = (learnedTrigrams[trigramKey] ?: 0L) + 1L
            learnedTrigramTouch[trigramKey] = clock()
            spellings[trigramKey] = (spellings[trigramKey] ?: NgramSpelling.UNKNOWN).after(word, evidence, inBigram.word?.let(::listOf) ?: familiar)
        }
    }
    
    override fun decideSpelling(word: String, previousWord: String): Unit = write {
        val pair = bigramKey(previousWord, word)
        for (key in learnedBigrams.keys.filter { it == pair } + learnedTrigrams.keys.filter { it.endsWith(BIGRAM_SEPARATOR + pair) }) {
            spellings[key] = NgramSpelling(word)
        }
    }
    
    override fun unlearn(word: String, previousWord: String?, previousPreviousWord: String?): Unit = write {
        val key = word.lowercase()
        val existing = learned[key]
        if (existing != null) {
            val frequency = existing.frequency - 1L
            if (frequency <= 0L) {
                learned.remove(key)
                learnedTouch.remove(key)
            } else {
                learned[key] = existing.copy(frequency = frequency)
                learnedTouch[key] = clock()
            }
        }
        unlearnContext(word, previousWord, previousPreviousWord)
    }
    
    override fun unlearnContext(word: String, previousWord: String?, previousPreviousWord: String?): Unit = write {
        if (previousWord != null) {
            val bigramKey = bigramKey(previousWord, word)
            val count = (learnedBigrams[bigramKey] ?: 0L) - 1L
            if (count <= 0L) {
                learnedBigrams.remove(bigramKey)
                learnedBigramTouch.remove(bigramKey)
                spellings.remove(bigramKey)
            } else {
                learnedBigrams[bigramKey] = count
                spellings.computeIfPresent(bigramKey) { _, spelling -> spelling.without(word) }
                learnedBigramTouch[bigramKey] = clock()
            }
            if (previousPreviousWord != null) {
                val trigramKey = trigramKey(previousPreviousWord, previousWord, word)
                val trigramCount = (learnedTrigrams[trigramKey] ?: 0L) - 1L
                if (trigramCount <= 0L) {
                    learnedTrigrams.remove(trigramKey)
                    learnedTrigramTouch.remove(trigramKey)
                    spellings.remove(trigramKey)
                } else {
                    learnedTrigrams[trigramKey] = trigramCount
                    spellings.computeIfPresent(trigramKey) { _, spelling -> spelling.without(word) }
                    learnedTrigramTouch[trigramKey] = clock()
                }
            }
        }
    }
    
    override fun forget(word: String): Unit = write {
        val key = word.lowercase()
        learned.remove(key)
        learnedTouch.remove(key)
    }
    
    override fun isBundledWord(word: String): Boolean {
        return unigrams.containsKey(word.lowercase())
    }
    
    override fun bundledCasingOf(word: String): String? {
        return unigrams[word.lowercase()]?.word
    }
    
    override fun learnedCasingOf(word: String): String? {
        return learned[word.lowercase()]?.word
    }
    
    override fun learnedFrequencyOf(word: String): LearnedFrequency? {
        val key = word.lowercase()
        val entry = learned[key] ?: return null
        return LearnedFrequency(entry.frequency, learnedTouch[key] ?: 0L)
    }
    
    
    override fun setLearnedLemma(word: String, lemma: String?): Unit = write {
        val key = word.lowercase()
        val existing = learned[key] ?: return
        learned[key] = existing.copy(lemma = lemma)
    }
    
    override fun learnedWords(): List<WordEntry> {
        return learned.values.sortedWith(compareByDescending<WordEntry> { it.frequency }.thenBy { it.word })
    }
    
    override fun learnedWordsWithTimestamp(): List<LearnedWordEntry> {
        return learned.entries.map { (key, entry) ->
            LearnedWordEntry(entry.word, entry.frequency, learnedTouch[key] ?: 0L, entry.partsOfSpeech, entry.lemma)
        }
    }
    
    override fun markPendingBlacklist(word: String, timestampMillis: Long) {
        pendingBlacklist[word.lowercase()] = timestampMillis
    }
    
    override fun pendingBlacklistedSince(word: String): Long? {
        return pendingBlacklist[word.lowercase()]
    }
    
    override fun clearPendingBlacklist(word: String) {
        pendingBlacklist.remove(word.lowercase())
    }
    
    override fun unigramsByPrefix(prefix: String, limit: Int): List<WordEntry> {
        val normalized = prefix.lowercase()
        val merged = LinkedHashMap<String, WordEntry>()
        unigrams.filterKeys { it.startsWith(normalized) }.forEach { (key, entry) -> merged[key] = entry }
        learned.filterKeys { it.startsWith(normalized) }.forEach { (key, entry) ->
            val existing = merged[key]
            // D-264: the learned entry's own casing wins over a bundled one when both exist for the same
            // key (see learn()'s own note). D-404: the learned entry's own lemma link (if any) wins too -
            // it is more specific, user-established data - falling back to the bundled one otherwise.
            merged[key] = if (existing != null) {
                entry.copy(frequency = existing.frequency + entry.frequency, lemma = entry.lemma ?: existing.lemma)
            } else {
                entry
            }
        }
        return merged.values.sortedByDescending { it.frequency }.take(limit)
    }
    
    override fun bigramFrequency(previousWord: String, word: String): Long {
        val key = bigramKey(previousWord, word)
        return (bigrams[key] ?: 0L) + (learnedBigrams[key] ?: 0L)
    }
    
    override fun bundledBigramFrequency(previousWord: String, word: String): Long {
        return bigrams[bigramKey(previousWord, word)] ?: 0L
    }

    override fun learnedBigramFrequency(previousWord: String, word: String): Long {
        return learnedBigrams[bigramKey(previousWord, word)] ?: 0L
    }
    
    override fun learnedBigramWithTimestamp(previousWord: String, word: String): LearnedNgram? {
        val key = bigramKey(previousWord, word)
        val count = learnedBigrams[key] ?: return null
        return LearnedNgram(count, learnedBigramTouch[key] ?: 0L, spellings[key]?.word)
    }
    
    // D-603-followup: the guaranteed bundled remainder in nextWords()' learned-priority cut -
    // mirrors SqliteDictionaryStore's identical constant.
    private val MIN_BUNDLED_NEXTWORD_SLOTS = 4

    override fun nextWords(previousWord: String, limit: Int): List<String> {
        if (previousWord.isEmpty() || limit <= 0) {
            return emptyList()
        }
        // The prefix must use the same separator as bigramKey(), so successors of previousWord are matched.
        val prefix = previousWord.lowercase() + BIGRAM_SEPARATOR
        // D-438: every learned continuation is always kept below, never competing against the bundled map's
        // own top candidates for [limit]'s own cut - mirrors SqliteDictionaryStore's identical fix; see its
        // own KDoc for the full reasoning (a habitual personal continuation must never be silently excluded
        // just because [previousWord] also has many high-frequency bundled continuations).
        val counts = LinkedHashMap<String, Long>()
        val learnedKeys = HashSet<String>()
        learnedBigrams.forEach { (key, count) ->
            if (count > 0L && key.startsWith(prefix)) {
                counts[key] = count
                learnedKeys.add(key)
            }
        }
        val bundled = bigrams.entries.filter { (key, count) -> count > 0L && key.startsWith(prefix) }
        val topBundled = bundled.sortedByDescending { it.value }.take(limit)
        topBundled.forEach { (key, count) -> counts[key] = (counts[key] ?: 0L) + count }
        val (kept, rest) = counts.entries.partition { it.key in learnedKeys }
        // D-603-followup: the guaranteed bundled remainder - mirrors SqliteDictionaryStore's identical
        // fix (user call 2026-11-29: once the learned set fills the window, the curated bundled rows
        // were structurally starved out; below the window size the cut stays exactly D-438).
        val topRest = if (kept.size >= limit) {
            rest.sortedByDescending { it.value }.take(minOf(MIN_BUNDLED_NEXTWORD_SLOTS, limit))
        } else {
            rest.sortedByDescending { it.value }.take(limit - kept.size)
        }
        return (kept + topRest)
            .sortedByDescending { it.value }
            .map { it.key.substring(prefix.length) }
            .map { successor -> learned[successor]?.word ?: unigrams[successor]?.word ?: successor }
    }
    
    override fun trigramFrequency(previousPreviousWord: String, previousWord: String, word: String): Long {
        return learnedTrigrams[trigramKey(previousPreviousWord, previousWord, word)] ?: 0L
    }
    
    override fun trigramWithTimestamp(previousPreviousWord: String, previousWord: String, word: String): LearnedNgram? {
        val key = trigramKey(previousPreviousWord, previousWord, word)
        val count = learnedTrigrams[key] ?: return null
        return LearnedNgram(count, learnedTrigramTouch[key] ?: 0L, spellings[key]?.word)
    }
    
    override fun nextWordsTrigram(previousPreviousWord: String, previousWord: String, limit: Int): List<String> {
        if (previousPreviousWord.isEmpty() || previousWord.isEmpty() || limit <= 0) {
            return emptyList()
        }
        val prefix = previousPreviousWord.lowercase() + BIGRAM_SEPARATOR + previousWord.lowercase() + BIGRAM_SEPARATOR
        return learnedTrigrams.entries
            .filter { it.value > 0L && it.key.startsWith(prefix) }
            .sortedByDescending { it.value }
            .map { it.key.substring(prefix.length) }
            .map { successor -> learned[successor]?.word ?: unigrams[successor]?.word ?: successor }
            .take(limit)
    }
    
    override fun learnedFollowers(previousPreviousWord: String?, previousWord: String, limit: Int): List<String> {
        val before = if (previousPreviousWord == null) "" else previousPreviousWord.lowercase() + BIGRAM_SEPARATOR
        val prefix = before + previousWord.lowercase() + BIGRAM_SEPARATOR
        return (if (previousPreviousWord == null) learnedBigrams else learnedTrigrams).entries
            .filter { it.value > 0L && it.key.startsWith(prefix) }
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key.substring(prefix.length) }
            .map { follower -> learned[follower]?.word ?: unigrams[follower]?.word ?: follower }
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
        unigrams.values.mapTo(result) { it.word }
        learned.values.mapTo(result) { it.word }
        return result.toList()
    }
    
    override fun blacklist(
        word: String,
        category: BlacklistCategory,
        origin: BlacklistOrigin,
        addedAtMillis: Long
    ): Unit = write {
        val key = word.lowercase()
        blacklist[key] = category
        if (blacklistOrigin.containsKey(key)) {
            // D-488: an existing row keeps its original provenance - only the category updates (see the
            // interface's own contract; this is what keeps the idempotent D-278 seed from resetting an
            // entry's age, and a repeat gesture from doing the same).
            return
        }
        blacklistOrigin[key] = origin
        blacklistAddedAt[key] = addedAtMillis
    }
    
    override fun unblacklist(word: String): Unit = write {
        val key = word.lowercase()
        blacklist.remove(key)
        blacklistOrigin.remove(key)
        blacklistAddedAt.remove(key)
    }
    
    override fun isBlacklisted(word: String): Boolean {
        return blacklist.containsKey(word.lowercase())
    }
    
    override fun blacklistCategory(word: String): BlacklistCategory? {
        return blacklist[word.lowercase()]
    }
    
    override fun blacklistEntry(word: String): BlacklistEntry? {
        val key = word.lowercase()
        val category = blacklist[key] ?: return null
        return BlacklistEntry(
            word = key,
            category = category,
            origin = blacklistOrigin[key] ?: BlacklistOrigin.UNKNOWN,
            addedAtMillis = blacklistAddedAt[key] ?: 0L
        )
    }
    
    override fun blacklistedEntries(): List<BlacklistEntry> {
        return blacklist.keys.mapNotNull { key -> blacklistEntry(key) }
    }
    
    override fun blacklistedWords(): List<String> {
        return blacklist.keys.sorted()
    }
    
    override fun blacklistCasing(surface: String, origin: BlacklistOrigin, addedAtMillis: Long) {
        if (casingBlacklist.containsKey(surface)) {
            // D-606: an existing row keeps its original provenance - the same contract [blacklist]'s
            // own upsert follows.
            return
        }
        casingBlacklist[surface] = BlacklistEntry(surface, BlacklistCategory.USER, origin, addedAtMillis)
    }
    
    override fun casingBlacklistEntry(surface: String): BlacklistEntry? {
        return casingBlacklist[surface]
    }
    
    override fun casingBlacklistedEntries(): List<BlacklistEntry> {
        return casingBlacklist.values.toList()
    }
    
    override fun unblacklistCasing(surface: String) {
        casingBlacklist.remove(surface)
    }
    
    override fun isCasingBlacklisted(surface: String): Boolean {
        return casingBlacklist.containsKey(surface)
    }
    
    override fun isEmpty(): Boolean {
        return unigrams.isEmpty()
    }
    
    override fun entryOf(word: String): WordEntry? {
        val key = word.lowercase()
        val bundled = unigrams[key]
        val personal = learned[key]
        return when {
            bundled == null -> personal
            personal == null -> bundled
            // D-264: the learned entry's own casing wins when both exist for the same key. D-404: the
            // learned entry's own lemma link (if any) wins too, falling back to the bundled one otherwise.
            else -> WordEntry(
                personal.word,
                bundled.frequency + personal.frequency,
                bundled.partsOfSpeech + personal.partsOfSpeech,
                lemma = personal.lemma ?: bundled.lemma
            )
        }
    }
    
    private fun bigramKey(previousWord: String, word: String): String {
        return previousWord.lowercase() + BIGRAM_SEPARATOR + word.lowercase()
    }
    
    private fun trigramKey(previousPreviousWord: String, previousWord: String, word: String): String {
        return previousPreviousWord.lowercase() + BIGRAM_SEPARATOR + previousWord.lowercase() + BIGRAM_SEPARATOR + word.lowercase()
    }
    
    companion object {
        
        /** Separator between the two halves of a bigram key; a space cannot occur inside a single word. */
        private const val BIGRAM_SEPARATOR = " "
    }
}
