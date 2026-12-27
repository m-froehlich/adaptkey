// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.proofread.ProofreadReview.Change
import de.froehlichmedia.adaptkey.proofread.ProofreadReview.Choice
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-673: the text in the panel and what becomes of it in the field. */
class ProofreadReviewTest {
    
    private val text = "Ich hoffe das (er) kommt, der der Wrnde wegen."
    
    private fun review(vararg corrections: Pair<String, String>) = ProofreadReview(text).apply {
        add(corrections.map { (word, correction) ->
            ProofreadFinding(ProofreadWord(word, text.indexOf(word), false), correction, ProofreadAlternatives.Source.FORM, 5f)
        })
    }
    
    private fun ProofreadReview.result() = ProofreadReview.applied(text, changes())
    
    @Test
    fun `corrections count until they are rejected`() {
        val review = review("das" to "dass", "Wrnde" to "Wunde")
        assertEquals(2, review.changeCount)
        assertEquals("Ich hoffe dass (er) kommt, der der Wunde wegen.", review.result())
        assertEquals("das", review.focus?.original)
        review.choose(Choice.ORIGINAL)
        assertEquals("Ich hoffe das (er) kommt, der der Wunde wegen.", review.result())
        review.choose(Choice.CORRECTION)
        assertEquals(2, review.changeCount)
        review.choose(Choice.TYPED)
        assertEquals(Choice.CORRECTION, review.focus?.choice)
    }
    
    @Test
    fun `the arrows go round through the marked words`() {
        val review = review("das" to "dass", "Wrnde" to "Wunde")
        assertTrue(review.canStep)
        review.step(true)
        assertEquals("Wrnde", review.focus?.original)
        review.step(true)
        assertEquals("das", review.focus?.original)
        review.step(false)
        assertEquals("Wrnde", review.focus?.original)
        // From a word in between.
        assertTrue(review.focusAt(text.indexOf("kommt")))
        review.step(false)
        assertEquals("das", review.focus?.original)
        assertFalse(ProofreadReview(text).canStep)
    }
    
    @Test
    fun `every word can be retyped`() {
        val review = review("Wrnde" to "Wunde")
        review.retype("Wende ")
        assertEquals("Ich hoffe das (er) kommt, der der Wende wegen.", review.result())
        assertEquals("Wunde", review.focus?.correction)
        assertTrue(review.focusAt(text.indexOf("er)") + 1))
        assertEquals("er", review.focus?.original)
        review.retype("sie alle")
        assertEquals("Ich hoffe das (sie alle) kommt, der der Wende wegen.", review.result())
        assertEquals(2, review.changeCount)
        review.retype("er")
        assertEquals(1, review.changeCount)
        assertFalse(review.segments().any { it.word?.original == "er" && it.word?.typed != null })
        review.focusAt(text.indexOf("Wrnde"))
        review.retype("Wunde")
        assertEquals(Choice.CORRECTION, review.focus?.choice)
        assertNull(review.focus?.typed)
    }
    
    @Test
    fun `a deleted word takes a space along`() {
        val review = ProofreadReview(text)
        review.focusAt(text.indexOf("der der"))
        review.retype("")
        assertEquals("Ich hoffe das (er) kommt, der Wrnde wegen.", review.result())
        val end = ProofreadReview("Ja ja")
        end.focusAt(4)
        end.retype(" ")
        assertEquals(listOf(Change(2, 5, "")), end.changes())
        end.focusAt(0)
        end.retype("")
        assertEquals("", ProofreadReview.applied("Ja ja", end.changes()))
    }
    
    @Test
    fun `a tap beside a word changes nothing`() {
        val review = review("das" to "dass")
        assertFalse(review.focusAt(3))
        assertFalse(review.focusAt(text.length))
        assertEquals("das", review.focus?.original)
    }
    
    @Test
    fun `later findings do not touch what the user has typed`() {
        val review = ProofreadReview(text)
        review.focusAt(text.indexOf("Wrnde"))
        review.retype("Wende")
        review.add(listOf(ProofreadFinding(ProofreadWord("Wrnde", text.indexOf("Wrnde"), false), "Wunde", ProofreadAlternatives.Source.TYPO, 9f)))
        assertEquals("Wende", review.segments().first { it.word?.original == "Wrnde" }.word?.shown)
    }
    
    @Test
    fun `the segments make up the text`() {
        val review = review("das" to "dass", "Wrnde" to "Wunde")
        assertEquals(text, review.segments().joinToString("") { it.text })
        review.segments().forEach { assertEquals(it.text, text.substring(it.start, it.start + it.text.length)) }
    }
    
    @Test
    fun `the way back and the caret`() {
        val review = review("das" to "dass", "Wrnde" to "Wunde")
        review.focusAt(0)
        review.retype("Wir beide")
        val changes = review.changes()
        val applied = ProofreadReview.applied(text, changes)
        assertEquals(text, ProofreadReview.applied(applied, ProofreadReview.inverse(text, changes)))
        assertEquals(applied.length, ProofreadReview.moved(text.length, changes))
        assertEquals(applied.indexOf(" ("), ProofreadReview.moved(text.indexOf("das") + 1, changes))
        assertEquals(0, ProofreadReview.moved(0, changes))
    }
}
