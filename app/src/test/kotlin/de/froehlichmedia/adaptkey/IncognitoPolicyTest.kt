// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-669 incognito decision ([IncognitoPolicy]) - the flag decode and the extra
 * row toggle's state machine the service's `onStartInput` and toggle handler share.
 *
 * The flag constant is verified against the real SDK (javap, android-35:
 * `IME_FLAG_NO_PERSONALIZED_LEARNING = 16777216 = 1 << 24`); the decode tests pin both the true
 * constant's behaviour and its non-confusion with the neighbouring enter-action flag (G-07) and the
 * NO_SUGGESTIONS input-type flag, which the platform doc says an IME with a distinct
 * personalized-learning concept must keep apart (D-669's own interpretation section).
 */
class IncognitoPolicyTest {
    
    // The real constant's value, as javap reports it - the tests must not derive it from the
    // policy's own private literal, or a silently edited literal would pass its own decode test.
    private val verifiedFlag = 16777216
    
    @Test
    fun `the platform flag is detected from the raw imeOptions`() {
        assertTrue(IncognitoPolicy.isFlagged(verifiedFlag))
        assertTrue(IncognitoPolicy.isFlagged(verifiedFlag or 0x1)) // plus an action id, as real editors send
    }
    
    @Test
    fun `ordinary imeOptions do not trip the flag`() {
        assertFalse(IncognitoPolicy.isFlagged(0))
        assertFalse(IncognitoPolicy.isFlagged(0x1)) // an action id alone
    }
    
    @Test
    fun `the enter-action flag (G-07) and the NO_SUGGESTIONS input-type bit never trip the decode`() {
        // IME_FLAG_NO_ENTER_ACTION = 1 << 30 (javap: 1073741824) - the only other flag AdaptKey reads.
        assertFalse(IncognitoPolicy.isFlagged(1073741824))
        // TYPE_TEXT_FLAG_NO_SUGGESTIONS = 0x1000, an inputType bit - a different Int entirely, but the
        // non-confusion is the interpretation's whole point, so it is pinned here too.
        assertFalse(IncognitoPolicy.isFlagged(0x1000))
    }
    
    @Test
    fun `a new field clears the per-field override and re-decodes the flag`() {
        val state = IncognitoPolicy.forNewField(sessionOn = false, imeOptions = verifiedFlag)
        assertFalse(state.fieldOverrideOff)
        assertTrue(state.flagged)
        assertTrue(state.effective)
        // The session survives the field change; an unflagged field is not incognito by itself.
        assertTrue(IncognitoPolicy.forNewField(sessionOn = true, imeOptions = 0).effective)
        assertFalse(IncognitoPolicy.forNewField(sessionOn = false, imeOptions = 0).effective)
    }
    
    @Test
    fun `an effective mode pins the row, except in the app's own flagged field`() {
        val flagged = IncognitoPolicy.State(sessionOn = false, fieldOverrideOff = false, flagged = true)
        assertTrue(IncognitoPolicy.pinsRow(flagged, ownField = false))
        assertFalse(IncognitoPolicy.pinsRow(flagged, ownField = true))
        // A manual session pins everywhere, whether or not the field is flagged.
        assertTrue(IncognitoPolicy.pinsRow(flagged.copy(sessionOn = true), ownField = true))
        assertTrue(IncognitoPolicy.pinsRow(flagged.copy(sessionOn = true, flagged = false), ownField = true))
        // Without an effective mode nothing is pinned.
        assertFalse(IncognitoPolicy.pinsRow(flagged.copy(fieldOverrideOff = true), ownField = false))
        assertFalse(IncognitoPolicy.pinsRow(flagged.copy(flagged = false), ownField = false))
    }
    
    @Test
    fun `the session wins over a per-field override`() {
        val state = IncognitoPolicy.State(
            sessionOn = true, fieldOverrideOff = true, flagged = true
        )
        assertTrue(state.effective)
    }
    
    @Test
    fun `tap on an unflagged field starts the session - the row pins`() {
        val state = IncognitoPolicy.onToggle(IncognitoPolicy.State(sessionOn = false, fieldOverrideOff = false, flagged = false))
        assertTrue(state.sessionOn)
        assertTrue(state.effective)
    }
    
    @Test
    fun `tap on an unflagged field with the session on ends it`() {
        val state = IncognitoPolicy.onToggle(IncognitoPolicy.State(sessionOn = true, fieldOverrideOff = false, flagged = false))
        assertFalse(state.sessionOn)
        assertFalse(state.effective)
    }
    
    @Test
    fun `tap on a flag-pressed field sets the per-field override - this field only`() {
        val state = IncognitoPolicy.onToggle(IncognitoPolicy.State(sessionOn = false, fieldOverrideOff = false, flagged = true))
        assertFalse(state.sessionOn)
        assertTrue(state.fieldOverrideOff)
        assertFalse(state.effective)
    }
    
    @Test
    fun `tap on an overridden field clears the override - pressed again`() {
        val state = IncognitoPolicy.onToggle(IncognitoPolicy.State(sessionOn = false, fieldOverrideOff = true, flagged = true))
        assertFalse(state.fieldOverrideOff)
        assertTrue(state.effective)
    }
    
    @Test
    fun `tap on a flagged field with the session on ends the session and holds the field off`() {
        val state = IncognitoPolicy.onToggle(IncognitoPolicy.State(sessionOn = true, fieldOverrideOff = false, flagged = true))
        assertFalse(state.sessionOn)
        assertTrue(state.fieldOverrideOff)
        assertFalse(state.effective)
    }
    
    @Test
    fun `the toggle is an involution on the unflagged paths`() {
        val on = IncognitoPolicy.onToggle(IncognitoPolicy.State(false, false, false))
        val off = IncognitoPolicy.onToggle(on)
        assertEquals(IncognitoPolicy.State(false, false, false), off)
    }
}
