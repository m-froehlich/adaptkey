// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.codemode

import de.froehlichmedia.adaptkey.codemode.CodeModePolicy.Field
import de.froehlichmedia.adaptkey.codemode.CodeModePolicy.State
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-729: the rows of the tables in the plan `code-mode.md`, section 4. */
class CodeModePolicyTest {
    
    private val off = State()
    private val forNow = State(manualOn = true)
    private val app = State(appRemembered = true)
    private val appOffHere = State(appRemembered = true, fieldOverrideOff = true)
    
    @Test
    fun `the mode is on by hand or for a remembered app that is not switched off here`() {
        assertFalse(off.effective)
        assertTrue(forNow.effective)
        assertTrue(app.effective)
        assertFalse(appOffHere.effective)
    }
    
    @Test
    fun `code mode switches on for the field only`() {
        assertEquals(forNow, CodeModePolicy.onToggle(off))
        assertEquals(off, CodeModePolicy.onToggle(forNow))
    }
    
    @Test
    fun `code mode switches a remembered app off in this field and on again`() {
        assertEquals(appOffHere, CodeModePolicy.onToggle(app))
        assertEquals(app, CodeModePolicy.onToggle(appOffHere))
    }
    
    @Test
    fun `code mode for this app remembers the app and is on at once`() {
        assertEquals(app, CodeModePolicy.onToggleApp(off))
        assertEquals(app, CodeModePolicy.onToggleApp(forNow))
    }
    
    @Test
    fun `code mode for this app forgets the app and is off at once`() {
        assertEquals(off, CodeModePolicy.onToggleApp(app))
        assertEquals(off, CodeModePolicy.onToggleApp(appOffHere))
    }
    
    @Test
    fun `another field drops what was switched and looks the app up again`() {
        for (state in listOf(off, forNow, app, appOffHere)) {
            assertEquals(off, CodeModePolicy.onFieldStart(state, isSameField = false, appRemembered = false))
            assertEquals(app, CodeModePolicy.onFieldStart(state, isSameField = false, appRemembered = true))
        }
    }
    
    @Test
    fun `the same field keeps what was switched`() {
        assertEquals(forNow, CodeModePolicy.onFieldStart(forNow, isSameField = true, appRemembered = false))
        assertEquals(appOffHere, CodeModePolicy.onFieldStart(appOffHere, isSameField = true, appRemembered = true))
        assertEquals(off, CodeModePolicy.onFieldStart(app, isSameField = true, appRemembered = false), "forgotten in the settings meanwhile")
    }
    
    @Test
    fun `a field is the same after a restart or with the same app and id`() {
        val field = Field("a", 7)
        assertTrue(CodeModePolicy.isSameField(restarting = true, Field("a", 0), Field("a", 0)))
        assertTrue(CodeModePolicy.isSameField(restarting = false, field, Field("a", 7)))
        assertFalse(CodeModePolicy.isSameField(restarting = false, field, Field("a", 8)))
        assertFalse(CodeModePolicy.isSameField(restarting = false, field, Field("b", 7)))
        assertFalse(CodeModePolicy.isSameField(restarting = false, null, field))
        for (id in listOf(0, -1)) {
            assertFalse(CodeModePolicy.isSameField(restarting = false, Field("a", id), Field("a", id)), "id $id")
        }
    }
}
