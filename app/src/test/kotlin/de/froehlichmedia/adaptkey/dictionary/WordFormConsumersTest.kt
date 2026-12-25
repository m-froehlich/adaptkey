// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.GermanRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-688: what autocorrect, splitting and the learned words make of the form layer, each compared with a store without one. */
class WordFormConsumersTest {
    
    private fun store(forms: Boolean, vararg words: WordEntry) = InMemoryDictionaryStore().apply {
        words.forEach(::putWord)
        if (forms) {
            importForms(WordFormsTest.SAMPLE.reader())
        }
    }
    
    private fun InMemoryDictionaryStore.lemmaOf(word: String): String? = entryOf(word)?.lemma
    
    @Test
    fun `words share a family through any of their forms`() {
        val store = store(true)
        assertTrue(store.shareLexeme("jünger", "Junge"))
        assertTrue(store.shareLexeme("war", "ist"))
        assertFalse(store.shareLexeme("war", "macht"))
        assertFalse(store.shareLexeme("war", "unbekannt"))
        assertFalse(store(false).shareLexeme("war", "ist"))
    }
    
    @Test
    fun `a hardly used homograph and a marked form do not count`() {
        val store = InMemoryDictionaryStore().apply {
            importForms("#forms\t1\nB\t\nB\tNOM;SG\nB\tDAT;SG;*ARCH\nP\t+:1 +e:2\nL\tHau\t0\tN\t*RARE\nL\tTag\t0\tN\t\n".reader())
        }
        assertTrue(store.isUsualForm("tag"))
        assertFalse(store.isUsualForm("Tage"))
        assertFalse(store.isUsualForm("Hau"))
        assertFalse(store.shareLexeme("Hau", "Haue"))
    }
    
    @Test
    fun `a known word is not replaced by a far more frequent one of its family`() {
        val words = arrayOf(WordEntry("jünger", 1L), WordEntry("Junge", 1_000_000L))
        assertTrue(DictionarySuggestionProvider(store(false, *words)).shouldOverrideKnownWord("jünger", "Junge"))
        assertFalse(DictionarySuggestionProvider(store(true, *words)).shouldOverrideKnownWord("jünger", "Junge"))
    }
    
    @Test
    fun `a real form the word list lacks is no typo`() {
        val words = arrayOf(WordEntry("Tagen", 1_000_000L))
        assertEquals("Tagen", DictionarySuggestionProvider(store(false, *words)).autocorrectFor("tages", null))
        assertNull(DictionarySuggestionProvider(store(true, *words)).autocorrectFor("tages", null))
        assertEquals("Tagen", DictionarySuggestionProvider(store(true, *words)).autocorrectFor("tagem", null))
        val blacklisted = store(true, *words).apply { blacklist("tages", BlacklistCategory.USER, BlacklistOrigin.UNKNOWN, 0L) }
        assertEquals("Tagen", DictionarySuggestionProvider(blacklisted).autocorrectFor("tages", null))
    }
    
    @Test
    fun `a real form the word list lacks is not split`() {
        val words = arrayOf(WordEntry("tag", 100_000L), WordEntry("es", 1_000_000L))
        assertNotNull(TokenRepair(store(false, *words), GermanRules).trySplit("tages", emptySet()))
        assertNull(TokenRepair(store(true, *words), GermanRules).trySplit("tages", emptySet()))
    }
    
    @Test
    fun `learned words are linked in both directions where no ending helps`() {
        val formFirst = store(true).apply {
            learn("war", null)
            learn("sein", null)
        }
        assertEquals("sein", formFirst.lemmaOf("war"))
        val baseFirst = store(true).apply {
            learn("sein", null)
            learn("war", null)
        }
        assertEquals("sein", baseFirst.lemmaOf("war"))
        assertNull(baseFirst.lemmaOf("sein"))
    }
    
    @Test
    fun `an ending does not link words the form layer tells apart`() {
        fun learned(forms: Boolean) = store(forms).apply {
            learn("jung", null)
            learn("Junge", null)
        }
        assertEquals("jung", learned(false).lemmaOf("Junge"))
        assertNull(learned(true).lemmaOf("Junge"))
    }
    
    @Test
    fun `words the form layer does not know are still linked by their ending`() {
        val store = store(true).apply {
            learn("Foobar", null)
            learn("Foobars", null)
        }
        assertEquals("foobar", store.lemmaOf("Foobars"))
    }
}
