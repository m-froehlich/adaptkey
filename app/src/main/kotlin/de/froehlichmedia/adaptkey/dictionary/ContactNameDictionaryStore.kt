// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * Read-side decorator that makes address-book names ([ContactNameLexicon]) known words of [delegate]
 * without ever writing them into it: every write goes straight to [delegate], the names live only in
 * memory.
 *
 * - A name the delegate does not know becomes a known word with [NAME_FREQUENCY] and a PROPER_NOUN tag,
 *   is offered for its prefix and as a correction candidate, in the contact's own casing.
 * - Every name (known to the delegate or not) reports a [learnedCasingOf], so the provider treats it like
 *   a personally taught word and never overrides it with a more frequent neighbour (D-403 path).
 * - Words the delegate knows keep the delegate's entry, frequency and casing unchanged; single-word
 *   lookups ask the delegate live, list lookups dedupe by key.
 * - A name blacklisted in the delegate stays filtered by the provider's own blacklist checks.
 *
 * With an empty lexicon every call is a plain pass-through.
 */
class ContactNameDictionaryStore(
    private val delegate: DictionaryStore,
    private val lexicon: ContactNameLexicon
) : DictionaryStore by delegate {

    /** Lower-cased keys of [index]'s names that the delegate's bundled (read-only) data knows. */
    private class BundledNames(val index: ContactNameIndex, val keys: Set<String>)

    // Resolved off the main thread by [prewarm]; until then no name counts as bundled and list results
    // are deduped against the delegate's own entries by key, so the hot path never queries per name.
    @Volatile
    private var bundled: BundledNames? = null

    private fun names(): ContactNameIndex = lexicon.index

    private fun isBundledName(names: ContactNameIndex, surface: String): Boolean {
        val resolved = bundled ?: return false
        return resolved.index === names && surface.lowercase() in resolved.keys
    }

    /** Resolves which current names the bundled dictionary knows; call off the main thread after a reload. */
    fun prewarm() {
        val names = names()
        if (bundled?.index === names) {
            return
        }
        val keys = HashSet<String>()
        for (surface in names.byPrefix("", names.size)) {
            if (delegate.isBundledWord(surface)) {
                keys.add(surface.lowercase())
            }
        }
        bundled = BundledNames(names, keys)
    }

    /** Whether [word] is a contact name the delegate does not know (bundled or learned). */
    private fun isNameOnly(names: ContactNameIndex, word: String): Boolean =
        names.contains(word) && !delegate.isKnownWord(word)

    private fun nameEntry(surface: String) = WordEntry(surface, NAME_FREQUENCY, PROPER_NOUN_ONLY)

    override fun unigramsByPrefix(prefix: String, limit: Int): List<WordEntry> {
        val base = delegate.unigramsByPrefix(prefix, limit)
        val names = names()
        if (names.isEmpty()) {
            return base
        }
        val matches = names.byPrefix(prefix.lowercase(), limit)
        var merged: ArrayList<WordEntry>? = null
        for (surface in matches) {
            if (isBundledName(names, surface) || base.any { it.word.equals(surface, ignoreCase = true) }) {
                continue
            }
            if (merged == null) {
                merged = ArrayList<WordEntry>(base.size + matches.size).apply { addAll(base) }
            }
            merged.add(nameEntry(surface))
        }
        if (merged == null) {
            return base
        }
        merged.sortByDescending { it.frequency }
        return if (merged.size > limit) merged.subList(0, limit).toList() else merged
    }

    override fun wordsBetween(first: Set<Char>, last: Set<Char>): List<WordEntry> {
        val base = delegate.wordsBetween(first, last)
        val names = names()
        if (names.isEmpty()) {
            return base
        }
        val known = base.mapTo(HashSet()) { it.word.lowercase() }
        val matches = first.flatMap { names.byPrefix(it.toString(), names.size) }.filter { it.last().lowercaseChar() in last && known.add(it.lowercase()) }
        return base + matches.map(::nameEntry)
    }

    override fun isKnownWord(word: String): Boolean {
        return delegate.isKnownWord(word) || names().contains(word)
    }

    override fun entryOf(word: String): WordEntry? {
        return delegate.entryOf(word) ?: names().surfaceOf(word)?.let(::nameEntry)
    }

    override fun frequencyOf(word: String): Long {
        val frequency = delegate.frequencyOf(word)
        if (frequency > 0L) {
            return frequency
        }
        return if (isNameOnly(names(), word)) NAME_FREQUENCY else frequency
    }

    override fun partsOfSpeech(word: String): Set<PartOfSpeech> {
        val pos = delegate.partsOfSpeech(word)
        if (pos.isNotEmpty()) {
            return pos
        }
        return if (isNameOnly(names(), word)) PROPER_NOUN_ONLY else pos
    }

    override fun learnedCasingOf(word: String): String? {
        delegate.learnedCasingOf(word)?.let { return it }
        val surface = names().surfaceOf(word) ?: return null
        // A name the bundled dictionary knows keeps its bundled casing.
        return delegate.bundledCasingOf(word) ?: surface
    }

    override fun correctionCandidates(token: String): List<String> {
        return withNameCandidates(delegate.correctionCandidates(token), token, token.lowercase().firstOrNull()?.let(::setOf).orEmpty())
    }

    override fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> {
        return withNameCandidates(delegate.correctionCandidates(token, firstChars), token, firstChars)
    }

    override fun diacriticCandidates(token: String, firstChars: Set<Char>): List<String> {
        return withNameCandidates(delegate.diacriticCandidates(token, firstChars), token, firstChars)
    }

    private fun withNameCandidates(base: List<String>, token: String, firstChars: Set<Char>): List<String> {
        val names = names()
        if (names.isEmpty() || token.isEmpty()) {
            return base
        }
        // Same length window as the SQLite buckets (one edit either way).
        val extra = names.correctionCandidates(firstChars, token.length - 1, token.length + 1)
            .filterNot { surface -> isBundledName(names, surface) || base.any { it.equals(surface, ignoreCase = true) } }
        return if (extra.isEmpty()) base else base + extra
    }

    companion object {
        /**
         * Frequency a contact name gets when the dictionary does not know it - around the top 10% of
         * the bundled English lexicon (median 15), so a name wins its own specific prefix but never
         * crowds out common words on a short one.
         */
        const val NAME_FREQUENCY = 200L

        private val PROPER_NOUN_ONLY = setOf(PartOfSpeech.PROPER_NOUN)
    }
}
