// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [LearnedCasingConfirmation], D-606's pure state machine: the chip is the write-first
 * mirror image of [BlacklistConfirmation] - the entry behind it already exists, so tap, field change and
 * the two-commit yield all KEEP it with nothing to write, and the drag-down is the one active rejection.
 */
class LearnedCasingConfirmationTest {
    
    private fun request(word: String = "Fröhlich", previousWord: String? = "der", previousPreviousWord: String? = null) =
        LearnedCasingConfirmationRequest(word, previousWord, previousPreviousWord)
    
    @Test
    fun armThenConfirmKeepsTheEntryWithoutAnyStoreWrite() {
        val confirmation = LearnedCasingConfirmation()
        assertTrue(confirmation.arm(request()))
        
        val result = confirmation.confirm()
        
        assertEquals(LearnedCasingConfirmationOutcome.KEPT, result.outcome)
        assertEquals("Fröhlich", result.request?.word)
        assertEquals("der", result.request?.previousWord)
        assertNull(confirmation.pending)
    }
    
    @Test
    fun aSecondArmWhileOneIsPendingIsRefusedAndKeepsTheFirst() {
        val confirmation = LearnedCasingConfirmation()
        assertTrue(confirmation.arm(request(word = "Fröhlich")))
        
        assertFalse(confirmation.arm(request(word = "Jetzt")))
        
        assertEquals("Fröhlich", confirmation.pending?.word)
    }
    
    @Test
    fun rejectIsTheOneActiveRejectionAndCarriesThePromotionContext() {
        val confirmation = LearnedCasingConfirmation()
        confirmation.arm(request(previousWord = "sehr", previousPreviousWord = "war"))
        
        val result = confirmation.reject()
        
        assertEquals(LearnedCasingConfirmationOutcome.REJECTED, result.outcome)
        assertEquals("Fröhlich", result.request?.word)
        assertEquals("sehr", result.request?.previousWord)
        assertEquals("war", result.request?.previousPreviousWord)
        assertNull(confirmation.pending)
    }
    
    @Test
    fun theFirstCommitKeepsTheChipUpAndTheSecondYieldsItAsKept() {
        val confirmation = LearnedCasingConfirmation()
        confirmation.arm(request())
        
        val first = confirmation.onCommit()
        assertEquals(LearnedCasingConfirmationOutcome.NONE, first.outcome)
        assertNull(first.request)
        
        val second = confirmation.onCommit()
        assertEquals(LearnedCasingConfirmationOutcome.KEPT, second.outcome)
        assertEquals("Fröhlich", second.request?.word)
        assertNull(confirmation.pending)
    }
    
    @Test
    fun aFieldChangeDismissesAsKeptAndNeverRejects() {
        val confirmation = LearnedCasingConfirmation()
        confirmation.arm(request())
        
        val result = confirmation.dismiss()
        
        assertEquals(LearnedCasingConfirmationOutcome.KEPT, result.outcome)
        assertNull(confirmation.pending)
    }
    
    @Test
    fun operationsWithoutAPendingRequestAreNoOps() {
        val confirmation = LearnedCasingConfirmation()
        
        assertEquals(LearnedCasingConfirmationOutcome.NONE, confirmation.confirm().outcome)
        assertEquals(LearnedCasingConfirmationOutcome.NONE, confirmation.reject().outcome)
        assertEquals(LearnedCasingConfirmationOutcome.NONE, confirmation.dismiss().outcome)
        assertEquals(LearnedCasingConfirmationOutcome.NONE, confirmation.onCommit().outcome)
        assertNull(confirmation.confirm().request)
    }
    
    @Test
    fun aFreshArmResetsTheCommitCounter() {
        val confirmation = LearnedCasingConfirmation()
        confirmation.arm(request(word = "Fröhlich"))
        confirmation.onCommit()
        confirmation.reject()
        
        // A new chip must again get the full two commits before yielding.
        confirmation.arm(request(word = "Jetzt"))
        assertEquals(LearnedCasingConfirmationOutcome.NONE, confirmation.onCommit().outcome)
        assertEquals(LearnedCasingConfirmationOutcome.KEPT, confirmation.onCommit().outcome)
    }
}
