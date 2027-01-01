// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

/**
 * D-626/D-627: the gesture-tip queue for EXISTING installs. Gestures have no natural "first use"
 * event (whoever performs one already knows it), so they cannot ride the event tips' trigger
 * shape - they are scheduled instead: one gesture tip per keyboard session, in the fixed
 * [SESSION_ORDER], until every gesture has been announced once. The service starts a session by
 * calling [onSessionStarted] with the store's shown-flags (the remaining queue is derived from
 * them, no extra persistence of its own), and calls [onWordCommitted] from the word-commit tail.
 *
 * Pacing rules (Nutzer-Calls §4 of plan `feature-tips-rollout.md`, all as recommended):
 * - **Grace**: the session's first commits stay tip-free ([SESSION_GRACE_COMMITS]) - the tip must
 *   not hijack the very moment the user sits down to type.
 * - **At most one per session**: after the queue serves once, it stays silent until the next
 *   session; a missed slot (another tip was active at the grace commit) simply lapses with the
 *   session.
 * - **Event tips always outrank the queue**: while [FeatureTips.active] holds any tip, the queue
 *   refuses; if an event tip's budget expires in the very commit that frees the queue, the queue
 *   may serve in that same commit (the bar is genuinely free again).
 *
 * Free of any Android dependency so the pacing logic can be unit-tested on the JVM; the service
 * owns persistence ([FeatureTipStore.markShown] after a successful arm) and rendering.
 */
class GestureTipQueue(private val graceCommits: Int = SESSION_GRACE_COMMITS) {
    
    private var remaining: List<FeatureTipId> = emptyList()
    private var commitsInSession = 0
    private var servedThisSession = false
    private var isPromotionOpen = false
    
    /**
     * Starts a new session: the remaining queue is [SESSION_ORDER] minus everything already shown
     * (derived from the store, never persisted separately), and the grace counter resets.
     */
    fun onSessionStarted(shownIds: Set<FeatureTipId>) {
        remaining = SESSION_ORDER.filterNot { it in shownIds }
        isPromotionOpen = FeatureTipId.LLM_PROMOTION !in shownIds
        commitsInSession = 0
        servedThisSession = false
    }
    
    /**
     * One word committed in this session (the caller runs this from the word-commit tail, after
     * [FeatureTips.onWordCommitted] - so an arming here can never be ticked by the serving commit).
     *
     * The slot comes due exactly at [graceCommits]: whatever happens in THAT commit consumes it
     * (D-627's "a missed slot lapses with the session") - served when the bar is free, lapsed when
     * an event tip held it. Blocking before the threshold, by contrast, consumes nothing: the
     * queue simply waits.
     *
     * @param otherTipActive whether a tip is currently active ([FeatureTips.active] != null) -
     *        event tips always outrank the queue
     * @param isPromotionDue D-725: whether the mini-LLM is to be promoted, which then comes before the gestures; only asked
     *        when the slot is due
     * @return the tip to arm NOW (the caller persists it via
     *         `FeatureTipStore.markShown` right after), or null when nothing may serve this commit
     */
    fun onWordCommitted(otherTipActive: Boolean, isPromotionDue: () -> Boolean = { false }): FeatureTipId? {
        if ((remaining.isEmpty() && !isPromotionOpen) || servedThisSession) {
            return null
        }
        commitsInSession++
        if (commitsInSession < graceCommits) {
            return null
        }
        // The slot is due - it is consumed now, served or lapsed.
        servedThisSession = true
        if (otherTipActive) {
            return null
        }
        if (isPromotionOpen && isPromotionDue()) {
            isPromotionOpen = false
            return FeatureTipId.LLM_PROMOTION
        }
        val head = remaining.firstOrNull() ?: return null
        remaining = remaining.drop(1)
        return head
    }
    
    companion object {
        
        /**
         * D-626: the fixed reveal order (Nutzer-Call §4 call 4) - by everyday usefulness:
         * the page swipe (letters/numbers/symbols), the backspace word delete, the space-hold
         * cursor control, the space language swipe, and last the swipe-down dismiss (the least
         * value-dense; every keyboard user knows hiding a keyboard).
         */
        val SESSION_ORDER = listOf(
            FeatureTipId.GESTURE_PAGE_SWIPE,
            FeatureTipId.GESTURE_WORD_DELETE,
            FeatureTipId.GESTURE_CURSOR_CONTROL,
            FeatureTipId.GESTURE_LANGUAGE_SWIPE,
            FeatureTipId.GESTURE_DISMISS
        )
        
        /**
         * D-627: the session's first commits stay tip-free. Ten: a few real words to settle into
         * typing, few enough that a short session still reaches the slot. Named tuning material,
         * like [FeatureTips.COMMIT_BUDGET].
         */
        const val SESSION_GRACE_COMMITS = 10
    }
}
