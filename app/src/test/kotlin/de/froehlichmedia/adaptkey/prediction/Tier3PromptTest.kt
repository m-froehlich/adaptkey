// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * Unit tests for the tier-3 continuation prompt builder.
 */
class Tier3PromptTest {
    
    private fun request(sentence: String): Tier3Request {
        return Tier3Request("token", null, sentence)
    }
    
    @Test
    fun `a short context is used verbatim`() {
        assertEquals("Guten Morgen, wie", Tier3Prompt.build(request("Guten Morgen, wie")))
    }
    
    @Test
    fun `a long context is capped to the trailing window`() {
        val sentence = "x".repeat(300)
        val prompt = Tier3Prompt.build(request(sentence), maxContextChars = 256)
        assertEquals(256, prompt.length)
        assertEquals("x".repeat(256), prompt)
    }
    
    @Test
    fun `the trailing window keeps the most recent characters`() {
        val prompt = Tier3Prompt.build(request("abcdefgh"), maxContextChars = 3)
        assertEquals("fgh", prompt)
    }
    
    @Test
    fun `a non-positive window is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { Tier3Prompt.build(request("hi"), maxContextChars = 0) }
    }
    
    // ---- The Qwen3 document-shape guard (device rounds 3-4, desktop-verified) -------------
    
    @Test
    fun `a glued multi-line note window collapses to the current line - the refine task too`() {
        // The device round 4 miss: composing "Druc" after "Das Kabel des" on a multi-line note
        // never produced the "Druckers" completion because the refine rode the glued document
        // context and the model echoed. The guard gives the refine the same current-line shape
        // the next-word task got.
        val prompt = Tier3Prompt.build(
            request("Der Anstrich eines grünen\nIch habe den\nDas Kabel des Druc")
        )
        
        assertEquals("Das Kabel des Druc", prompt)
    }
    
    @Test
    fun `a single prose wrap stays whole in the refine window`() {
        val prompt = Tier3Prompt.build(request("Ich habe den Brief gelesen,\nund habe ih"))
        
        assertEquals("Ich habe den Brief gelesen,\nund habe ih", prompt)
    }
}
