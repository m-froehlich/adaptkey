// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SecondLanguageTest {
    
    private val installed = setOf(Language.GERMAN, Language.ENGLISH, Language.FRENCH)
    
    @Test
    fun `without a choice it is English, or another language if English is active`() {
        assertEquals(Language.ENGLISH, SecondLanguage.of(null, installed, Language.GERMAN))
        assertEquals(Language.GERMAN, SecondLanguage.of(null, installed, Language.ENGLISH))
        assertNull(SecondLanguage.of(null, setOf(Language.ENGLISH), Language.ENGLISH))
    }
    
    @Test
    fun `a choice stands, and rests while its language is not installed`() {
        assertEquals(Language.FRENCH, SecondLanguage.of(Language.FRENCH, installed, Language.GERMAN))
        assertNull(SecondLanguage.of(Language.SPANISH, installed, Language.GERMAN))
    }
}
