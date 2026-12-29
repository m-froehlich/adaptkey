// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the parser of `emoji.tsv` (L-03, D-317, D-703).
 */
class EmojiKeywordParserTest {
    
    private fun parse(raw: String, language: Language = Language.GERMAN) = EmojiKeywordParser.parse(raw.lineSequence(), language)
    
    @Test
    fun `search lines and chip words are read apart from each other`() {
        val index = parse("#emoji\t1\nS\t❤️\trotes herz|herz|Gruß\nC\tgrüße\t👋\n")
        
        assertEquals(listOf(EmojiKeywordIndex.Entry("❤️", listOf("rotes herz", "herz", "gruss"))), index.entries)
        assertEquals(mapOf("grusse" to "👋"), index.chipWords)
    }
    
    @Test
    fun `comments, unknown lines and malformed lines are skipped`() {
        val index = parse("# comment\nX\t😀\tfuture\nS\t😀\nS\t😀\t\nS\t\tname\nS\t😀\t|\n\nS\t😃\tgrinning\tface\nS\t😄\tlachen\r\n")
        
        assertEquals(listOf(EmojiKeywordIndex.Entry("😄", listOf("lachen"))), index.entries)
    }
    
    @Test
    fun `an empty file yields an empty index`() {
        assertEquals(EmojiKeywordIndex(emptyList()), parse(""))
    }
    
    @Test
    fun `Serbian terms are indexed in both scripts`() {
        val entry = parse("S\t🐶\tњушка|љубав|чај", Language.SERBIAN).entries.single()
        
        assertEquals(listOf("њушка", "njuska", "љубав", "ljubav", "чај".let(EmojiSearchText::fold), "caj"), entry.terms)
        assertEquals(2, entry.nameCount)
    }
}
