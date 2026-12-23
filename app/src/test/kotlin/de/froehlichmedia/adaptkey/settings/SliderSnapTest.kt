// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * D-685 plan §5: the release snap's pure math - nearest notch with ties up, the range-tail clamp
 * for a max the increment does not reach exactly, and the non-positive-increment passthrough.
 */
class SliderSnapTest {
    
    @Test
    fun `lands on the nearest notch, ties up`() {
        assertEquals(80, AdaptSeekBarPreference.snapToIncrement(84, 80, 600, 10))
        assertEquals(90, AdaptSeekBarPreference.snapToIncrement(85, 80, 600, 10))
        assertEquals(90, AdaptSeekBarPreference.snapToIncrement(87, 80, 600, 10))
    }
    
    @Test
    fun `an exact notch is kept`() {
        assertEquals(200, AdaptSeekBarPreference.snapToIncrement(200, 80, 600, 10))
        assertEquals(80, AdaptSeekBarPreference.snapToIncrement(80, 80, 600, 10))
    }
    
    @Test
    fun `out-of-range values clamp first, a range tail clamps to the max`() {
        assertEquals(80, AdaptSeekBarPreference.snapToIncrement(60, 80, 600, 10))
        assertEquals(600, AdaptSeekBarPreference.snapToIncrement(700, 80, 600, 10))
        // 0..25 with delta 10: 45 rounds to a notch beyond the max - it clamps back to the range.
        assertEquals(25, AdaptSeekBarPreference.snapToIncrement(45, 0, 25, 10))
        assertEquals(20, AdaptSeekBarPreference.snapToIncrement(24, 0, 25, 10))
    }
    
    @Test
    fun `coarse steps snap just the same`() {
        assertEquals(650, AdaptSeekBarPreference.snapToIncrement(650, 200, 800, 50))
        assertEquals(650, AdaptSeekBarPreference.snapToIncrement(660, 200, 800, 50))
        assertEquals(650, AdaptSeekBarPreference.snapToIncrement(640, 200, 800, 50))
        assertEquals(600, AdaptSeekBarPreference.snapToIncrement(620, 200, 800, 50))
    }
    
    @Test
    fun `a non-positive increment passes through, clamped only`() {
        assertEquals(100, AdaptSeekBarPreference.snapToIncrement(150, 0, 100, 0))
        assertEquals(50, AdaptSeekBarPreference.snapToIncrement(50, 0, 100, 0))
    }
}
