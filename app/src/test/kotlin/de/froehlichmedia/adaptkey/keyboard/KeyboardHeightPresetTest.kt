// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * D-681: the pure keyboard-height preset resolution - tolerant stored-key parsing (the
 * `BottomInsetMode.fromKey` pattern) and the multiplier contract (1.0 = Normal = today's size).
 */
class KeyboardHeightPresetTest {
    
    @Test
    fun `null, blank and unknown keys fall back to the Normal default`() {
        assertEquals(KeyboardHeightPreset.NORMAL, KeyboardHeightPreset.fromKey(null))
        assertEquals(KeyboardHeightPreset.NORMAL, KeyboardHeightPreset.fromKey(""))
        assertEquals(KeyboardHeightPreset.NORMAL, KeyboardHeightPreset.fromKey("   "))
        assertEquals(KeyboardHeightPreset.NORMAL, KeyboardHeightPreset.fromKey("garbage"))
        assertEquals(KeyboardHeightPreset.DEFAULT, KeyboardHeightPreset.NORMAL)
    }
    
    @Test
    fun `each preset resolves from its own key, case and whitespace tolerant`() {
        for (preset in KeyboardHeightPreset.entries) {
            assertEquals(preset, KeyboardHeightPreset.fromKey(preset.key))
            assertEquals(preset, KeyboardHeightPreset.fromKey(preset.key.uppercase()))
            assertEquals(preset, KeyboardHeightPreset.fromKey("  ${preset.key} "))
        }
    }
    
    @Test
    fun `the multipliers are exactly the plan's 85-100-115 percent steps`() {
        assertEquals(0.85f, KeyboardHeightPreset.COMPACT.multiplier)
        assertEquals(1.0f, KeyboardHeightPreset.NORMAL.multiplier)
        assertEquals(1.15f, KeyboardHeightPreset.TALL.multiplier)
    }
    
    @Test
    fun `the Compact multiplier still fits the extra row's fixed 44 dp inside a letter row`() {
        // The plan's lower bound: the base row is 54 dp and the extra row reveals at a fixed
        // 44 dp (ExtraRowView.ROW_HEIGHT_DP) - at 80 % (43.2 dp) the reveal row would be TALLER
        // than the letter rows it opens over, so Compact must never scale below this margin.
        val compactRowHeightDp = 54f * KeyboardHeightPreset.COMPACT.multiplier
        assertTrue(compactRowHeightDp >= 44f, "Compact row height $compactRowHeightDp dp would not cover the 44 dp extra row")
    }
}
