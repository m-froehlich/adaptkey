// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

/**
 * D-647: the suppression rule between the double-shift round's two tips (Nutzer-Vorgabe, plan
 * `double-shift-case-round.md` §3.3): the reclaim tip (B) exists to TEACH the retroactive
 * double-shift case trick. A user who has already performed the case change directly - the
 * case-change tip (A) has fired - has demonstrated the feature themselves, and the demonstration
 * replaces the lesson: Tip B never arms after that.
 *
 * The service evaluates this at Tip B's arming site (`reclaimWordAtCaret`'s success tail) with the
 * fresh [FeatureTipStore] flag read the plan pins (never cached, so the feature-overview reset
 * keeps working without a restart); kept as its own named rule so the pin test rides the pure
 * machine tests (the [GestureTipQueue] shape) instead of an inline condition nobody can test.
 */
object DoubleShiftTipPolicy {
    
    /**
     * @param caseChangeTipShown whether the case-change tip has already fired on this install
     *        ([FeatureTipStore.isShown] for [FeatureTipId.CASE_CHANGE], read at the arming moment)
     * @return whether the reclaim tip may arm: only when the case change has NOT been demonstrated
     */
    fun mayArmReclaimTip(caseChangeTipShown: Boolean): Boolean = !caseChangeTipShown
}
