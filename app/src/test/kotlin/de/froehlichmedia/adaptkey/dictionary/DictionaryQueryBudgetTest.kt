// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins how many store queries the provider's hot paths issue, via a counting [DictionaryStore]
 * decorator: the blacklist is only consulted for candidates that survive the cheap cost check, a known
 * token never scores candidates outside the adjacent-key tier, and n-gram continuations are computed
 * once per context until the store changes or the recency window moves.
 */
class DictionaryQueryBudgetTest {

    private class CountingStore(
        private val delegate: DictionaryStore,
        private val tracked: Boolean = true
    ) : DictionaryStore by delegate {
        val blacklistChecks = ArrayList<String>()
        val entryLookups = ArrayList<String>()
        var nextWordsCalls = 0

        override fun isBlacklisted(word: String): Boolean {
            blacklistChecks.add(word)
            return delegate.isBlacklisted(word)
        }

        override fun entryOf(word: String): WordEntry? {
            entryLookups.add(word)
            return delegate.entryOf(word)
        }

        override fun nextWords(previousWord: String, limit: Int): List<String> {
            nextWordsCalls++
            return delegate.nextWords(previousWord, limit)
        }

        override fun writeGeneration(): Long =
            if (tracked) delegate.writeGeneration() else DictionaryStore.UNTRACKED_GENERATION
    }

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `bestCorrection checks the blacklist only for candidates within the cost budget`() {
        val backing = InMemoryDictionaryStore()
        backing.putWord(WordEntry("haus", 100L))
        // Far longer than the token: every one of these fails the cost check.
        repeat(30) { backing.putWord(WordEntry("hinterland$it", 50L)) }
        val store = CountingStore(backing)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

        provider.autocorrectFor("hais", null)
        assertEquals(listOf("haus"), store.blacklistChecks.filter { it != "hais" }.distinct())
    }

    @Test
    fun `a blacklisted candidate is still rejected after the reorder`() {
        val backing = InMemoryDictionaryStore()
        backing.putWord(WordEntry("haus", 100L))
        backing.blacklist("haus", BlacklistCategory.USER)
        val provider = DictionarySuggestionProvider(backing, diacriticFolding = Umlaut)

        assertNull(provider.autocorrectFor("hais", null))
    }

    @Test
    fun `a known token scores no candidate beyond the adjacent-key tier`() {
        val backing = InMemoryDictionaryStore()
        backing.putWord(WordEntry("dir", 5L))
        backing.putWord(WordEntry("dur", 10L)) // i/u adjacent: cost 1
        backing.putWord(WordEntry("der", 900_000L)) // i/e not adjacent: cost 2
        val store = CountingStore(backing)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

        assertNull(provider.autocorrectFor("dir", null))
        assertFalse("der" in store.entryLookups)
        assertFalse("der" in store.blacklistChecks)
    }

    @Test
    fun `diacriticRestoration checks the blacklist only for fold-equal candidates`() {
        val backing = InMemoryDictionaryStore()
        backing.putWord(WordEntry("können", 100L))
        repeat(20) { backing.putWord(WordEntry("kanne$it", 50L)) }
        val store = CountingStore(backing)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

        assertEquals("können", provider.diacriticRestoration("konnen", null))
        assertEquals(listOf("können"), store.blacklistChecks.filter { it != "konnen" }.distinct())
    }

    @Test
    fun `continuations are computed once per context until the store changes`() {
        val backing = InMemoryDictionaryStore()
        backing.putWord(WordEntry("Gäste", 100L))
        backing.putWord(WordEntry("Grüße", 100L))
        backing.putBigram("liebe", "Gäste", 50L)
        val store = CountingStore(backing)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

        assertEquals(listOf("Gäste"), provider.nextWordSuggestions("liebe").map { it.word })
        provider.suggestionsFor("g", "liebe", null)
        provider.suggestionsFor("ga", "liebe", null)
        assertEquals(listOf("Gäste"), provider.nextWordSuggestions("liebe").map { it.word })
        assertEquals(1, store.nextWordsCalls)

        backing.learn("Grüße", "liebe")
        assertTrue("Grüße" in provider.nextWordSuggestions("liebe").map { it.word })
        assertEquals(2, store.nextWordsCalls)

        backing.blacklist("Gäste", BlacklistCategory.USER)
        assertFalse("Gäste" in provider.nextWordSuggestions("liebe").map { it.word })
        assertEquals(3, store.nextWordsCalls)
    }

    @Test
    fun `cached continuations expire exactly when a learned bigram leaves its recency window`() {
        var now = 1_000L * day
        val backing = InMemoryDictionaryStore { now }
        backing.putWord(WordEntry("dank", 10L))
        backing.putWord(WordEntry("spaß", 10L))
        backing.putBigram("vielen", "spaß", 120L)
        backing.learn("dank", "vielen")
        val store = CountingStore(backing)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut, now = { now })
        val reference = { DictionarySuggestionProvider(backing, diacriticFolding = Umlaut, now = { now }).nextWordSuggestions("vielen") }

        val fresh = provider.nextWordSuggestions("vielen")
        assertEquals(reference(), fresh)
        now += day
        assertEquals(reference(), provider.nextWordSuggestions("vielen"))
        assertEquals(1, store.nextWordsCalls)

        now += 14 * day // the learned bigram is no longer recent
        val aged = provider.nextWordSuggestions("vielen")
        assertEquals(reference(), aged)
        assertEquals(2, store.nextWordsCalls)
        assertTrue(aged.first { it.word == "dank" }.score < fresh.first { it.word == "dank" }.score)
    }

    @Test
    fun `a store without a write generation is never cached`() {
        val backing = InMemoryDictionaryStore()
        backing.putBigram("liebe", "Gäste", 50L)
        val store = CountingStore(backing, tracked = false)
        val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

        provider.nextWordSuggestions("liebe")
        provider.nextWordSuggestions("liebe")
        assertEquals(2, store.nextWordsCalls)
    }

    @Test
    fun `every write moves the in-memory store's generation`() {
        val backing = InMemoryDictionaryStore()
        val generations = mutableListOf(backing.writeGeneration())
        backing.putWord(WordEntry("a", 1L))
        generations.add(backing.writeGeneration())
        backing.learn("b", "a")
        generations.add(backing.writeGeneration())
        backing.blacklist("b", BlacklistCategory.USER)
        generations.add(backing.writeGeneration())
        backing.isKnownWord("a")
        assertEquals(generations.last(), backing.writeGeneration())
        assertEquals(generations.size, generations.distinct().size)
    }
}
