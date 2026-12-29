// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for the growing sticky zone of Backspace (D-702). */
class StickyBackspaceZoneTest {

    private val zone = StickyBackspaceZone()
    private var now = 10_000L

    private fun backspace(times: Int = 1) {
        repeat(times) {
            now += FAST_MS
            zone.onBackspaceTap(now, WINDOW_MS)
        }
    }

    private fun fraction(isEnter: Boolean = false): Float = zone.fractionFor(isEnter, now + FAST_MS, WINDOW_MS)

    @Test
    fun `it is off before any Backspace, for Enter too`() {
        assertEquals(0f, fraction())
        assertEquals(0f, fraction(isEnter = true))
    }

    @Test
    fun `it is off after one Backspace and grows with every further one up to its maximum`() {
        val fractions = (1..7).map {
            backspace()
            fraction()
        }

        assertEquals(listOf(0f, 0.05f, 0.15f, 0.30f, 0.45f, 0.45f, 0.45f), fractions)
    }

    @Test
    fun `a pause switches it off and the next Backspace starts anew`() {
        backspace(times = 5)
        now += WINDOW_MS + 1

        assertFalse(zone.isOpen(now, WINDOW_MS))
        assertEquals(0f, zone.fractionFor(false, now, WINDOW_MS))
        backspace()
        assertEquals(0f, fraction())
    }

    @Test
    fun `any other key ends the series`() {
        backspace(times = 5)
        zone.onOtherKey()

        assertEquals(0f, fraction())
        assertEquals(0f, fraction(isEnter = true))
        backspace()
        assertEquals(0f, fraction())
    }

    @Test
    fun `redirected taps shrink it until it is off, although they keep the window open`() {
        backspace(times = 7)
        val fractions = (1..4).map {
            now += FAST_MS
            zone.onRedirectedTap(now)
            fraction()
        }

        assertEquals(listOf(0.30f, 0.15f, 0.05f, 0f), fractions)
        assertTrue(zone.isOpen(now + FAST_MS, WINDOW_MS))
    }

    @Test
    fun `a real Backspace after a redirected one lets it grow again`() {
        backspace(times = 5)
        now += FAST_MS
        zone.onRedirectedTap(now)
        backspace()

        assertEquals(0.45f, fraction())
    }

    @Test
    fun `Enter is guarded from the first Backspace on, but not right after a redirected tap`() {
        backspace()
        assertEquals(0.15f, fraction(isEnter = true))

        now += FAST_MS
        zone.onRedirectedTap(now)
        assertEquals(0f, fraction(isEnter = true))
    }

    @Test
    fun `Enter gets the larger share once the series is long enough`() {
        backspace(times = 5)

        assertEquals(0.45f, fraction(isEnter = true))
    }

    @Test
    fun `holding Backspace switches it off except for Enter`() {
        backspace(times = 5)
        now += FAST_MS
        zone.onHoldTick(now)

        assertEquals(0f, fraction())
        assertEquals(0.15f, fraction(isEnter = true))
    }

    companion object {
        private const val WINDOW_MS = 400L
        private const val FAST_MS = 150L
    }
}
