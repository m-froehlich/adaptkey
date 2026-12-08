// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The settings root's keyboard-setup row: enabling comes first, then selecting, then nothing. */
class KeyboardSetupTest {
    
    @Test
    fun `not enabled asks to enable`() {
        assertEquals(KeyboardSetupState.ENABLE, KeyboardSetup.state(enabled = false, isDefault = false))
    }
    
    @Test
    fun `not enabled wins even if the default setting names us`() {
        assertEquals(KeyboardSetupState.ENABLE, KeyboardSetup.state(enabled = false, isDefault = true))
    }
    
    @Test
    fun `enabled but not the current keyboard asks to switch`() {
        assertEquals(KeyboardSetupState.SWITCH, KeyboardSetup.state(enabled = true, isDefault = false))
    }
    
    @Test
    fun `enabled and current is done`() {
        assertEquals(KeyboardSetupState.DONE, KeyboardSetup.state(enabled = true, isDefault = true))
    }
}
