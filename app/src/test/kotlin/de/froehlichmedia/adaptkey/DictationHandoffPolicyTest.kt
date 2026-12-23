// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The pure D-686 dictation hand-off decision: zero / one / several enabled voice IMEs. */
class DictationHandoffPolicyTest {
    
    private fun ime(id: String, voice: Boolean) = DictationHandoffPolicy.EnabledIme(id, voice)
    
    @Test
    fun `no enabled voice ime decides the toast and never a switch`() {
        assertEquals(
            DictationHandoffPolicy.Decision.None,
            DictationHandoffPolicy.decide(listOf(ime("com.a/.KeyboardA", false), ime("com.b/.KeyboardB", false)))
        )
        assertEquals(DictationHandoffPolicy.Decision.None, DictationHandoffPolicy.decide(emptyList()))
    }
    
    @Test
    fun `exactly one voice ime switches to it directly`() {
        val decision = DictationHandoffPolicy.decide(
            listOf(ime("com.a/.KeyboardA", false), ime("com.google/.VoiceInput", true), ime("com.b/.KeyboardB", false))
        )
        
        assertEquals(DictationHandoffPolicy.Decision.Direct("com.google/.VoiceInput"), decision)
    }
    
    @Test
    fun `a keyboard ime without voice subtypes never counts as a voice ime`() {
        val decision = DictationHandoffPolicy.decide(listOf(ime("com.a/.KeyboardA", false)))
        
        assertEquals(DictationHandoffPolicy.Decision.None, decision)
    }
    
    @Test
    fun `two voice imes decide the picker`() {
        val decision = DictationHandoffPolicy.decide(
            listOf(ime("com.google/.VoiceInput", true), ime("org.speech/.VoiceTyping", true), ime("com.a/.KeyboardA", false))
        )
        
        assertEquals(DictationHandoffPolicy.Decision.ShowPicker, decision)
    }
}
