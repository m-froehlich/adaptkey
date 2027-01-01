// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.snippet

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnippetTest {
    
    @Test
    fun `a shortcut is one word that starts with a letter`() {
        for (valid in listOf("adr", "ab", "adr2", "my_adr", "größe", "διε", "a".repeat(24))) {
            assertTrue(Snippet.isValidShortcut(valid), valid)
        }
        for (invalid in listOf("", "a", "2fa", "_adr", "my-adr", "my adr", "adr.", "a".repeat(25))) {
            assertFalse(Snippet.isValidShortcut(invalid), invalid)
        }
    }
    
    @Test
    fun `a text needs content and has a limit`() {
        assertTrue(Snippet.isValidExpansion("x"))
        assertTrue(Snippet.isValidExpansion("x".repeat(500)))
        assertFalse(Snippet.isValidExpansion("x".repeat(501)))
        assertFalse(Snippet.isValidExpansion(" \n"))
    }
    
    @Test
    fun `the preview is the first line, shortened`() {
        assertEquals("Main Street 1", Snippet("adr", "\n Main Street 1\nSpringfield", 0L, 0L).preview)
        val long = Snippet("adr", "x".repeat(100), 0L, 0L).preview
        assertTrue(long.length < 30 && long.endsWith("…"), long)
    }
    
    @Test
    fun `the chip shows the start of the text and whether there is more`() {
        fun label(expansion: String) = Snippet("adr", expansion, 0L, 0L).chipLabel
        assertEquals("✎ Viele Grüße", label("Viele Grüße"))
        assertEquals("✎ Viele Grüße", label("Viele  Grüße\n"))
        assertEquals("✎ Hauptstraße 1…", label("Hauptstraße 1\n12345 Berlin"))
        assertEquals("✎ Mit freundlichen…", label("Mit freundlichen Grüßen"))
        assertEquals("✎ sechzehn Zeichen", label("sechzehn Zeichen"))
        assertEquals("✎ https://example.…", label("https://example.com/a/long/path"))
        assertEquals("✎ a Donaudampfschi…", label("a Donaudampfschifffahrt"))
        assertEquals("✎ 123456789012345…", label("123456789012345🐶🐶"))
    }
}
