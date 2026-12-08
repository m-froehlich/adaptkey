// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Unit tests for [ApostropheKeyMode]: stored-value parsing and the per-layout resolution the view uses. */
class ApostropheKeyModeTest {
    
    private fun List<Key>.hasApostrophe(): Boolean = any { it.code == KeyCode.CHAR && it.char == '\'' }
    
    private fun qwertyMiddleRow(mode: ApostropheKeyMode): List<Key> {
        return KeyboardLayout.rows(qwerty = true, showApostropheKey = mode.showsKey(LayoutKind.LATIN_QWERTY))[2]
    }
    
    @Test
    fun `fromKey parses the stored values and falls back to the default`() {
        assertEquals(ApostropheKeyMode.NEVER, ApostropheKeyMode.fromKey("never"))
        assertEquals(ApostropheKeyMode.ENGLISH_ONLY, ApostropheKeyMode.fromKey("english_only"))
        assertEquals(ApostropheKeyMode.ALL, ApostropheKeyMode.fromKey(" ALL "))
        assertEquals(ApostropheKeyMode.DEFAULT, ApostropheKeyMode.fromKey(null))
        assertEquals(ApostropheKeyMode.DEFAULT, ApostropheKeyMode.fromKey("bogus"))
    }
    
    @Test
    fun `English only shows the key on QWERTY alone`() {
        assertTrue(ApostropheKeyMode.ENGLISH_ONLY.showsKey(LayoutKind.LATIN_QWERTY))
        assertFalse(ApostropheKeyMode.ENGLISH_ONLY.showsKey(LayoutKind.LATIN_QWERTZ))
        assertFalse(ApostropheKeyMode.ENGLISH_ONLY.showsKey(LayoutKind.LATIN_AZERTY))
    }
    
    @Test
    fun `All shows the key and Never hides it on every Latin geometry with the key`() {
        for (kind in listOf(LayoutKind.LATIN_QWERTY, LayoutKind.LATIN_QWERTZ, LayoutKind.LATIN_AZERTY)) {
            assertTrue(ApostropheKeyMode.ALL.showsKey(kind), "$kind")
            assertFalse(ApostropheKeyMode.NEVER.showsKey(kind), "$kind")
        }
    }
    
    @Test
    fun `English QWERTY has the key by default and loses it with Never`() {
        assertTrue(qwertyMiddleRow(ApostropheKeyMode.DEFAULT).hasApostrophe())
        val without = qwertyMiddleRow(ApostropheKeyMode.NEVER)
        assertFalse(without.hasApostrophe())
        assertEquals("asdfghjkl", without.filter { it.code == KeyCode.CHAR }.joinToString("") { it.char.toString() })
    }
    
    @Test
    fun `QWERTZ and AZERTY get the key only with All`() {
        for (mode in ApostropheKeyMode.entries) {
            val expected = mode == ApostropheKeyMode.ALL
            val qwertz = KeyboardLayout.rows(qwerty = false, showApostropheKey = mode.showsKey(LayoutKind.LATIN_QWERTZ))[2]
            val azerty = AzertyLayout.rows(showApostropheKey = mode.showsKey(LayoutKind.LATIN_AZERTY))[2]
            assertEquals(expected, qwertz.hasApostrophe(), "QWERTZ $mode")
            assertEquals(expected, azerty.hasApostrophe(), "AZERTY $mode")
        }
    }
}
