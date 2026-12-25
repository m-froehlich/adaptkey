// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-648 / D-694: which words the bar draws in amber, and from which letter on. */
class Tier3OriginMarkingTest {
    
    private fun item(word: String, kind: SuggestionController.Kind = SuggestionController.Kind.NORMAL) = SuggestionController.DisplayItem(word, kind, word)
    
    private fun marked(word: String, vararg corrections: Pair<String, String>) = Tier3OriginMarking.marked(listOf(item(word)), mapOf(*corrections)).single()
    
    @Test
    fun `a changed word is marked from the first changed letter`() {
        assertEquals(6, marked("Teufels", "teufels" to "Teufel").llmDiffStart)
        assertEquals(4, marked("Hauses", "hauses" to "Haus").llmDiffStart)
        assertEquals(1, marked("Häuser", "häuser" to "Haus").llmDiffStart)
        assertTrue(marked("TEUFELS", "teufels" to "Teufel").fromLlm)
    }
    
    @Test
    fun `a shortened or completely different word is marked as a whole`() {
        val shortened = marked("Kind", "kind" to "Kinder")
        assertTrue(shortened.fromLlm)
        assertEquals(-1, shortened.llmDiffStart)
        assertEquals(-1, marked("Garten", "garten" to "Haus").llmDiffStart)
    }
    
    @Test
    fun `everything else stays the same instance`() {
        val items = listOf(item("Wald"), item("teufels", SuggestionController.Kind.VERBATIM), item("teufels", SuggestionController.Kind.LEARNED))
        Tier3OriginMarking.marked(items, mapOf("teufels" to "Teufel")).forEachIndexed { i, marked ->
            assertSame(items[i], marked)
            assertFalse(marked.fromLlm)
        }
    }
}
