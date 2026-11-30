// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-606: one armed request to confirm a *capitalized* learned override of a bundled non-noun word -
 * "Groß gelernt: X" - what the chip's drag-down rejection has to undo, and which store writes it has to
 * make. Built by the service at the single arming site (the D-37/W-02 promotion inside
 * `promoteOrCountPending`, when the promoted surface is the §6-shaped capitalization of a bundled word
 * whose tags carry no noun reading); carried by [LearnedCasingConfirmation] until the user resolves it.
 *
 * The entry itself is already written when the chip arms (write-first, unlike [BlacklistConfirmation]'s
 * nothing-until-tap contract): a learning is the status quo of ordinary typing, so tap and typing-on keep
 * it, and only the explicit drag-down rejects. The request therefore carries the promotion's own n-gram
 * context words, so the rejection can reverse exactly the [de.froehlichmedia.adaptkey.dictionary.
 * DictionaryStore.learn] call the arming promotion made (the same exactness A-07's own
 * `LearnRecord`-driven unlearn works with).
 *
 * @property word the exact promoted surface (e.g. "Fröhlich") - also the surface the casing-scoped veto
 *           writes on rejection
 * @property previousWord the word committed immediately before the promotion, or null
 * @property previousPreviousWord the word committed two positions before the promotion, or null
 */
data class LearnedCasingConfirmationRequest(
    val word: String,
    val previousWord: String?,
    val previousPreviousWord: String?
)

/** What one resolution step decided. The service maps this onto store writes and chip removal. */
enum class LearnedCasingConfirmationOutcome {
    
    /** Nothing to do - e.g. a commit that merely counts toward the yield threshold. */
    NONE,
    
    /** The chip was tapped, yielded (two commits typed past it), or a field changed: the learned
     * entry simply stays - nothing to clean up. */
    KEPT,
    
    /** The chip was rejected (the drag-down into the keyboard area): unlearn the entry, clear its
     * pending count, and write the casing-scoped veto for the exact surface. */
    REJECTED
}

/**
 * The result of one [LearnedCasingConfirmation] resolution step: the outcome plus the request it consumed
 * (null when nothing was consumed and the caller has nothing to settle).
 */
data class LearnedCasingConfirmationResult(
    val outcome: LearnedCasingConfirmationOutcome,
    val request: LearnedCasingConfirmationRequest?
)

/**
 * D-606: the pure state machine behind the "Groß gelernt: X" confirmation chip. Holds at most one armed
 * request; the chip pins the suggestion bar (full takeover, the same slot precedence the D-488 chip's
 * takeover uses) until it is resolved one of three ways:
 *
 * - **Tap = keep** ([confirm]) - the learning was deliberate; the entry written by the arming promotion
 *   simply stays. (The D-488 chip's tap is the *only* path that writes; here the write already happened,
 *   so a tap only confirms the status quo.)
 * - **Drag down to the keyboard = reject** ([reject]) - the one path that changes anything: unlearn +
 *   casing-scoped veto for the exact surface.
 * - **Ignore = keep** ([onCommit]): the keyboard keeps working while the chip is up, and each subsequently
 *   committed word counts; the second one yields the bar with the entry kept. Ignoring therefore never
 *   unlearns - exactly the mirror of the D-488 invariant, where ignoring never blacklists: both chips are
 *   decided by acting, never by typing on. A field change ([dismiss]) keeps the entry too - leaving the
 *   field says nothing about a learning that already happened.
 *
 * Free of any Android dependency so it can be unit-tested on the JVM; the service owns rendering and
 * the actual store writes.
 */
class LearnedCasingConfirmation {
    
    /** The currently armed request, or null while no chip is up. */
    var pending: LearnedCasingConfirmationRequest? = null
        private set
    
    private var commitsSinceArmed = 0
    
    /**
     * Arms [request], unless a request is already pending - the first one wins (a word committed again
     * while its own chip is up re-enters the promotion path and must not reset the yield counter; the
     * learnedCasingOf reinforcement branch in the caller's learnWord makes that shape unreachable anyway).
     *
     * @return true when [request] was armed, false when an earlier request is still pending
     */
    fun arm(request: LearnedCasingConfirmationRequest): Boolean {
        if (pending != null) {
            return false
        }
        pending = request
        commitsSinceArmed = 0
        return true
    }
    
    /**
     * One subsequently committed word while the chip is up. The first commit keeps the chip up (the
     * user may simply be finishing the sentence they are in); the second yields the bar as an explicit
     * keep - the learning stands, the chip goes away without any store write.
     */
    fun onCommit(): LearnedCasingConfirmationResult {
        val request = pending ?: return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.NONE, null)
        commitsSinceArmed++
        if (commitsSinceArmed < YIELD_AFTER_COMMITS) {
            return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.NONE, null)
        }
        return kept()
    }
    
    /** The chip was tapped: the request is consumed as an explicit keep - the entry stays. */
    fun confirm(): LearnedCasingConfirmationResult {
        val request = pending ?: return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.NONE, null)
        return kept()
    }
    
    /**
     * The field changed while the chip was up (the same defensive field-exit rule the D-488 chip
     * follows, mirrored here with the opposite polarity): the chip never carries over into the next
     * field, and the entry - a learning that already happened - stays. Deliberately *not* the reject:
     * leaving a field is not a statement about the learned casing.
     */
    fun dismiss(): LearnedCasingConfirmationResult {
        val request = pending ?: return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.NONE, null)
        return kept()
    }
    
    /**
     * The chip was rejected (the drag-down into the keyboard area) - consumed as the one active
     * rejection: the caller unlearns the entry and writes the casing-scoped veto.
     */
    fun reject(): LearnedCasingConfirmationResult {
        val request = pending ?: return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.NONE, null)
        pending = null
        return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.REJECTED, request)
    }
    
    private fun kept(): LearnedCasingConfirmationResult {
        val request = pending
        pending = null
        return LearnedCasingConfirmationResult(LearnedCasingConfirmationOutcome.KEPT, request)
    }
    
    companion object {
        
        /**
         * How many words committed while the chip is up count as "the user is ignoring it". Two: one
         * may still be part of the sentence that triggered the promotion; a second means the user has
         * typed on past the chip without acting - the same yield threshold [BlacklistConfirmation]
         * uses, so the two takeover chips behave identically to someone typing through them.
         */
        const val YIELD_AFTER_COMMITS = 2
    }
}
