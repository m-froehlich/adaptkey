// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.credential

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-142 login-field classification. The variation literals below are the bare
 * (class-bit-free) `InputType` values `classify()` actually receives - verified via `javap` against the
 * real `android-35` `InputType.class` - see [LoginFieldDetector]'s own KDoc for the masking bug this
 * corrected (found while implementing D-143's analogous URI-variation check).
 */
class LoginFieldDetectorTest {
    
    @Test
    fun `email variation is classified as email`() {
        assertEquals(LoginFieldKind.EMAIL, LoginFieldDetector.classify(0x20))
    }
    
    @Test
    fun `web email variation is classified as email`() {
        assertEquals(LoginFieldKind.EMAIL, LoginFieldDetector.classify(0xd0))
    }
    
    @Test
    fun `password variation is classified as password`() {
        assertEquals(LoginFieldKind.PASSWORD, LoginFieldDetector.classify(0x80))
    }
    
    @Test
    fun `visible password variation is classified as password`() {
        assertEquals(LoginFieldKind.PASSWORD, LoginFieldDetector.classify(0x90))
    }
    
    @Test
    fun `web password variation is classified as password`() {
        assertEquals(LoginFieldKind.PASSWORD, LoginFieldDetector.classify(0xe0))
    }
    
    @Test
    fun `an ordinary text field with no signal is classified as none`() {
        assertEquals(LoginFieldKind.NONE, LoginFieldDetector.classify(0))
    }
    
    @Test
    fun `classify never produces username - InputType has no variation for it`() {
        // Every variation constant that exists must map to EMAIL, PASSWORD or NONE.
        assertFalse(listOf(0x20, 0xd0, 0x80, 0x90, 0xe0, 0, 0x01, 0x02, 0x03)
            .any { LoginFieldDetector.classify(it) == LoginFieldKind.USERNAME })
    }
    
    @Test
    fun `weakSignalKind matches an English username hint text`() {
        assertEquals(LoginFieldKind.USERNAME, LoginFieldDetector.weakSignalKind("Username", null))
    }
    
    @Test
    fun `weakSignalKind matches a German username hint text case-insensitively`() {
        assertEquals(LoginFieldKind.USERNAME, LoginFieldDetector.weakSignalKind("Bitte Benutzername eingeben", null))
    }
    
    @Test
    fun `weakSignalKind matches the field name when hint text is absent`() {
        assertEquals(LoginFieldKind.USERNAME, LoginFieldDetector.weakSignalKind(null, "login_field"))
    }
    
    @Test
    fun `weakSignalKind matches an English email hint text`() {
        assertEquals(LoginFieldKind.EMAIL, LoginFieldDetector.weakSignalKind("Email address", null))
    }
    
    @Test
    fun `weakSignalKind matches a German email hint text - the finanzen_net_zero case`() {
        // D-142 follow-up: a real device field labelled "E-Mail-Adresse" did not classify() as EMAIL at
        // all (InputType variation not set) - this is the fallback that should catch it instead.
        assertEquals(LoginFieldKind.EMAIL, LoginFieldDetector.weakSignalKind("E-Mail-Adresse", null))
    }
    
    @Test
    fun `weakSignalKind prefers email over username when both keywords are present`() {
        assertEquals(LoginFieldKind.EMAIL, LoginFieldDetector.weakSignalKind("Username or email", null))
    }
    
    @Test
    fun `weakSignalKind is none for an unrelated hint`() {
        assertEquals(LoginFieldKind.NONE, LoginFieldDetector.weakSignalKind("Nachricht eingeben", "message"))
    }
    
    @Test
    fun `weakSignalKind is none when both signals are absent`() {
        assertEquals(LoginFieldKind.NONE, LoginFieldDetector.weakSignalKind(null, null))
    }
    
    // D-650: the one common password-field notion over the RAW InputType - the raw values below are
    // class bits + variation as a real EditorInfo.inputType carries them (text = 0x1, number = 0x2,
    // phone = 0x3), the same masking isPasswordField applies internally that the service's own
    // classify call has always applied.
    
    @Test
    fun `isPasswordField covers the text password variation over the raw input type`() {
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD - the stock password field.
        assertTrue(LoginFieldDetector.isPasswordField(0x1 or 0x80))
    }
    
    @Test
    fun `isPasswordField covers the visible password variation - the user's 2026-12-11 call`() {
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_VISIBLE_PASSWORD - the "show password" checkbox field
        // stays a credential field.
        assertTrue(LoginFieldDetector.isPasswordField(0x1 or 0x90))
    }
    
    @Test
    fun `isPasswordField covers the web password variation over the raw input type`() {
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_WEB_PASSWORD.
        assertTrue(LoginFieldDetector.isPasswordField(0x1 or 0xe0))
    }
    
    @Test
    fun `isPasswordField covers the number password variation - the shared 0xe0 value`() {
        // TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD - a PIN field. Its bare variation value
        // (0xe0) is deliberately shared with WEB_PASSWORD, so the same classify answer covers it.
        assertTrue(LoginFieldDetector.isPasswordField(0x2 or 0xe0))
    }
    
    @Test
    fun `isPasswordField is false for ordinary fields`() {
        // TYPE_CLASS_TEXT (plus caps/auto-correct flags, which sit above the variation mask).
        assertFalse(LoginFieldDetector.isPasswordField(0x1))
        assertFalse(LoginFieldDetector.isPasswordField(0x1 or 0x4000 or 0x8000))
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_EMAIL_ADDRESS.
        assertFalse(LoginFieldDetector.isPasswordField(0x1 or 0x20))
        // TYPE_CLASS_NUMBER (a plain numeric field), TYPE_CLASS_PHONE, and the null type.
        assertFalse(LoginFieldDetector.isPasswordField(0x2))
        assertFalse(LoginFieldDetector.isPasswordField(0x3))
        assertFalse(LoginFieldDetector.isPasswordField(0))
    }
    
    @Test
    fun `isPasswordField agrees with classify for every known variation`() {
        // The one-notion guarantee: isPasswordField(raw) and classify(masked) == PASSWORD can never
        // drift apart - both funnel through classify. Every variation literal the detector knows,
        // plus the no-signal and the class-only cases.
        for (variation in listOf(0x20, 0xd0, 0x80, 0x90, 0xe0, 0, 0x01, 0x02, 0x03)) {
            for (clazz in listOf(0, 0x1, 0x2, 0x3)) {
                val raw = clazz or variation
                assertEquals(
                    LoginFieldDetector.classify(variation) == LoginFieldKind.PASSWORD,
                    LoginFieldDetector.isPasswordField(raw),
                    "raw=0x${Integer.toHexString(raw)}"
                )
            }
        }
    }
}
