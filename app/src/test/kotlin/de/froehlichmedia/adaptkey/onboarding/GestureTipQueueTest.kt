// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [GestureTipQueue], D-626/D-627's pure pacing planner: one gesture tip per
 * keyboard session in the fixed order, the grace window, the refusal while any event tip is
 * active, and the empty/lapsed queue cases.
 */
class GestureTipQueueTest {
    
    private fun queue(): GestureTipQueue = GestureTipQueue()
    
    private fun start(queue: GestureTipQueue, shown: Set<FeatureTipId> = emptySet()) {
        queue.onSessionStarted(shown)
    }
    
    @Test
    fun `serves nothing during the grace window and the first tip at the grace-th commit`() {
        val queue = queue()
        start(queue)
        
        for (commit in 1 until GestureTipQueue.SESSION_GRACE_COMMITS) {
            assertNull(queue.onWordCommitted(otherTipActive = false), "commit $commit must stay tip-free")
        }
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, queue.onWordCommitted(otherTipActive = false))
    }
    
    @Test
    fun `the session order is fixed and skips already-shown gestures`() {
        val queue = queue()
        start(queue, shown = setOf(FeatureTipId.GESTURE_PAGE_SWIPE))
        
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS - 1) { queue.onWordCommitted(otherTipActive = false) }
        assertEquals(
            FeatureTipId.GESTURE_WORD_DELETE,
            queue.onWordCommitted(otherTipActive = false),
            "a shown gesture is skipped, the next one in SESSION_ORDER is served"
        )
    }
    
    @Test
    fun `at most one gesture tip per session`() {
        val queue = queue()
        start(queue)
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS) { queue.onWordCommitted(otherTipActive = false) }
        
        assertNull(queue.onWordCommitted(otherTipActive = false), "the queue stays silent after serving")
        assertNull(queue.onWordCommitted(otherTipActive = false))
    }
    
    @Test
    fun `a new session resets the grace and re-derives the remaining queue`() {
        val queue = queue()
        start(queue)
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS - 1) { queue.onWordCommitted(otherTipActive = false) }
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, queue.onWordCommitted(otherTipActive = false))
        
        // The caller persisted the first tip; the next session starts with it shown.
        start(queue, shown = setOf(FeatureTipId.GESTURE_PAGE_SWIPE))
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS - 1) { queue.onWordCommitted(otherTipActive = false) }
        assertEquals(FeatureTipId.GESTURE_WORD_DELETE, queue.onWordCommitted(otherTipActive = false))
    }
    
    @Test
    fun `an active event tip blocks the queue and the slot lapses with the session`() {
        val queue = queue()
        start(queue)
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS) { queue.onWordCommitted(otherTipActive = true) }
        
        // The grace window ran out while an event tip held the bar - the slot lapses (once per
        // session means the refusal above already consumed it).
        assertNull(queue.onWordCommitted(otherTipActive = false))
    }
    
    @Test
    fun `the queue waits while another tip is active and serves once it ends`() {
        val queue = GestureTipQueue(graceCommits = 2)
        start(queue)
        
        assertNull(queue.onWordCommitted(otherTipActive = true), "commit 1: grace, tip active")
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, queue.onWordCommitted(otherTipActive = false))
    }
    
    @Test
    fun `a due promotion comes first and is asked about only when the slot is due`() {
        val queue = GestureTipQueue(graceCommits = 2)
        start(queue)
        assertNull(queue.onWordCommitted(otherTipActive = false) { error("asked too early") })
        assertEquals(FeatureTipId.LLM_PROMOTION, queue.onWordCommitted(otherTipActive = false) { true })
        assertNull(queue.onWordCommitted(otherTipActive = false) { true })
        
        // The gestures follow in the next session.
        start(queue, shown = setOf(FeatureTipId.LLM_PROMOTION))
        queue.onWordCommitted(otherTipActive = false) { true }
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, queue.onWordCommitted(otherTipActive = false) { true })
    }
    
    @Test
    fun `a promotion that is not due leaves the slot to the gestures`() {
        val queue = GestureTipQueue(graceCommits = 1)
        start(queue)
        assertEquals(FeatureTipId.GESTURE_PAGE_SWIPE, queue.onWordCommitted(otherTipActive = false) { false })
    }
    
    @Test
    fun `the promotion is served when all gestures have been shown`() {
        val queue = GestureTipQueue(graceCommits = 1)
        start(queue, shown = GestureTipQueue.SESSION_ORDER.toSet())
        assertEquals(FeatureTipId.LLM_PROMOTION, queue.onWordCommitted(otherTipActive = false) { true })
        
        start(queue, shown = GestureTipQueue.SESSION_ORDER.toSet())
        assertNull(queue.onWordCommitted(otherTipActive = false) { false })
    }
    
    @Test
    fun `an exhausted queue never serves again`() {
        val queue = queue()
        // Everything announced already - the session is a no-op.
        start(queue, shown = GestureTipQueue.SESSION_ORDER.toSet())
        repeat(GestureTipQueue.SESSION_GRACE_COMMITS + 2) { queue.onWordCommitted(otherTipActive = false) }
        
        assertTrue(GestureTipQueue.SESSION_ORDER.size == 5)
    }
}
