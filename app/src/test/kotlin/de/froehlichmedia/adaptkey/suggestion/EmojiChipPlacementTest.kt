// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-682: the place of the emoji chip. */
class EmojiChipPlacementTest {
    
    private val chip = SuggestionController.DisplayItem("🐶", SuggestionController.Kind.EMOJI_CHIP, "🐶")
    
    private fun placed(count: Int, maxSuggestions: Int): String {
        val items = (1..count).map { SuggestionController.DisplayItem("$it", SuggestionController.Kind.NORMAL, "$it") }
        return EmojiChipPlacement.insert(items, chip, maxSuggestions).joinToString(" ") { it.text }
    }
    
    @Test
    fun `the chip stands in third place or at the end of a shorter bar`() {
        assertEquals("🐶", placed(0, 8))
        assertEquals("1 🐶", placed(1, 8))
        assertEquals("1 2 🐶", placed(2, 8))
        assertEquals("1 2 🐶 3 4", placed(4, 8))
    }
    
    @Test
    fun `the last word of a full bar gives way`() {
        assertEquals("1 2 🐶 3 4 5 6 7", placed(8, 8))
        assertEquals("1 2 🐶", placed(3, 3))
        assertEquals("1 2 🐶", placed(4, 3))
    }
}
