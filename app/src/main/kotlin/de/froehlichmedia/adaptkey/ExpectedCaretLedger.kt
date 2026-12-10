// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * Pure ledger of the carets the IME's own edits are expected to produce, in issue order, so that
 * onUpdateSelection echoes can be classified without a synchronous editor read.
 *
 * Echoes arrive asynchronously and lag behind local state (see [SelectionTruth]). An echo that matches
 * the *oldest outstanding* entry - recorded, not yet echoed, not expired, next in issue order - is a stale
 * echo of our own edit and needs no ground-truth IPC, as long as the editor has echoed every own caret so far
 * ([echoesInOrder]). An echo matching a newer entry retires everything up to it and marks the editor as
 * skipping echoes, so a user tap that lands on an already-echoed position or behind a coalesced echo is
 * never mistaken for a stale echo; [ttlMs] bounds anything an editor never echoes.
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
    private var echoSkipped = false
    private var lastReportedCaret = -1
    
    /**
     * False once this connection skipped the echo of an own caret (an echo matched a newer entry). On
     * such editors an in-order match no longer proves a stale echo - a user tap can land on an own caret
     * whose echo was coalesced away - so callers must verify with a read.
     */
    val echoesInOrder: Boolean
        get() = !echoSkipped
    
    /**
     * Records the caret an edit just issued is expected to leave behind. Clears the settled state - a new
     * own edit is in flight. A caret equal to the newest outstanding entry (or, with none outstanding, to
     * the last reported caret) is merged into it, since the editor sends no selection echo for it.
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
        clearSettled()
        // The editor reports a selection only when it changes: an edit leaving the caret where the
        // previous own edit (or the last report) put it gets no echo of its own.
        if (size > 0 && carets[size - 1] == caret) {
            times[size - 1] = nowMs
            noOps[size - 1] = reclaimNoOp
            mutationSerials[size - 1] = mutationSerial
            return
        }
        if (size == 0 && caret == lastReportedCaret) {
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
    }
    
    /**
     * Feeds one onUpdateSelection echo through the ledger.
     *
     * @return the index of the matched outstanding entry in issue order (0 = the oldest, i.e. the echo
     *   arrived in order), or [NO_MATCH]. Only an in-order match proves a stale echo: an editor that
     *   skips echoes can deliver a user tap onto a newer own caret whose echo never came.
     */
    fun onEcho(selStart: Int, selEnd: Int, nowMs: Long): Int {
        expire(nowMs)
        lastReportedCaret = if (selStart == selEnd) selStart else -1
        if (selStart != selEnd) {
            clearSettled()
            return NO_MATCH
        }
        var match = -1
        if (size > 0 && carets[0] == selStart) {
            // Next echo in issue order.
            match = 0
        } else {
            for (i in size - 1 downTo 1) {
                if (carets[i] == selStart) {
                    match = i
                    break
                }
            }
        }
        if (match < 0) {
            // A repeated echo of the settled caret (e.g. a span-only update) keeps it settled.
            if (selStart != settledCaret) {
                clearSettled()
            }
            return NO_MATCH
        }
        if (match > 0) {
            // Earlier own carets were never echoed: this editor coalesces or skips echoes.
            echoSkipped = true
        }
        if (match == size - 1) {
            settledCaret = carets[match]
            settledNoOp = noOps[match]
            settledMutationSerial = mutationSerials[match]
        } else {
            clearSettled()
        }
        removeFirst(match + 1)
        return match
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
        echoSkipped = false
        lastReportedCaret = -1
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
        const val NO_MATCH = -1
    }
}
