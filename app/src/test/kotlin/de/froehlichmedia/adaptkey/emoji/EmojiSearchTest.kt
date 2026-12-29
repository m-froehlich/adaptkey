// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the search over several languages (D-703).
 */
class EmojiSearchTest {
    
    private fun index(language: Language, raw: String) = language to EmojiKeywordParser.parse(raw.lineSequence(), language)
    
    /** Every emoji of the samples, as only emoji of the English index are found. */
    private fun english(vararg emoji: String) = index(Language.ENGLISH, emoji.joinToString("\n") { "S\t$it\tzzz" })
    
    private fun german(raw: String, vararg emoji: String) = mapOf(index(Language.GERMAN, raw), english(*emoji))
    
    @Test
    fun `chip word, term, word, start and inside follow each other`() {
        val indexes = german(
            "S\t1\tdoktor\nS\t2\ttorte\nS\t3\tflagge: tor\nS\t4\tnetz|tor\nS\t5\tball\nC\ttor\t5",
            "1", "2", "3", "4", "5"
        )
        
        assertEquals(listOf("5", "4", "3", "2", "1"), EmojiSearch.search("Tor", indexes))
    }
    
    @Test
    fun `within a step the name counts first, then the language, then the dataset order`() {
        val indexes = mapOf(
            index(Language.GERMAN, "S\t1\tx|gift\nS\t2\ty|gift"),
            index(Language.ENGLISH, "S\t3\tz|gift\nS\t2\tq\nS\t1\tq\nS\t4\tgift")
        )
        
        assertEquals(listOf("4", "2", "1", "3"), EmojiSearch.search("gift", indexes))
    }
    
    @Test
    fun `accents, umlauts and case do not matter`() {
        val indexes = mapOf(
            index(Language.GERMAN, "S\t1\tgruß\nS\t2\tmädchen"),
            index(Language.PORTUGUESE, "S\t3\tcoração"),
            index(Language.TURKISH, "S\t4\tışık|istanbul"),
            english("1", "2", "3", "4")
        )
        
        assertEquals(listOf("1"), EmojiSearch.search("GRUSS", indexes))
        assertEquals(listOf("1"), EmojiSearch.search(" Gruß ", indexes))
        assertEquals(listOf("2"), EmojiSearch.search("madchen", indexes))
        assertEquals(listOf("2"), EmojiSearch.search("maedchen", indexes))
        assertEquals(listOf("3"), EmojiSearch.search("coracao", indexes))
        assertEquals(listOf("4"), EmojiSearch.search("ISIK", indexes))
        assertEquals(listOf("4"), EmojiSearch.search("İstanbul", indexes))
    }
    
    @Test
    fun `short queries match no letters inside a word`() {
        val indexes = german("S\t1\tweisheit\nS\t2\tei\nS\t3\teis", "1", "2", "3")
        
        assertEquals(listOf("2", "3"), EmojiSearch.search("ei", indexes))
    }
    
    @Test
    fun `each of several words has to match`() {
        val indexes = german("S\t1\therz|rot\nS\t2\therz|blau\nS\t3\tguten morgen", "1", "2", "3")
        
        assertEquals(listOf("1"), EmojiSearch.search("rot herz", indexes))
        assertEquals(listOf("3"), EmojiSearch.search("guten morgen", indexes))
        assertEquals(listOf("3"), EmojiSearch.search("guten mor", indexes))
        assertTrue(EmojiSearch.search("rot blau", indexes).isEmpty())
    }
    
    @Test
    fun `the base form helps only if the word itself is not found`() {
        val indexes = german("S\t1\tglückwunsch\nS\t2\twunschglückwünsche\nS\t3\tglückwunschkarte", "1", "2", "3")
        val asked = mutableListOf<String>()
        val baseForms = { language: Language, word: String ->
            asked += "$language $word"
            if (language == Language.GERMAN && word == "Glückwünsche") listOf("Glückwunsch") else emptyList()
        }
        
        assertEquals(listOf("1", "2"), EmojiSearch.search("Glückwünsche", indexes, baseForms))
        asked.clear()
        assertEquals(listOf("1", "3", "2"), EmojiSearch.search("glückwunsch", indexes, baseForms))
        assertTrue(asked.isEmpty())
    }
    
    @Test
    fun `Serbian is found in both scripts`() {
        val indexes = mapOf(index(Language.SERBIAN, "S\t1\tсрце"), english("1"))
        
        assertEquals(listOf("1"), EmojiSearch.search("срце", indexes))
        assertEquals(listOf("1"), EmojiSearch.search("srce", indexes))
    }
    
    @Test
    fun `an emoji this app does not know is left out`() {
        assertTrue(EmojiSearch.search("neu", german("S\t9\tneu\nC\tneu\t9", "1")).isEmpty())
    }
    
    @Test
    fun `a blank query, an unknown word and no languages give nothing`() {
        val indexes = german("S\t1\therz", "1")
        
        assertTrue(EmojiSearch.search("  ", indexes).isEmpty())
        assertTrue(EmojiSearch.search("xyz", indexes).isEmpty())
        assertTrue(EmojiSearch.search("herz", emptyMap()).isEmpty())
    }
    
    @Test
    fun `the number of results is limited`() {
        val emoji = (1..150).map { "e$it" }
        val indexes = german(emoji.joinToString("\n") { "S\t$it\tflagge" }, *emoji.toTypedArray())
        
        assertEquals(emoji.take(EmojiSearch.MAX_RESULTS), EmojiSearch.search("flagge", indexes))
    }
}
