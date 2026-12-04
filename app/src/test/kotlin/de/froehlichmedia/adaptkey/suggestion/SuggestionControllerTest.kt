// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the suggestion-bar policy (S-01 … S-06).
 */
class SuggestionControllerTest {
    
    private fun controller(max: Int = 8): SuggestionController {
        return SuggestionController(SuggestionConfig(maxSuggestions = max))
    }
    
    private fun words(controller: SuggestionController): List<String> {
        return controller.displayed().map { it.word }
    }
    
    @Test
    fun `S-01 first population is sorted by descending score`() {
        val controller = controller()
        controller.update("a", listOf(Suggestion("a1", 1.0), Suggestion("a2", 3.0), Suggestion("a3", 2.0)), null)
        
        assertEquals(listOf("a2", "a3", "a1"), words(controller))
    }
    
    @Test
    fun `S-01 caps the number of suggestions`() {
        val controller = controller(max = 2)
        controller.update("a", listOf(Suggestion("a1", 1.0), Suggestion("a2", 2.0), Suggestion("a3", 3.0)), null)
        
        assertEquals(listOf("a3", "a2"), words(controller))
    }
    
    @Test
    fun `S-02 never offers the word exactly as typed`() {
        val controller = controller()
        controller.update("der", listOf(Suggestion("der", 100.0), Suggestion("derby", 5.0)), null)
        
        assertEquals(listOf("derby"), words(controller))
    }
    
    @Test
    fun `S-03 keeps visible positions and appends new candidates at the right`() {
        val controller = controller()
        controller.update("ab", listOf(Suggestion("abc", 5.0), Suggestion("abd", 3.0)), null)
        assertEquals(listOf("abc", "abd"), words(controller))
        
        // 'abe' has the highest score but must be appended at the right, not reordered to the front.
        controller.update("ab", listOf(Suggestion("abd", 3.0), Suggestion("abc", 5.0), Suggestion("abe", 10.0)), null)
        assertEquals(listOf("abc", "abd", "abe"), words(controller))
    }
    
    @Test
    fun `S-04 resort reorders strictly by descending score`() {
        val controller = controller()
        controller.update("ab", listOf(Suggestion("abc", 5.0), Suggestion("abd", 3.0)), null)
        controller.update("ab", listOf(Suggestion("abc", 5.0), Suggestion("abd", 3.0), Suggestion("abe", 10.0)), null)
        
        controller.resort()
        assertEquals(listOf("abe", "abc", "abd"), words(controller))
    }
    
    @Test
    fun `S-06 pins the verbatim chip and its replacement at the far left`() {
        val controller = controller()
        controller.update("gu", listOf(Suggestion("gut", 5.0), Suggestion("gute", 3.0)), "gut")
        
        val items = controller.displayed()
        assertEquals(SuggestionController.Kind.VERBATIM, items[0].kind)
        assertEquals("gu", items[0].word)
        assertEquals("\"gu\"", items[0].text)
        assertEquals(listOf("gu", "gut", "gute"), items.map { it.word })
    }
    
    @Test
    fun `S-06 verbatim survives further typing and stays first`() {
        val controller = controller()
        controller.update("gu", listOf(Suggestion("gut", 5.0)), "gut")
        controller.update("gu", listOf(Suggestion("gute", 9.0), Suggestion("gut", 5.0)), "gut")
        
        assertEquals(SuggestionController.Kind.VERBATIM, controller.displayed().first().kind)
    }
    
    @Test
    fun `pending autocorrect equal to the input produces no verbatim chip`() {
        val controller = controller()
        controller.update("gut", listOf(Suggestion("gute", 3.0)), "gut")
        
        assertTrue(controller.displayed().none { it.kind == SuggestionController.Kind.VERBATIM })
    }
    
    @Test
    fun `D-364 the replacement chip is not duplicated by a differently-cased stableOrder entry`() {
        // The caller pre-capitalises the pending-autocorrect preview (D-111/D-112) while stableOrder keeps
        // the raw, uncapitalised canonical dictionary word - "text" (candidates) vs. "Text" (the pending
        // replacement) must still be recognised as the same word.
        val controller = controller()
        controller.update("teyt", listOf(Suggestion("text", 5.0)), "Text")
        
        val items = controller.displayed()
        assertEquals(listOf("teyt", "Text"), items.map { it.word })
    }
    
    @Test
    fun `declineAutocorrect removes the verbatim chip`() {
        val controller = controller()
        controller.update("gu", listOf(Suggestion("gut", 5.0)), "gut")
        
        controller.declineAutocorrect()
        assertTrue(controller.displayed().none { it.kind == SuggestionController.Kind.VERBATIM })
    }
    
