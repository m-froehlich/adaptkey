// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-641 next-word prompt builder. **Finding 10 (device):** the prompt is the RAW
 * trailing context - the 360M Instruct model ignores instructions and echoes the document, while its
 * raw continuations are exactly the value ("Der Anstrich eines grünen " -> "Tors."). The
 * sentence-aligned context window (the plan's answer to the user's budget question) still applies.
 */
class Tier3NextWordPromptTest {
    
    private fun request(sentence: String) = Tier3NextWordRequest(sentence, previousWord = "den")
    
    @Test
    fun `the prompt is the raw trailing context - no frame, no instruction`() {
        val prompt = Tier3NextWordPrompt.build(request(sentence = "Ich habe gestern den "))
        
        assertEquals("Ich habe gestern den ", prompt)
        assertFalse(prompt.contains("im_start"))
        assertFalse(prompt.contains("Bekannte Fortsetzungen"))
        assertFalse(prompt.contains("Antwort"))
    }
    
    @Test
    fun `the context keeps its trailing space - the continuation starts from there`() {
        val prompt = Tier3NextWordPrompt.build(request(sentence = "Dies ist die Nachricht des "))
        
        assertEquals("Dies ist die Nachricht des ", prompt)
    }
    
    @Test
    fun `a window cut mid-sentence advances to the next sentence start`() {
        val first = "Der Bericht war lang und inhaltreich und wurde ausführlich diskutiert. "
        val second = "Ich habe gestern den "
        val sentence = first + second
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 40)
        
        assertTrue(prompt.startsWith("Ich habe gestern den "))
        assertFalse(prompt.contains("Bericht"))
    }
    
    @Test
    fun `a single-sentence window stays whole even when it fills the budget`() {
        val sentence = "Ich habe gestern den neuen Hund vom Züchter geholte"
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 20)
        
        // No sentence boundary exists - the raw trailing window stands.
        assertEquals("Züchter geholte".takeLast(10), prompt.takeLast(10))
        assertTrue(prompt.contains("geholte".take(4)))
    }
    
    @Test
    fun `a line break counts as a boundary too`() {
        val prompt = Tier3NextWordPrompt.build(
            request(sentence = "Erste Zeile mit Fülltext darüber und darüber.\nIch habe den "),
            maxContextChars = 30
        )
        
        assertTrue(prompt.startsWith("Ich habe den "))
        assertFalse(prompt.contains("Erste Zeile"))
    }
    
    @Test
    fun `the budget is a hard cap on the context`() {
        val sentence = "x".repeat(500) + "Ich habe den "
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence), maxContextChars = 64)
        
        assertEquals(64, prompt.length)
    }
    
    // ---- The D-654 M2 word-end drop riders -----------------------------------------------
    // The next-word LLM request died with the D-654 M2 drop; this builder's only production
    // rider is the cache prime (the service builds the prime's target here). The window
    // contract stays pinned at the pure level - including the DEFAULT budget, which the old
    // provider-level integration pin covered.
    
    @Test
    fun `the default budget caps the window at 256 characters`() {
        val sentence = "y".repeat(400) + "Ich habe gestern den "
        
        val prompt = Tier3NextWordPrompt.build(request(sentence = sentence))
        
        assertTrue(prompt.length <= Tier3NextWordPrompt.DEFAULT_MAX_CONTEXT_CHARS)
        assertTrue(prompt.endsWith("Ich habe gestern den "))
    }
    
    // ---- The Qwen3 document-shape guard (device rounds 3-4, desktop-verified) -------------
    
    @Test
    fun `a glued multi-line note window collapses to the current line`() {
        // The measured echo trigger: the model continues a multi-line DOCUMENT by repeating its
        // lines; the same model answers a single-line context with casus-correct grammar
        // ("Das Kabel des" -> a genitive, desktop-verified). >= 2 breaks => current line only.
        val prompt = Tier3NextWordPrompt.build(
            request(sentence = "Der Anstrich eines grünen\nIch habe den\nDies ist die Nachricht des\nDas Kabel des ")
        )
        
        assertEquals("Das Kabel des ", prompt)
    }
    
    @Test
    fun `a single prose wrap stays a boundary - the aligned cut feeds the wrapped line`() {
        val prompt = Tier3NextWordPrompt.build(
            request(sentence = "Ich habe den Brief gelesen,\nund habe ihn ")
        )
        
        // The sentence-aligned rule counts the wrap as a boundary (pre-existing): the fed
        // context is the post-wrap line, and the document guard has nothing to add for one break.
        assertEquals("und habe ihn ", prompt)
    }
    
    @Test
    fun `the fresh line of a glued note collapses to the empty window`() {
        // The fresh-line moment after a line-break commit on a multi-line note: the aligned
        // window still spans two breaks (the wrap's and the caret's own), the guard collapses to
        // the current line - which is EMPTY. The caller answers empty without any sync (the warm
        // cache survives; the next request's LCP handles the shape change).
        val prompt = Tier3NextWordPrompt.build(
            request(sentence = "Der Anstrich eines grünen\nIch habe den\nDas ist das Werk des\n")
        )
        
        assertEquals("", prompt)
    }
}