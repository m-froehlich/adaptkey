// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the skin-tone lookup shared by panel and search (D-666, D-703).
 */
class EmojiTonesTest {
    
    private val modifiers = listOf("🏻", "🏼", "🏽", "🏾", "🏿")
    
    @Test
    fun `an emoji gets its variant in the remembered tone`() {
        val tones = EmojiTones(listOf("👋") + modifiers.map { "👋$it" })
        
        assertEquals("👋", tones.inTone("👋", 0))
        assertEquals("👋🏻", tones.inTone("👋", 1))
        assertEquals("👋🏿", tones.inTone("👋", 5))
    }
    
    @Test
    fun `an emoji that shares its first half with the tones is no exception`() {
        val tones = EmojiTones(listOf("🎅") + modifiers.map { "🎅$it" })
        
        assertEquals("🎅🏽", tones.inTone("🎅", 3))
    }
    
    @Test
    fun `the toned form may lack the variation selector`() {
        val tones = EmojiTones(listOf("🖐️") + modifiers.map { "🖐$it" })
        
        assertEquals("🖐🏼", tones.inTone("🖐️", 2))
    }
    
    @Test
    fun `without exactly five variants the base form stays`() {
        val pairs = modifiers.flatMap { first -> modifiers.map { "🧑$first\u200D🤝\u200D🧑$it" } }
        val tones = EmojiTones(listOf("😀", "🧑\u200D🤝\u200D🧑") + pairs)
        
        assertEquals("😀", tones.inTone("😀", 3))
        assertEquals("🧑\u200D🤝\u200D🧑", tones.inTone("🧑\u200D🤝\u200D🧑", 3))
    }
}
