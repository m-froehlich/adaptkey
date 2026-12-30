// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClipboardCapturePolicyTest {
    
    private val field = ClipboardCapturePolicy.Field(isActive = true, isPassword = false, isIncognito = false, isIncognitoSession = false)
    private val clip = ClipboardCapturePolicy.Clip(isText = true, isReference = false, isSensitive = false)
    
    @Test
    fun `an ordinary field and no field at all let a clip in`() {
        assertTrue(ClipboardCapturePolicy.mayCapture(field))
        assertTrue(ClipboardCapturePolicy.mayCapture(field.copy(isActive = false)))
    }
    
    @Test
    fun `a password field keeps the clipboard unread only while it is active`() {
        val password = field.copy(isPassword = true)
        assertFalse(ClipboardCapturePolicy.mayRead(password))
        assertFalse(ClipboardCapturePolicy.mayCapture(password))
        assertTrue(ClipboardCapturePolicy.mayRead(password.copy(isActive = false)))
        assertTrue(ClipboardCapturePolicy.mayCapture(password.copy(isActive = false)))
    }
    
    @Test
    fun `an incognito field keeps clips out while it is active, but its chips stay`() {
        val incognito = field.copy(isIncognito = true)
        assertTrue(ClipboardCapturePolicy.mayRead(incognito))
        assertFalse(ClipboardCapturePolicy.mayCapture(incognito))
        assertTrue(ClipboardCapturePolicy.mayCapture(incognito.copy(isActive = false)))
    }
    
    @Test
    fun `incognito switched on by the user counts without a field too`() {
        assertFalse(ClipboardCapturePolicy.mayCapture(field.copy(isActive = false, isIncognito = true, isIncognitoSession = true)))
    }
    
    @Test
    fun `only readable text of a reasonable length is remembered`() {
        assertTrue(ClipboardCapturePolicy.accepts(clip, "text"))
        assertTrue(ClipboardCapturePolicy.accepts(clip, "x".repeat(ClipboardHistory.MAX_LENGTH)))
        assertFalse(ClipboardCapturePolicy.accepts(clip, "x".repeat(ClipboardHistory.MAX_LENGTH + 1)))
        assertFalse(ClipboardCapturePolicy.accepts(clip, null))
        assertFalse(ClipboardCapturePolicy.accepts(clip, " \n"))
    }
    
    @Test
    fun `sensitive clips, files and other types stay out`() {
        assertFalse(ClipboardCapturePolicy.accepts(clip.copy(isSensitive = true), "text"))
        assertFalse(ClipboardCapturePolicy.accepts(clip.copy(isReference = true), "text"))
        assertFalse(ClipboardCapturePolicy.accepts(clip.copy(isText = false), "text"))
    }
}
