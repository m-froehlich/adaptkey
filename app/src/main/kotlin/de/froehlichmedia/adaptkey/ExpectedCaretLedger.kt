// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * Pure ledger of the carets the IME's own edits are expected to produce, in issue order, so that
 * onUpdateSelection echoes can be classified without a synchronous editor read.
 *
 * Echoes arrive asynchronously and lag behind local state (see [SelectionTruth]). An echo that matches
 * an *outstanding* entry - recorded, not yet echoed, not expired - is a stale echo of our own edit and
 * needs no ground-truth IPC. Entries are retired as soon as an echo matches them or any later entry
 * (the match is taken against the latest entry with that caret, so retirement is as aggressive as
 * possible), which keeps a user tap that lands on an already-echoed position from ever being mistaken
 * for a stale echo; [ttlMs] bounds anything an editor never echoes (coalesced batch states).
 *
 * The ledger also tracks a "settled" state: the most recent echo confirmed the most recent recorded
 * caret. Together with the caller's editor-mutation serial (any later write invalidates it) this lets
 * the post-commit reclaim skip its read when the recorded edit already proved that no word touches the
 * caret (`reclaimNoOp` in [record]).
 */
class ExpectedCaretLedger(
    private val capacity: Int = DEFAULT_CAPACITY,
    private val ttlMs: Long = DEFAULT_TTL_MS
) {
    
    private val carets = IntArray(capacity)
    private val times = LongArray(capacity)
    private val noOps = BooleanArray(capacity)
    private val mutationSerials = LongArray(capacity)
    private var size = 0
    
    private var settledCaret = -1
    private var settledNoOp = false
    private var settledMutationSerial = -1L
    
    /**
     * Records the caret an edit just issued is expected to leave behind. Clears the settled state - a new
     * own edit is in flight.
     *
     * @param caret the absolute collapsed caret position the edit produces
     * @param nowMs the current uptime
     * @param mutationSerial the caller's editor-mutation serial right after the edit
     * @param reclaimNoOp true when the caller knows no word character touches [caret] on either side
     */
    fun record(caret: Int, nowMs: Long, mutationSerial: Long, reclaimNoOp: Boolean = false) {
        if (caret < 0) {
            return
        }
        if (size == capacity) {
            removeFirst(1)
        }
        carets[size] = caret
        times[size] = nowMs
        noOps[size] = reclaimNoOp
        mutationSerials[size] = mutationSerial
        size++
        clearSettled()
    }
    
    /**
     * Feeds one onUpdateSelection echo through the ledger.
     *
     * @return true when the echo matched an outstanding expected caret (a stale or in-sync echo of the
     *   IME's own edit); false when it matched nothing the ledger knows about
     */
    fun onEcho(selStart: Int, selEnd: Int, nowMs: Long): Boolean {
        expire(nowMs)
        if (selStart != selEnd) {
            clearSettled()
            return false
        }
        var match = -1
        for (i in size - 1 downTo 0) {
            if (carets[i] == selStart) {
                match = i
                break
            }
        }
        if (match < 0) {
            // A repeated echo of the settled caret (e.g. a span-only update) keeps it settled.
            if (selStart != settledCaret) {
                clearSettled()
            }
            return false
        }
        if (match == size - 1) {
            settledCaret = carets[match]
            settledNoOp = noOps[match]
            settledMutationSerial = mutationSerials[match]
        } else {
            clearSettled()
        }
        removeFirst(match + 1)
        return true
    }
    
    /**
     * @param currentMutationSerial the caller's editor-mutation serial now
     * @return the settled caret when the last echo confirmed the last recorded edit, that edit was
     *   recorded as a reclaim no-op and nothing was written to the editor since; -1 otherwise
     */
    fun settledNoOpCaret(currentMutationSerial: Long): Int {
        return if (settledCaret >= 0 && settledNoOp && settledMutationSerial == currentMutationSerial) {
            settledCaret
        } else {
            -1
        }
    }
    
    /** Number of outstanding (recorded, not yet echoed or expired) entries - for tests and diagnostics. */
    fun outstanding(nowMs: Long): Int {
        expire(nowMs)
        return size
    }
    
    /** Forgets everything (field change, connection loss). */
    fun clear() {
        size = 0
        clearSettled()
    }
    
    private fun clearSettled() {
        settledCaret = -1
        settledNoOp = false
        settledMutationSerial = -1L
    }
    
    private fun expire(nowMs: Long) {
        var drop = 0
        while (drop < size && nowMs - times[drop] > ttlMs) {
            drop++
        }
        removeFirst(drop)
    }
    
    private fun removeFirst(count: Int) {
        if (count <= 0) {
            return
        }
        val remaining = size - count
        if (remaining > 0) {
            System.arraycopy(carets, count, carets, 0, remaining)
            System.arraycopy(times, count, times, 0, remaining)
            System.arraycopy(noOps, count, noOps, 0, remaining)
            System.arraycopy(mutationSerials, count, mutationSerials, 0, remaining)
        }
        size = remaining.coerceAtLeast(0)
    }
    
    companion object {
        const val DEFAULT_CAPACITY = 16
        const val DEFAULT_TTL_MS = 1000L
    }
}
