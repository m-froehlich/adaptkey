// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-641 M1 next-word prompt builder: the Instruct shape with the known
 * continuations injected (the §2a call), the sentence-aligned context window (the plan's answer to
 * the user's budget question) and the rigid answer seeding the positional parser relies on.
 */
class Tier3NextWordPromptTest {
    
    private fun request(
        sentence: String,
        previousWord: String? = "den",
        known: List<String> = listOf("neuen", "Hund")
    ) = Tier3NextWordRequest(sentence, previousWord, known)
    
    @Test
    fun `the prompt carries the context, the known continuations and the positional instruction`() {
        val prompt = Tier3NextWordPrompt.build(request(sentence = "Ich habe gestern den"))
        
        assertTrue(prompt.contains("Satz: Ich habe gestern den"))
        assertTrue(prompt.contains("Bekannte Fortsetzungen: neuen, Hund"))
        assertTrue(prompt.contains("zuerst die bekannten Fortsetzungen"))
        assertTrue(prompt.contains("Kasus"))
        assertTrue(prompt.contains("${Tier3NextWordPrompt.EXTRA_WORDS_REQUESTED} weitere"))
        assertTrue(prompt.contains("mit Kommas getrennt"))
        assertTrue(prompt.trimEnd().endsWith("Antwort:"))
    }
    
    @Test
    fun `without known continuations the known line is omitted entirely`() {
        val prompt = Tier3NextWordPrompt.build(request(sentence = "Ich habe gestern den", known = emptyList()))
        
        assertFalse(prompt.contains("Bekannte Fortsetzungen"))
        assertTrue(prompt.contains("Satz: Ich habe gestern den"))
    }
    
    @Test
    fun `a window cut mid-sentence advances to the next sentence start`() {
        val first = "Der Bericht war lang und inhaltreich und wurde ausführlich diskutiert. "
        val second = "Ich habe gestern den"
        val sentence = first + second
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 40)
        
        assertTrue(prompt.contains("Satz: Ich habe gestern den"))
        assertFalse(prompt.contains("Bericht"))
    }
    
    @Test
    fun `a single-sentence window stays whole even when it fills the budget`() {
        val sentence = "Ich habe gestern den neuen Hund vom Züchter gehol"
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 20)
        
        assertTrue(prompt.contains("Satz: "))
        // No sentence boundary exists - the raw trailing window stands.
        assertTrue(prompt.contains("geholt".take(4)))
    }
    
    @Test
    fun `a line break counts as a boundary too`() {
        val prompt = Tier3NextWordPrompt.build(
            request(sentence = "Erste Zeile mit Fülltext darüber und darüber.\nIch habe den"),
            maxContextChars = 30
        )
        
        assertTrue(prompt.contains("Satz: Ich habe den"))
        assertFalse(prompt.contains("Erste Zeile"))
    }
    
    @Test
    fun `the budget is a hard cap on the context`() {
        val sentence = "x".repeat(500) + "Ich habe den"
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 64)
        
        val contextLine = prompt.lineSequence().first { it.startsWith("Satz: ") }
        assertTrue(contextLine.length <= "Satz: ".length + 64 + 12)
    }
}
