// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure accelerating-backspace policy (D-07 / D-31).
 */
class BackspaceRepeatTest {
    
    @Test
    fun `character-wise deletion starts at the moderate start interval`() {
        assertEquals(BackspaceRepeat.CHAR_START_DELAY_MS, BackspaceRepeat.nextDelayMs(0))
    }
    
    @Test
    fun `character-wise deletion accelerates only moderately down to a floor`() {
        var previous = Long.MAX_VALUE
        var reachedFloor = false
        for (chars in 0 until BackspaceRepeat.WORD_MODE_AFTER_CHARS) {
            val delay = BackspaceRepeat.nextDelayMs(chars)
            assertTrue(delay <= previous, "delay must not grow at $chars chars")
            assertTrue(delay >= BackspaceRepeat.CHAR_MIN_DELAY_MS, "delay must never drop below the floor")
            if (delay == BackspaceRepeat.CHAR_MIN_DELAY_MS) {
                reachedFloor = true
            }
            previous = delay
        }
        assertTrue(reachedFloor, "the moderate acceleration reaches the floor before word mode")
    }
    
    @Test
    fun `word-wise deletion uses the slower fixed cadence`() {
        assertEquals(BackspaceRepeat.WORD_DELAY_MS, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS))
        assertEquals(BackspaceRepeat.WORD_DELAY_MS, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS + 40))
    }
    
    @Test
    fun `the word-wise cadence is clearly slower than the fastest character-wise one (D-31)`() {
        assertTrue(BackspaceRepeat.WORD_DELAY_MS > BackspaceRepeat.CHAR_MIN_DELAY_MS)
    }
    
    @Test
    fun `a negative count is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { BackspaceRepeat.nextDelayMs(-1) }
    }
    
    @Test
    fun `deletion stays character-wise below the word threshold`() {
        assertFalse(BackspaceRepeat.deletesWord(0))
        assertFalse(BackspaceRepeat.deletesWord(BackspaceRepeat.WORD_MODE_AFTER_CHARS - 1))
    }
    
    @Test
    fun `deletion switches to word-wise at and beyond the threshold`() {
        assertTrue(BackspaceRepeat.deletesWord(BackspaceRepeat.WORD_MODE_AFTER_CHARS))
        assertTrue(BackspaceRepeat.deletesWord(BackspaceRepeat.WORD_MODE_AFTER_CHARS + 30))
    }
    
    @Test
    fun `the default speed factor reproduces the unscaled timing exactly`() {
        val expected = listOf(150L, 135L, 121L, 109L, 98L, 88L, 79L, 71L, 64L, 58L, 52L, 47L, 45L, 45L, 45L, 45L, 300L)
        val actual = (0..BackspaceRepeat.WORD_MODE_AFTER_CHARS).map { BackspaceRepeat.nextDelayMs(it, 1.0) }
        assertEquals(expected, actual)
        for (chars in 0..40) {
            assertEquals(BackspaceRepeat.nextDelayMs(chars), BackspaceRepeat.nextDelayMs(chars, 1.0))
        }
        assertEquals(BackspaceRepeat.WORD_DELAY_MS, BackspaceRepeat.wordDelayMs(1.0))
    }
    
    @Test
    fun `a faster speed divides the start, floor and word delays`() {
        assertEquals(75L, BackspaceRepeat.nextDelayMs(0, 2.0))
        assertEquals(23L, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS - 1, 2.0))
        assertEquals(150L, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS, 2.0))
        assertEquals(100L, BackspaceRepeat.wordDelayMs(3.0))
    }
    
    @Test
    fun `a slower speed multiplies the start, floor and word delays`() {
        assertEquals(300L, BackspaceRepeat.nextDelayMs(0, 0.5))
        assertEquals(90L, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS - 1, 0.5))
        assertEquals(600L, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS, 0.5))
    }
    
    @Test
    fun `no speed ever produces a tick below the minimum delay`() {
        for (factor in listOf(3.0, 10.0, 100.0)) {
            for (chars in 0..40) {
                assertTrue(BackspaceRepeat.nextDelayMs(chars, factor) >= BackspaceRepeat.MIN_TICK_DELAY_MS)
            }
        }
        assertEquals(BackspaceRepeat.MIN_TICK_DELAY_MS, BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS - 1, 3.0))
    }
    
    @Test
    fun `every selectable speed keeps the curve monotone and word mode slower than the char floor`() {
        for (percent in BackspaceRepeat.SPEED_STEPS_PERCENT) {
            val factor = percent / 100.0
            var previous = Long.MAX_VALUE
            for (chars in 0 until BackspaceRepeat.WORD_MODE_AFTER_CHARS) {
                val delay = BackspaceRepeat.nextDelayMs(chars, factor)
                assertTrue(delay <= previous, "delay must not grow at $chars chars ($percent %)")
                previous = delay
            }
            assertTrue(BackspaceRepeat.nextDelayMs(BackspaceRepeat.WORD_MODE_AFTER_CHARS, factor) > previous)
        }
    }
    
    @Test
    fun `a non-positive speed factor is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { BackspaceRepeat.nextDelayMs(0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { BackspaceRepeat.wordDelayMs(-1.0) }
    }
    
    @Test
    fun `a stored speed resolves to a selectable step with the default as fallback`() {
        assertEquals(BackspaceRepeat.DEFAULT_SPEED_PERCENT, BackspaceRepeat.speedPercentFromKey(null))
        assertEquals(BackspaceRepeat.DEFAULT_SPEED_PERCENT, BackspaceRepeat.speedPercentFromKey("fast"))
        assertEquals(150, BackspaceRepeat.speedPercentFromKey(" 150 "))
        assertEquals(BackspaceRepeat.DEFAULT_SPEED_PERCENT, BackspaceRepeat.speedPercentFromKey("10"))
        assertEquals(BackspaceRepeat.DEFAULT_SPEED_PERCENT, BackspaceRepeat.speedPercentFromKey("1000"))
        assertEquals(BackspaceRepeat.DEFAULT_SPEED_PERCENT, BackspaceRepeat.speedPercentFromKey("120"))
        for (step in BackspaceRepeat.SPEED_STEPS_PERCENT) {
            assertEquals(step, BackspaceRepeat.speedPercentFromKey(step.toString()))
        }
    }
}
