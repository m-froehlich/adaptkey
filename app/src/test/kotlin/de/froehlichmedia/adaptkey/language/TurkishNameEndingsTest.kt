// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.capitalisation.CapitalisationContext
import de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine
import de.froehlichmedia.adaptkey.capitalisation.CapsMode
import de.froehlichmedia.adaptkey.capitalisation.CasingRulesRegistry
import de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.TokenRepair
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.dictionary.WordFormsResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * D-688 (Dictionary Word Forms): Turkish names with an ending after the apostrophe, from recognising them to every place that
 * decides about a word the dictionary does not have.
 */
class TurkishNameEndingsTest {
    
    private val store = InMemoryDictionaryStore().apply {
        putWord(WordEntry("ankara", 16667L, setOf(PartOfSpeech.PROPER_NOUN)))
        putWord(WordEntry("istanbul", 37319L, setOf(PartOfSpeech.PROPER_NOUN)))
        putWord(WordEntry("ankarada", 9000L, setOf(PartOfSpeech.NOUN)))
        putWord(WordEntry("kitap", 5000L, setOf(PartOfSpeech.NOUN)))
        putWord(WordEntry("an", 5000L, setOf(PartOfSpeech.NOUN)))
    }
    private val provider = DictionarySuggestionProvider(store, languageRules = TurkishRules)
    private val context = CapitalisationContext(false, false, CapsMode.NONE, false, null, false)
    
    @Test
    fun `endings follow the last vowel and the last letter`() {
        listOf("ankara'da", "ankara'nın", "ankara'ya", "istanbul'un", "izmir'den", "ahmet'in", "ahmet'te", "gül'ü", "paris'le", "ali'yle").forEach {
            assertTrue(TurkishNameEndings.isNameWithEnding(it), it)
        }
    }
    
    @Test
    fun `more may follow the ending`() {
        listOf("ankara'dakiler", "ankara'daydım", "istanbul'dayken", "ahmet'inki", "sarayı'nda").forEach {
            assertTrue(TurkishNameEndings.isNameWithEnding(it), it)
        }
    }
    
    @Test
    fun `a foreign name follows its pronunciation`() {
        listOf("mary'nin", "stockholm'e", "google'da", "boston'a").forEach {
            assertTrue(TurkishNameEndings.isNameWithEnding(it), it)
        }
        assertEquals(listOf("nin", "ye", "de"), TurkishNameEndings.completions("mary'")?.endings?.take(3))
        assertEquals(listOf("ın", "a", "da"), TurkishNameEndings.completions("hatay'")?.endings?.take(3))
    }
    
    @Test
    fun `what is no ending is not recognised`() {
        listOf("ankara'", "ankara", "'da", "a'da", "ankara'x", "ankara'd'a").forEach {
            assertFalse(TurkishNameEndings.isNameWithEnding(it), it)
        }
    }
    
    @Test
    fun `other languages have no such endings`() {
        assertFalse(GermanRules.isNameWithEnding("ankara'da"))
        assertNull(GermanRules.nameEndings("ankara'"))
    }
    
    @Test
    fun `a name with its ending is neither corrected nor split`() {
        assertEquals("ankarada", DictionarySuggestionProvider(store, languageRules = NoOpLanguageRules).autocorrectFor("ankara'da", null))
        assertNull(provider.autocorrectFor("ankara'da", null))
        assertNull(provider.autocorrectFor("Müller'in", null))
        assertNull(TokenRepair(store, languageRules = TurkishRules).trySplit("an'kitap", emptySet())?.takeIf { TurkishNameEndings.isNameWithEnding("an'kitap") })
    }
    
    @Test
    fun `the endings are offered from the apostrophe on, the most common first`() {
        assertEquals(listOf("ankara'nın", "ankara'ya", "ankara'da"), provider.suggestionsFor("Ankara'", null).map { it.word }.take(3))
        assertEquals(listOf("ankara'da", "ankara'dan", "ankara'daki"), provider.suggestionsFor("Ankara'd", null).map { it.word }.filter { '\'' in it })
    }
    
    @Test
    fun `a capital I belongs to the dotless letter and a dotted one to i`() {
        val words = InMemoryDictionaryStore().apply {
            putWord(WordEntry("ırak", 4000L, setOf(PartOfSpeech.PROPER_NOUN)))
            putWord(WordEntry("orak", 9000L, setOf(PartOfSpeech.NOUN)))
            putWord(WordEntry("istanbul", 37319L, setOf(PartOfSpeech.PROPER_NOUN)))
        }
        for (rules in listOf(TurkishRules, AzerbaijaniRules)) {
            val turkic = DictionarySuggestionProvider(words, languageRules = rules)
            assertTrue(turkic.isKnownWord("Irak") && turkic.isKnownWord("İstanbul"))
            assertEquals(4000L, turkic.frequencyOf("Irak"))
            assertNull(turkic.autocorrectFor("Irak", null))
            assertNull(turkic.autocorrectFor("İstanbul", null))
        }
        assertEquals("orak", DictionarySuggestionProvider(words, languageRules = NoOpLanguageRules).autocorrectFor("Irak", null))
    }
    
    @Test
    fun `an ordinary word gets no endings`() {
        assertTrue(provider.suggestionsFor("kitap'", null).none { '\'' in it.word })
    }
    
    @Test
    fun `the name decides about the capital`() {
        val engine = CapitalisationEngine(store, CasingRulesRegistry.rulesFor(Language.TURKISH))
        assertEquals("Ankara'da", engine.capitalise("ankara'da", context))
        assertEquals("İstanbul'un", engine.capitalise("istanbul'un", context))
        assertEquals("kitap'ta", engine.capitalise("kitap'ta", context))
    }
    
    @Test
    fun `the form layer finds a name with a dotted capital`() {
        val names = InMemoryDictionaryStore().apply {
            importForms("#forms\t1\nB\t\nB\tNOM;SG\nB\tLOC;SG\nP\t+:1 +'da:2\nL\tİstanbul\t0\tPROPN\t\n".reader())
        }
        listOf("istanbul'da", "İstanbul'da").forEach { word ->
            assertEquals("İstanbul", (names.readingsOf(word) as WordFormsResult.Found).forms.single().lexeme.lemma)
        }
    }
}