    @Test
    fun `D-618 setting off hides the verbatim chip but keeps the replacement pinned first`() {
        val controller = SuggestionController(SuggestionConfig(showVerbatimChip = false))
        controller.update("gu", listOf(Suggestion("gut", 5.0), Suggestion("gute", 3.0)), "gut")
        
        val items = controller.displayed()
        assertTrue(items.none { it.kind == SuggestionController.Kind.VERBATIM })
        // The pending replacement keeps its pinned first slot - the bar still shows (and accepts)
        // what the next delimiter would silently apply; only the "keep as typed" escape hatch goes.
        assertEquals(SuggestionController.Kind.NORMAL, items[0].kind)
        assertEquals("gut", items[0].word)
        assertEquals(listOf("gut", "gute"), items.map { it.word })
    }
    
    @Test
    fun `D-618 setting off keeps the D-364 replacement dedupe`() {
        // The D-364 shape (this file above) with the verbatim chip hidden: the pre-capitalised
        // replacement "Text" must still suppress its differently-cased stableOrder twin.
        val controller = SuggestionController(SuggestionConfig(showVerbatimChip = false))
        controller.update("teyt", listOf(Suggestion("text", 5.0)), "Text")
        
        val items = controller.displayed()
        assertEquals(listOf("Text"), items.map { it.word })
        assertTrue(items.none { it.kind == SuggestionController.Kind.VERBATIM })
    }
    
    @Test
    fun `D-562 showsVerbatimChip tracks the S-06 chip, pending or not`() {
        // The feature-tip takeover yields while the "keep as typed" chip is on the bar - and,
        // per the D-618 contract, deliberately NOT when the setting hides that chip (no escape
        // hatch to protect; the pinned replacement preview alone is not a yield) nor while a
        // plain next-word prediction bar is up (pendingAutocorrect null).
        val on = controller()
        assertTrue(!on.showsVerbatimChip)
        on.update("gu", listOf(Suggestion("gut", 5.0)), "gut")
        assertTrue(on.showsVerbatimChip)
        on.declineAutocorrect()
        assertTrue(!on.showsVerbatimChip)
        
        val off = SuggestionController(SuggestionConfig(showVerbatimChip = false))
        off.update("gu", listOf(Suggestion("gut", 5.0)), "gut")
        assertTrue(!off.showsVerbatimChip, "no verbatim chip on the bar, no yield")
        
        val predictions = controller()
        predictions.update("", listOf(Suggestion("und", 5.0)), null)
        assertTrue(!predictions.showsVerbatimChip)
    }
    
    @Test
    fun `clear resets all state`() {
        val controller = controller()
        controller.update("ab", listOf(Suggestion("abc", 5.0)), "abx")
        
        controller.clear()
        assertTrue(controller.displayed().isEmpty())
    }
    
    @Test
    fun `D-457 a differently-cased candidate is never mistaken for the S-02 verbatim-input match`() {
        // S-02's own "never offer the word exactly as typed" check (this class's own KDoc) is a plain,
        // case-sensitive String comparison - "LLM" typed as lowercase "llm" must still survive it.
        val controller = controller()
        controller.update("llm", listOf(Suggestion("LLM", 1322.19)), null)
        
        assertEquals(listOf("LLM"), words(controller))
    }
    
    @Test
    fun `D-503 pinned continuations take the leading slots immediately, ahead of stabilised entries`() {
        val controller = controller()
        controller.update("l", listOf(Suggestion("liebe", 5.0), Suggestion("lebendig", 3.0)), null)
        assertEquals(listOf("liebe", "lebendig"), words(controller))
        
        // Typing on: the pinned n-gram partner takes slot 1 right away (exempt from S-03 stabilisation,
        // which would otherwise append it behind the still-visible entries); the ordinary candidate that
        // stays a candidate keeps its stabilised position behind the pinned group.
        controller.update(
            "g",
            listOf(Suggestion("gäste", 2.0, pinned = true), Suggestion("liebe", 5.0)),
            null
        )
        assertEquals(listOf("gäste", "liebe"), words(controller))
    }
    
    @Test
    fun `D-503 resort keeps pinned entries in the leading slots`() {
        val controller = controller()
        controller.update("g", listOf(Suggestion("gäste", 2.0, pinned = true), Suggestion("grund", 50.0)), null)
        
        controller.resort()
        assertEquals(listOf("gäste", "grund"), words(controller))
    }
    
    @Test
    fun `D-503 a pinned continuation is dropped once it no longer matches the typed prefix`() {
        val controller = controller()
        controller.update("g", listOf(Suggestion("gäste", 2.0, pinned = true), Suggestion("gut", 5.0)), null)
        controller.update("z", listOf(Suggestion("zeit", 5.0)), null)
        
        assertEquals(listOf("zeit"), words(controller))
    }
    
    @Test
    fun `D-503 the pinned flag rides through to the DisplayItem`() {
        val controller = controller()
        controller.update("gr", listOf(Suggestion("Grüße", 5.0, pinned = true), Suggestion("grund", 3.0)), null)
        
        val items = controller.displayed()
        assertTrue(items.first { it.word == "Grüße" }.pinned)
        assertFalse(items.first { it.word == "grund" }.pinned)
        // The pinned entry's text is its raw canonical word - the host's mid-word casing re-derivation is
        // what must skip it, so what is shown here is exactly what a tap commits.
        assertEquals("Grüße", items.first { it.word == "Grüße" }.text)
    }
}
