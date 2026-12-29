// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** D-682: which typed words have an emoji. */
class EmojiChipWordsTest {
    
    private fun words(language: Language, raw: String) = EmojiChipWords.parse(raw.lineSequence(), language)
    
    @Test
    fun `only the whole word counts, in any case`() {
        val words = words(Language.GERMAN, "S\t👋\thallo|grüße\nC\tgrüße\t👋\nC\thund\t🐶")
        
        for (typed in listOf("grüße", "Grüße", "GRÜßE")) {
            assertEquals("👋", words.emojiFor(typed), typed)
        }
        for (typed in listOf("", "grüß", "grusse", "grüßen", "hunde", "hallo")) {
            assertNull(words.emojiFor(typed), typed)
        }
    }
    
    @Test
    fun `capital letters follow the language`() {
        val words = words(Language.TURKISH, "C\tinek\t🐮\nC\tışık\t💡")
        
        assertEquals("🐮", words.emojiFor("İnek"))
        assertEquals("💡", words.emojiFor("Işık"))
    }
    
    @Test
    fun `Serbian is found in both scripts`() {
        val words = words(Language.SERBIAN, "C\tљубав\t❤️")
        
        assertEquals("❤️", words.emojiFor("Љубав"))
        assertEquals("❤️", words.emojiFor("ljubav"))
    }
    
    @Test
    fun `all apostrophes are the same`() {
        assertEquals("🎁", words(Language.UZBEK, "C\tsovgʻa\t🎁").emojiFor("sovg'a"))
    }
    
    @Test
    fun `unusable lines are skipped`() {
        val words = words(Language.GERMAN, "C\thund\nC\t\t🐶\nC\tkatze\t\nX\tmaus\t🐭\nC\tigel\t🦔\r")
        
        assertEquals("🦔", words.emojiFor("igel"))
        for (typed in listOf("hund", "katze", "maus")) {
            assertNull(words.emojiFor(typed), typed)
        }
    }
    
    @Test
    fun `behind a finished word exactly one space may stand`() {
        val words = words(Language.GERMAN, "C\thund\t🐶")
        
        for (text in listOf("Hund ", "Der Hund ", "(Hund ", "ja\nHund ")) {
            assertEquals("🐶", words.emojiBehind(text), text)
        }
        for (text in listOf("", " ", "Hund", "Hund  ", "Hund. ", "Hund 🐶", "Hund 🐶 ", "Hund\n", "Wach-Hund ", "x@Hund ", "Schäferhund ")) {
            assertNull(words.emojiBehind(text), text)
        }
    }
}
