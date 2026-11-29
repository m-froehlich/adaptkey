// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * D-603: the next-word window dedups fold-variant duplicates to one slot. The learned overlay and
 * the bundled rows are the same candidate at different surfaces (a learned "Der" over the bundled
 * "der" row, "Gäste"/"Gaste", trigram path vs. bigram path) - before the fix each surface burned
 * its own window slot, and on a real device with months of history that floods the window with
 * die/Der + in/In + das/Das-style pairs while the genuinely next-ranked bundled candidate falls out
 * (History §593's device reading; the user's call to soften the both-surfaces rule for this window:
 * once an n-gram exists for one surface, only that surface is offered - the higher-scoring surface
 * wins and keeps its word). Chip typing keeps its own surface rules (S-02/D-196 untouched).
 *
 * The fold-variant pair ("Gäste" vs. "Gaste": distinct wkeys, identical after `Umlaut.fold`) is the
 * deterministic in-store stand-in for the device's learned-vs-bundled case duplicates - same dedup
 * code path (`DictionarySuggestionProvider.orderedContinuations`), same fold comparison.
 */
class NextwordWindowDedupTest {

    private fun store(): InMemoryDictionaryStore {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("Gäste", 5870, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("Gaste", 900, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("toll", 2500, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "Gäste", 5870)
        store.putBigram("wie", "Gaste", 900)
        store.putBigram("wie", "toll", 2500)
        return store
    }

    private fun provider(store: InMemoryDictionaryStore) = DictionarySuggestionProvider(
        store,
        languageRules = GermanRules,
        diacriticFolding = Umlaut,
    )

    @Test
    fun `fold-variant continuations share one window slot`() {
        val list = provider(store()).nextWordSuggestions("wie", null)
        val folded = list.map { Umlaut.fold(it.word.lowercase()) }
        assertEquals(folded.size, folded.toSet().size, "duplicate fold-variants in the window: $list")
        assertFalse(list.any { it.word == "Gaste" }, "the losing surface must not surface: $list")
    }

    @Test
    fun `the higher scoring surface keeps its word and the freed slot goes to the next candidate`() {
        val list = provider(store()).nextWordSuggestions("wie", null)
        assertEquals("Gäste", list.first().word)
        assertEquals("toll", list[1].word)
    }

    @Test
    fun `next-word surfaces resolve to the bundled casing, not the typed learned casing`() {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("der", 3078, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "der", 3078)
        // D-264: the learned entry keeps the casing actually typed (a sentence-start "Der")
        store.learn("Der", "wie", null, seedFrequency = 0, categoryHint = null)
        val list = provider(store).nextWordSuggestions("wie", null)
        assertFalse(
            list.any { it.word == "Der" },
            "the typed learned casing must not surface in the next-word window: $list"
        )
        assertTrue(
            list.any { it.word == "der" },
            "the bundled dictionary's own spelling surfaces: $list"
        )
    }

    @Test
    fun `a mature learned set cannot starve the bundled continuations out of the window`() {
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("wie", 50000, setOf(PartOfSpeech.OTHER)))
        store.putWord(WordEntry("geht's", 2400, setOf(PartOfSpeech.OTHER)))
        store.putBigram("wie", "geht's", 2400)
        // a mature device: 15 learned wie-continuations (>= the 12-candidate window), none of them geht's
        repeat(15) { i ->
            val w = "word$i"
            store.putWord(WordEntry(w, 100, setOf(PartOfSpeech.OTHER)))
            store.learn(w, "wie", null, seedFrequency = 0, categoryHint = null)
        }
        val list = provider(store).nextWordSuggestions("wie", null)
        assertTrue(
            list.any { it.word == "geht's" },
            "bundled wie->geht's starved out of the window by the learned set: $list"
        )
        assertEquals(
            "geht's", list.first().word,
            "bundled 2400 must outrank the learned-boost shares in the score merge: $list"
        )
    }
}
