// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.diagnostics

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins [DiagnosticLog]'s D-675 incognito suppression - the sink-level gate the first D-675 cut
 * missed: the keyboard body's and the suggestion bar's touch-stream lines consult
 * [DiagnosticLog.active] and [DiagnosticLog.record] directly (D-655/D-631, surface-facts rationale,
 * outside the service's diag() choke point), so the suppression has to stand at the recorder itself
 * to make the switch cover the whole line stream. Robolectric for [SystemClock] in [record].
 *
 * The singleton carries state across tests, so every test sets its own configuration explicitly and
 * the reset restores the defaults afterwards.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DiagnosticLogRoboTest {
    
    @Before
    fun reset() {
        DiagnosticLog.enabled = false
        DiagnosticLog.debugBuild = false
        DiagnosticLog.incognitoSuppressed = false
        DiagnosticLog.clear()
    }
    
    @After
    fun tearDown() {
        reset()
    }
    
    private fun lastEntryMessage(): String? = DiagnosticLog.snapshot().lastOrNull()?.message
    
    @Test
    fun `enabled recording stores a line`() {
        DiagnosticLog.enabled = true
        DiagnosticLog.incognitoSuppressed = false
        DiagnosticLog.record("[AdaptKey] ordinary line")
        assertEquals("[AdaptKey] ordinary line", lastEntryMessage())
    }
    
    @Test
    fun `D-675 suppression drops the line even with recording on`() {
        DiagnosticLog.enabled = true
        DiagnosticLog.incognitoSuppressed = true
        DiagnosticLog.record("[AdaptKeyTouch] incognito touch line")
        assertTrue(DiagnosticLog.snapshot().isEmpty())
    }
    
    @Test
    fun `D-675 suppression closes active even in a debug build`() {
        DiagnosticLog.debugBuild = true
        DiagnosticLog.enabled = false
        DiagnosticLog.incognitoSuppressed = true
        assertFalse(DiagnosticLog.active)
        DiagnosticLog.incognitoSuppressed = false
        assertTrue(DiagnosticLog.active)
    }
    
    @Test
    fun `lifting the suppression restores recording mid-session`() {
        DiagnosticLog.enabled = true
        DiagnosticLog.incognitoSuppressed = true
        DiagnosticLog.record("[AdaptKey] while suppressed")
        assertTrue(DiagnosticLog.snapshot().isEmpty())
        DiagnosticLog.incognitoSuppressed = false
        DiagnosticLog.record("[AdaptKey] after the field changed back")
        assertEquals("[AdaptKey] after the field changed back", lastEntryMessage())
    }
    
    @Test
    fun `suppression standing does not discard what ordinary fields already recorded`() {
        DiagnosticLog.enabled = true
        DiagnosticLog.incognitoSuppressed = false
        DiagnosticLog.record("[AdaptKey] ordinary field line")
        DiagnosticLog.incognitoSuppressed = true
        // The suppression pauses the recording - it does not retroactively clear the log (a D-651-style
        // honesty rule: already-recorded ordinary-field lines are not identifiable as anything to purge).
        assertEquals("[AdaptKey] ordinary field line", DiagnosticLog.snapshot().last().message)
        DiagnosticLog.record("[AdaptKeyTouch] incognito line still dropped")
        assertEquals("[AdaptKey] ordinary field line", DiagnosticLog.snapshot().last().message)
    }
}
