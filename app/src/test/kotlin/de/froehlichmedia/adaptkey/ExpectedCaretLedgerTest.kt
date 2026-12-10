// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [ExpectedCaretLedger]: outstanding own-edit carets classify stale echoes without IPC,
 * retirement keeps an already-echoed position from ever counting as stale again, and the settled no-op
 * state only survives while nothing else was written.
 */
class ExpectedCaretLedgerTest {
    
    @Test
    fun `an echo of the latest own edit matches and retires everything`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(5, nowMs = 0, mutationSerial = 1)
        ledger.record(6, nowMs = 1, mutationSerial = 2)
        assertTrue(ledger.onEcho(6, 6, nowMs = 2) >= 0)
        assertEquals(0, ledger.outstanding(nowMs = 2))
    }
    
    @Test
    fun `in-order echoes on a non-skipping editor keep the ledger trusted`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(11, nowMs = 0, mutationSerial = 1)
        ledger.record(12, nowMs = 1, mutationSerial = 2)
        assertEquals(0, ledger.onEcho(11, 11, nowMs = 2))
        assertEquals(0, ledger.onEcho(12, 12, nowMs = 3))
        assertTrue(ledger.echoesInOrder)
    }
    
    @Test
    fun `a skipped echo marks the editor untrusted for in-order matches`() {
        // The editor coalesced A+1 into A+2's echo. Later, typing 'b','c' fast leaves A+3, A+4
        // outstanding and the user taps back to A+3 with only that final state echoed: index 0 matches,
        // but the editor is known to skip echoes, so the caller must verify with a read.
        val ledger = ExpectedCaretLedger()
        ledger.record(11, nowMs = 0, mutationSerial = 1)
        ledger.record(12, nowMs = 1, mutationSerial = 2)
        assertEquals(1, ledger.onEcho(12, 12, nowMs = 2))
        assertFalse(ledger.echoesInOrder)
        ledger.record(13, nowMs = 3, mutationSerial = 3)
        ledger.record(14, nowMs = 4, mutationSerial = 4)
        assertEquals(0, ledger.onEcho(13, 13, nowMs = 5))
        assertFalse(ledger.echoesInOrder)
        ledger.clear()
        assertTrue(ledger.echoesInOrder)
    }
    
    @Test
    fun `an edit leaving the caret unchanged merges instead of waiting for an echo`() {
        // The editor reports no selection change for it, so a separate entry would later look skipped.
        val ledger = ExpectedCaretLedger()
        ledger.record(5, nowMs = 0, mutationSerial = 1)
        ledger.record(5, nowMs = 1, mutationSerial = 2)
        assertEquals(1, ledger.outstanding(nowMs = 1))
        assertEquals(0, ledger.onEcho(5, 5, nowMs = 2))
        ledger.record(5, nowMs = 3, mutationSerial = 3)
        assertEquals(0, ledger.outstanding(nowMs = 3))
        ledger.record(6, nowMs = 4, mutationSerial = 4)
        assertEquals(0, ledger.onEcho(6, 6, nowMs = 5))
        assertTrue(ledger.echoesInOrder)
    }
    
    @Test
    fun `a lagging echo of an earlier own edit is recognised as stale`() {
        // Fast typing: the commit's echo arrives after the next token already composes.
        val ledger = ExpectedCaretLedger()
        ledger.record(10, nowMs = 0, mutationSerial = 1)
        ledger.record(11, nowMs = 1, mutationSerial = 2)
        assertTrue(ledger.onEcho(10, 10, nowMs = 5) >= 0)
        assertEquals(1, ledger.outstanding(nowMs = 5))
        assertTrue(ledger.onEcho(11, 11, nowMs = 6) >= 0)
        assertEquals(0, ledger.outstanding(nowMs = 6))
    }
    
    @Test
    fun `a position whose echo already arrived never matches again`() {
        // Typed "abc" (carets 1,2,3, all echoed), then the user taps back to 2: a real external move.
        val ledger = ExpectedCaretLedger()
        ledger.record(1, nowMs = 0, mutationSerial = 1)
        ledger.record(2, nowMs = 1, mutationSerial = 2)
        ledger.record(3, nowMs = 2, mutationSerial = 3)
        assertTrue(ledger.onEcho(1, 1, nowMs = 3) >= 0)
        assertTrue(ledger.onEcho(2, 2, nowMs = 4) >= 0)
        assertTrue(ledger.onEcho(3, 3, nowMs = 5) >= 0)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(2, 2, nowMs = 400))
    }
    
    @Test
    fun `a later match retires earlier entries an editor never echoed`() {
        // A coalesced batch: only the final caret is ever reported.
        val ledger = ExpectedCaretLedger()
        ledger.record(7, nowMs = 0, mutationSerial = 1)
        ledger.record(9, nowMs = 0, mutationSerial = 2)
        assertTrue(ledger.onEcho(9, 9, nowMs = 1) >= 0)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(7, 7, nowMs = 2))
    }
    
    @Test
    fun `repeated caret values match in issue order`() {
        // Type, backspace: 3,4,3 - echoed in order, each retires one entry.
        val ledger = ExpectedCaretLedger()
        ledger.record(3, nowMs = 0, mutationSerial = 1)
        ledger.record(4, nowMs = 1, mutationSerial = 2)
        ledger.record(3, nowMs = 2, mutationSerial = 3)
        assertEquals(0, ledger.onEcho(3, 3, nowMs = 3))
        assertEquals(0, ledger.onEcho(4, 4, nowMs = 4))
        assertEquals(0, ledger.onEcho(3, 3, nowMs = 5))
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(4, 4, nowMs = 6))
        assertTrue(ledger.echoesInOrder)
    }
    
    @Test
    fun `unknown carets and real selections never match`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(5, nowMs = 0, mutationSerial = 1)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(4, 4, nowMs = 1))
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(5, 8, nowMs = 1))
        assertEquals(1, ledger.outstanding(nowMs = 1))
    }
    
    @Test
    fun `entries expire after the ttl`() {
        val ledger = ExpectedCaretLedger(ttlMs = 100)
        ledger.record(5, nowMs = 0, mutationSerial = 1)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(5, 5, nowMs = 101))
    }
    
    @Test
    fun `capacity drops the oldest entry`() {
        val ledger = ExpectedCaretLedger(capacity = 2)
        ledger.record(1, nowMs = 0, mutationSerial = 1)
        ledger.record(2, nowMs = 0, mutationSerial = 2)
        ledger.record(3, nowMs = 0, mutationSerial = 3)
        assertEquals(2, ledger.outstanding(nowMs = 0))
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(1, 1, nowMs = 1))
    }
    
    @Test
    fun `negative carets are not recorded`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(-1, nowMs = 0, mutationSerial = 1)
        assertEquals(0, ledger.outstanding(nowMs = 0))
    }
    
    @Test
    fun `clear forgets outstanding entries and the settled state`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(5, nowMs = 0, mutationSerial = 1, reclaimNoOp = true)
        assertTrue(ledger.onEcho(5, 5, nowMs = 1) >= 0)
        ledger.record(6, nowMs = 2, mutationSerial = 2)
        ledger.clear()
        assertEquals(0, ledger.outstanding(nowMs = 2))
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 2))
    }
    
    @Test
    fun `a confirmed no-op commit is settled while nothing was written since`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 7, reclaimNoOp = true)
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 7))
        assertTrue(ledger.onEcho(12, 12, nowMs = 5) >= 0)
        assertEquals(12, ledger.settledNoOpCaret(currentMutationSerial = 7))
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 8))
    }
    
    @Test
    fun `a commit not known to be a no-op never settles as one`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 7, reclaimNoOp = false)
        assertTrue(ledger.onEcho(12, 12, nowMs = 5) >= 0)
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 7))
    }
    
    @Test
    fun `matching an earlier entry does not settle`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 1, reclaimNoOp = true)
        ledger.record(13, nowMs = 1, mutationSerial = 2)
        assertTrue(ledger.onEcho(12, 12, nowMs = 2) >= 0)
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 2))
    }
    
    @Test
    fun `a repeated echo of the settled caret keeps it settled, any other echo clears it`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 1, reclaimNoOp = true)
        assertTrue(ledger.onEcho(12, 12, nowMs = 1) >= 0)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(12, 12, nowMs = 2))
        assertEquals(12, ledger.settledNoOpCaret(currentMutationSerial = 1))
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(11, 11, nowMs = 3))
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 1))
    }
    
    @Test
    fun `a new record clears the settled state`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 1, reclaimNoOp = true)
        assertTrue(ledger.onEcho(12, 12, nowMs = 1) >= 0)
        ledger.record(13, nowMs = 2, mutationSerial = 1)
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 1))
    }
    
    @Test
    fun `a selection echo clears the settled state`() {
        val ledger = ExpectedCaretLedger()
        ledger.record(12, nowMs = 0, mutationSerial = 1, reclaimNoOp = true)
        assertTrue(ledger.onEcho(12, 12, nowMs = 1) >= 0)
        assertEquals(ExpectedCaretLedger.NO_MATCH, ledger.onEcho(10, 12, nowMs = 2))
        assertEquals(-1, ledger.settledNoOpCaret(currentMutationSerial = 1))
    }
}
