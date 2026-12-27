// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.proofread.ProofreadLearning.InContext
import de.froehlichmedia.adaptkey.proofread.ProofreadLearning.Step
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** D-673: what is forgotten and learned when corrections get into the field. */
class ProofreadLearningTest {
    
    private val text = "Wir gehen mit den Kinder und Oma. Gut."
    
    /** The words of a text as they are learned while typing. */
    private fun typed(text: String): List<InContext> = Regex("\\p{L}+").findAll(text).map { checkNotNull(ProofreadLearning.inContext(text, it.range.first)) }.toList()
    
    private fun review(text: String, wrong: String, right: String) = ProofreadReview(text).apply {
        add(listOf(ProofreadFinding(ProofreadWord(wrong, text.indexOf(wrong), false), right, ProofreadAlternatives.Source.FORM, 5f)))
    }
    
    private fun plan(review: ProofreadReview, learned: List<InContext>) = ProofreadLearning.plan(review.text, review.words, learned)
    
    @Test
    fun `the word and the two behind it get their new sequence`() {
        val steps = plan(review(text, "Kinder", "Kindern"), typed(text))
        assertEquals(
            listOf(
                Step(4, true, false, listOf(InContext("Kindern", "den", "mit"))),
                Step(5, false, false, listOf(InContext("und", "Kindern", "den"))),
                Step(6, false, false, listOf(InContext("Oma", "und", "Kindern")))
            ),
            steps
        )
    }
    
    @Test
    fun `a sequence ends with the sentence`() {
        assertEquals(listOf(Step(6, true, false, listOf(InContext("Opa", "und", "Kinder")))), plan(review(text, "Oma", "Opa"), typed(text)))
    }
    
    @Test
    fun `pasted text has no part in it`() {
        assertEquals(emptyList<Step>(), plan(review(text, "Kinder", "Kindern"), emptyList()))
        // Only the end was typed here.
        val steps = plan(review(text, "Kinder", "Kindern"), typed(text).drop(5))
        assertEquals(listOf(0, 1), steps.map { it.learned })
    }
    
    @Test
    fun `a rejected correction changes nothing`() {
        val review = review(text, "Kinder", "Kindern")
        review.choose(ProofreadReview.Choice.ORIGINAL)
        assertEquals(emptyList<Step>(), plan(review, typed(text)))
    }
    
    @Test
    fun `a word typed in the panel counts even in pasted text`() {
        val review = ProofreadReview("Hallo. An dieserStelle hier.")
        review.focusAt(12)
        review.retype("dieser Stelle")
        val steps = plan(review, emptyList())
        assertEquals(listOf(Step(null, true, true, listOf(InContext("dieser", "An", null), InContext("Stelle", "dieser", "An")))), steps)
    }
    
    @Test
    fun `a deleted word joins its neighbours`() {
        val double = "Das ist der der Mann"
        val review = ProofreadReview(double)
        review.focusAt(double.indexOf("der der"))
        review.retype("")
        val steps = plan(review, typed(double))
        assertEquals(Step(2, true, true, emptyList()), steps.first())
        assertEquals(listOf(InContext("der", "ist", "Das")), steps[1].words)
        assertEquals(listOf(InContext("Mann", "der", "ist")), steps[2].words)
    }
    
    @Test
    fun `the same words typed twice belong to the last place first`() {
        val twice = "den Kinder, den Kinder"
        val learned = typed(twice)
        val review = ProofreadReview(twice)
        review.add(listOf(ProofreadFinding(ProofreadWord("Kinder", 4, false), "Kindern", ProofreadAlternatives.Source.FORM, 5f)))
        assertEquals(1, plan(review, learned).first().learned)
        assertNull(ProofreadLearning.inContext(twice, 1))
    }
}
