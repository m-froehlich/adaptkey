// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.Suggestion
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the D-648 origin side channel: the LLM-only class derivation and the render marking.
 * [Suggestion] itself stays origin-free - everything here reads the merge's two lists and the
 * renderable items, nothing writes an origin into the suggestion domain.
 */
class Tier3OriginMarkingTest {
    
    private fun tier3(word: String) = Tier3Suggestion(word, 0.9)
    private fun normal(word: String, pinned: Boolean = false) = SuggestionController.DisplayItem(word, SuggestionController.Kind.NORMAL, word, pinned)
    
    // llmOnlyWords
    
    @Test
    fun `tier3-only surfaces are returned lowercased`() {
        val set = Tier3OriginMarking.llmOnlyWords(listOf(Suggestion("Grüße", 2.0)), listOf(tier3("spazieren"), tier3("Grüße")))
        assertEquals(setOf("spazieren"), set)
    }
    
    @Test
    fun `a casing variant of a window word counts as agreement, not LLM-only`() {
        val set = Tier3OriginMarking.llmOnlyWords(listOf(Suggestion("grüße", 2.0)), listOf(tier3("Grüße")))
        assertTrue(set.isEmpty())
    }
    
    @Test
    fun `an empty tier3 result marks nothing`() {
        assertTrue(Tier3OriginMarking.llmOnlyWords(emptyList(), emptyList()).isEmpty())
        assertTrue(Tier3OriginMarking.llmOnlyWords(emptyList(), Tier3Result.EMPTY.suggestions).isEmpty())
    }
    
    @Test
    fun `without a tier1 list every tier3 surface is LLM-only`() {
        assertEquals(setOf("wald", "spazieren"), Tier3OriginMarking.llmOnlyWords(emptyList(), listOf(tier3("Wald"), tier3("spazieren"))))
    }
    
    // marked
    
    @Test
    fun `normal items on an LLM-only surface are marked`() {
        val items = listOf(normal("Wald"), normal("grüße"))
        val marked = Tier3OriginMarking.marked(items, setOf("wald"))
        assertTrue(marked[0].fromLlm)
        assertFalse(marked[1].fromLlm)
    }
    
    @Test
    fun `the marking is case-insensitive against the display word`() {
        val marked = Tier3OriginMarking.marked(listOf(normal("WALD")), setOf("wald"))
        assertTrue(marked[0].fromLlm)
    }
    
    @Test
    fun `non-normal kinds are never marked even on a matching word`() {
        val items = listOf(
            SuggestionController.DisplayItem("wald", SuggestionController.Kind.VERBATIM, "wald"),
            SuggestionController.DisplayItem("wald", SuggestionController.Kind.LEARNED, "wald"),
            SuggestionController.DisplayItem("wald", SuggestionController.Kind.FEATURE_TIP, "")
        )
        val marked = Tier3OriginMarking.marked(items, setOf("wald"))
        for (item in marked) {
            assertFalse(item.fromLlm)
        }
    }
    
    @Test
    fun `pinned and text ride the marked copy unchanged`() {
        val marked = Tier3OriginMarking.marked(listOf(normal("Wald", pinned = true)), setOf("wald"))
        assertEquals(SuggestionController.DisplayItem("Wald", SuggestionController.Kind.NORMAL, "Wald", pinned = true, fromLlm = true), marked[0])
    }
    
    @Test
    fun `an empty set returns the same list instance`() {
        val items = listOf(normal("a"), normal("b"))
        assertSame(items, Tier3OriginMarking.marked(items, emptySet()))
    }
    
    @Test
    fun `unmarked items stay the same instances`() {
        val plain = normal("a")
        val marked = Tier3OriginMarking.marked(listOf(plain, normal("Wald")), setOf("wald"))
        assertSame(plain, marked[0])
    }
    
    // D-654 M4: the amber diff span - the "LLM-changed portion" class
    
    @Test
    fun `the diff start is the common prefix length`() {
        assertEquals(6, Tier3OriginMarking.diffStart("Teufel", "Teufels"))
        assertEquals(4, Tier3OriginMarking.diffStart("Haus", "Hauses"))
        // "Kabels": the whole base word matches, the diff span starts at the trailing "s".
        assertEquals(5, Tier3OriginMarking.diffStart("Kabel", "Kabels"))
    }
    
    @Test
    fun `no common prefix is no partial span - a full replacement renders all amber`() {
        assertEquals(-1, Tier3OriginMarking.diffStart("Haus", "Garten"))
        assertEquals(-1, Tier3OriginMarking.diffStart("wald", "Wälder"))
    }
    
    @Test
    fun `an identical string is no partial span`() {
        assertEquals(-1, Tier3OriginMarking.diffStart("Teufel", "Teufel"))
    }
    
    @Test
    fun `a corrected chip carries its diff start beside the amber flag`() {
        val items = listOf(normal("Teufels"), normal("Wald"))
        val marked = Tier3OriginMarking.marked(
            items,
            setOf("teufels"),
            corrections = mapOf("teufels" to "Teufel")
        )
        assertTrue(marked[0].fromLlm)
        assertEquals(6, marked[0].llmDiffStart)
        assertFalse(marked[1].fromLlm)
        assertEquals(-1, marked[1].llmDiffStart)
    }
    
    @Test
    fun `a marked entry without a correction stays whole-chip amber`() {
        // The refine path's LLM-only words: amber whole, no diff span (the D-648 semantics).
        val marked = Tier3OriginMarking.marked(listOf(normal("spazieren")), setOf("spazieren"))
        assertTrue(marked[0].fromLlm)
        assertEquals(-1, marked[0].llmDiffStart)
    }
    
    @Test
    fun `a correction whose prefix is gone renders no partial span`() {
        // The corrections map carries the pair, but the surfaces share no common prefix - the
        // full-replacement class, whole amber.
        val marked = Tier3OriginMarking.marked(
            listOf(normal("Garten")),
            setOf("garten"),
            corrections = mapOf("garten" to "Haus")
        )
        assertTrue(marked[0].fromLlm)
        assertEquals(-1, marked[0].llmDiffStart)
    }
}
