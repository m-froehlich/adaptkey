// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContactNameDictionaryStoreTest {

    private val base = InMemoryDictionaryStore()
    private val lexicon = ContactNameLexicon()
    private val store = ContactNameDictionaryStore(base, lexicon)
    private val provider = DictionarySuggestionProvider(store, diacriticFolding = Umlaut)

    private fun names(vararg names: String) {
        lexicon.index = ContactNameIndex.of(names.asList())
    }

    @Test
    fun `a contact name unknown to the dictionary is completed for its prefix in its own casing`() {
        base.putWord(WordEntry("sagen", 1000L))
        base.putWord(WordEntry("Sache", 800L))
        names("Sabine", "McAllister")

        assertEquals("Sabine", provider.suggestionsFor("sabi", null).first().word)
        assertTrue(provider.suggestionsFor("sab", null).any { it.word == "Sabine" })
        assertEquals("McAllister", provider.suggestionsFor("mcal", null).first().word)
        assertTrue(provider.isKnownWord("sabine"))
        assertEquals(setOf(PartOfSpeech.PROPER_NOUN), store.partsOfSpeech("Sabine"))
    }

    @Test
    fun `a contact name is not autocorrected to a frequent neighbour`() {
        base.putWord(WordEntry("Malts", 500_000L))
        assertEquals("Malts", provider.autocorrectFor("malte", null))

        names("Malte")
        assertNull(provider.autocorrectFor("malte", null))
        assertNull(provider.autocorrectFor("Malte", null))
        assertFalse(provider.shouldOverrideKnownWord("malte", "Malts"))
    }

    @Test
    fun `a glide stroke reaches contact names, each one once`() {
        base.putWord(WordEntry("Sabine", 47L))
        base.putWord(WordEntry("sagen", 1000L))
        names("Sabine", "Simone", "Sandra")

        assertEquals(listOf("Sabine", "Simone"), store.wordsBetween(setOf('s'), setOf('e')).map { it.word }.sorted())
    }

    @Test
    fun `a near miss of a contact name is offered the name`() {
        base.putWord(WordEntry("sagen", 1000L))
        names("Sabine")

        assertTrue(provider.suggestionsFor("sabune", null).any { it.word == "Sabine" })
    }

    @Test
    fun `a name the dictionary already knows keeps the dictionary entry`() {
        base.putWord(WordEntry("Sabine", 47L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        names("SABINE")

        assertEquals(47L, store.frequencyOf("sabine"))
        assertEquals(setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN), store.partsOfSpeech("sabine"))
        assertEquals(listOf("Sabine"), store.unigramsByPrefix("sab", 10).map { it.word })
    }

    @Test
    fun `names live only in memory - nothing reaches the underlying store, clearing forgets them`() {
        names("Sabine")
        assertTrue(store.isKnownWord("Sabine"))
        assertFalse(base.isKnownWord("Sabine"))
        assertTrue(base.learnedWords().isEmpty())

        lexicon.index = ContactNameIndex.EMPTY
        assertFalse(provider.isKnownWord("sabine"))
        assertTrue(provider.suggestionsFor("sabi", null).isEmpty())
    }

    @Test
    fun `an empty lexicon is a pass-through`() {
        base.putWord(WordEntry("sagen", 1000L))
        val direct = base.unigramsByPrefix("sa", 10)
        assertEquals(direct, store.unigramsByPrefix("sa", 10))
        val candidates = base.correctionCandidates("sagn", setOf('s'))
        assertEquals(candidates, store.correctionCandidates("sagn", setOf('s')))
    }

    @Test
    fun `a name learned or forgotten later is seen live - no duplicate, no loss`() {
        names("Malte")
        store.prewarm()
        base.learn("Malte", null, null)
        assertEquals(listOf("Malte"), store.unigramsByPrefix("mal", 10).map { it.word })
        assertEquals(listOf("Malte"), store.correctionCandidates("malre", setOf('m')).filter { it.equals("malte", true) })

        base.forget("Malte")
        assertEquals(listOf("Malte"), store.unigramsByPrefix("mal", 10).map { it.word })
        assertEquals(ContactNameDictionaryStore.NAME_FREQUENCY, store.frequencyOf("malte"))
    }

    @Test
    fun `a bundled name is not added twice once resolved, even beyond the delegate's limit`() {
        base.putWord(WordEntry("sabine", 5L))
        base.putWord(WordEntry("sache", 800L))
        names("Sabine")
        store.prewarm()

        assertEquals(listOf("sache"), store.unigramsByPrefix("sa", 1).map { it.word })
        assertEquals(5L, store.frequencyOf("Sabine"))
        assertEquals("sabine", store.learnedCasingOf("Sabine"))
    }

    @Test
    fun `a contact-only name is never split by token repair`() {
        base.putWord(WordEntry("rose", 10L))
        base.putWord(WordEntry("marie", 10L))
        assertEquals("rose", TokenRepair(base, diacriticFolding = Umlaut).trySplit("rosemarie", emptySet())?.left)

        names("Rosemarie")
        assertNull(TokenRepair(store, diacriticFolding = Umlaut).trySplit("rosemarie", emptySet()))
    }

    @Test
    fun `a blacklisted name is no longer suggested or known`() {
        names("Sabine")
        base.blacklist("Sabine", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 0L)

        assertFalse(provider.isKnownWord("sabine"))
        assertTrue(provider.suggestionsFor("sabi", null).none { it.word == "Sabine" })
    }

    @Test
    fun `a contact-only name is never learning context, a dictionary word is`() {
        base.putWord(WordEntry("Sabine", 47L))
        names("Malte", "Sabine")

        assertTrue(lexicon.isNameOnly("malte", base))
        assertFalse(lexicon.isNameOnly("Sabine", base))
        assertNull(lexicon.learningContext("Malte", base))
        assertEquals("Sabine", lexicon.learningContext("Sabine", base))
        assertEquals("kommt", lexicon.learningContext("kommt", base))
        assertNull(lexicon.learningContext(null, base))
    }
}
