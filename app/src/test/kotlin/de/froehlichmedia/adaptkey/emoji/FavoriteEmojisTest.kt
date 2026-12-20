// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure favorites toggle policy (L-03, D-665).
 */
class FavoriteEmojisTest {
    
    @Test
    fun `favoriting an absent emoji adds it at the front`() {
        val result = FavoriteEmojis.toggle(listOf("🐶", "🐱"), "😀")
        
        assertEquals(listOf("😀", "🐶", "🐱"), result)
    }
    
    @Test
    fun `long-pressing an existing favorite removes it and keeps the rest in order`() {
        val result = FavoriteEmojis.toggle(listOf("😀", "🐶", "🐱"), "🐶")
        
        assertEquals(listOf("😀", "🐱"), result)
    }
    
    @Test
    fun `toggle is a round trip`() {
        val favorited = FavoriteEmojis.toggle(listOf("🐶"), "😀")
        val back = FavoriteEmojis.toggle(favorited, "😀")
        
        assertEquals(listOf("🐶"), back)
    }
    
    @Test
    fun `favoriting beyond the cap evicts the oldest silently`() {
        val current = (1..64).map { it.toString() } // 64 entries, newest first
        val result = FavoriteEmojis.toggle(current, "65")
        
        assertEquals(64, result.size)
        assertEquals("65", result.first())
        assertEquals(listOf("65") + (1..63).map { it.toString() }, result)
        assertEquals(false, "64" in result)
    }
    
    @Test
    fun `an empty list favorites its first emoji`() {
        assertEquals(listOf("😀"), FavoriteEmojis.toggle(emptyList(), "😀"))
    }
    
    @Test
    fun `an empty emoji is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { FavoriteEmojis.toggle(emptyList(), "") }
    }
    
    @Test
    fun `a non-positive cap is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { FavoriteEmojis.toggle(emptyList(), "😀", 0) }
    }
    
    @Test
    fun `a duplicate-free list stays duplicate-free through favoriting`() {
        // The panel's list can never hold a duplicate (toggle removes before adding), pinned here
        // so a future re-add-at-front implementation cannot silently regress to one.
        val result = FavoriteEmojis.toggle(listOf("😀", "🐶"), "😀")
        
        assertEquals(listOf("🐶"), result)
    }
}
