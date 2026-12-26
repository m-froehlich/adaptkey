// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.glide

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GlideChoiceTest {
    
    private fun candidates(vararg costs: Pair<String, Double>) = costs.map { (word, cost) -> GlideCandidate(word, -cost, cost) }
    
    @Test
    fun `only words of nearly the same shape are compared`() {
        val candidates = candidates("doch" to 20.0, "dich" to 34.0, "dach" to 36.0)
        assertEquals(listOf("doch", "dich"), GlideChoice.closeWords(candidates, 100.0) { false })
        assertEquals(emptyList<String>(), GlideChoice.closeWords(candidates("doch" to 20.0, "dich" to 40.0), 100.0) { false })
        assertEquals(emptyList<String>(), GlideChoice.closeWords(emptyList(), 100.0) { false })
    }
    
    @Test
    fun `a protected word is never replaced, but may win`() {
        val candidates = candidates("Emre" to 20.0, "Ehre" to 21.0)
        assertEquals(emptyList<String>(), GlideChoice.closeWords(candidates, 100.0) { it == "Emre" })
        assertEquals(listOf("Emre", "Ehre"), GlideChoice.closeWords(candidates, 100.0) { it == "Ehre" })
    }
    
    @Test
    fun `another word needs a clear lead`() {
        val words = listOf("doch", "dich", "dach")
        fun better(vararg scores: Float) = GlideChoice.better(words, words.zip(scores.toList()).toMap(), 4f)
        assertEquals("dich", better(-9f, -5f, -8f))
        assertNull(better(-9f, -5.1f, -8f))
        assertNull(better(-3f, -5f, -8f))
    }
    
    @Test
    fun `a word counts in its better spelling`() {
        val words = listOf("Glaube", "Gaube")
        assertEquals(listOf("Glaube", "glaube", "Gaube", "gaube"), GlideChoice.spellings(words))
        assertEquals(listOf("doch"), GlideChoice.spellings(listOf("doch")))
        assertNull(GlideChoice.better(words, mapOf("Glaube" to -12f, "glaube" to -2f, "Gaube" to -7f, "gaube" to -15f), 4f))
    }
}
