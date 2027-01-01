// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

/**
 * D-559/D-560: the feature tips' catalog. One entry per automatically-acting feature that gets a
 * first-use announcement in the suggestion bar; each id owns its trigger site (in the service) and
 * its string set. [AUTOCORRECT] is the first; the plan's outlook table (plan `feature-tips.md`,
 * section "Ausblick") lists the candidates for later ids.
 */
enum class FeatureTipId {
    
    /**
     * The install's first still-unannounced silent correction - a word replacement (dictionary
     * autocorrect, umlaut restoration, D-39 raw-coordinate repair), an A-05 split, an A-06 merge or
     * a D-391 fusion. Deliberately NOT triggered by §6 capitalisation (a different feature with its
     * own future tip, and one that fires at nearly every sentence start) and never by a chip tap
     * (a user action, not the app acting on its own).
     */
    AUTOCORRECT,
    
    /**
     * D-619: the first push of the clipboard chips (D-36/D-266) - the moment a fresh field opens
     * and the clipboard still holds a fresh clip. Arming at the SHOWING, never at a tap (the tap
     * might never happen); the takeover lands on the next ordinary refresh, so the chip moment
     * itself is never covered (the chips push directly, past the tip injector).
     */
    CLIPBOARD_CHIPS,
    
    /** D-676: the first opening of the clipboard history. Shown at once, while the clips it explains are in view. */
    CLIPBOARD_HISTORY,
    
    /**
     * D-620: the first emoji-search result commit (D-317) - the proof of value, not merely
     * entering the capture mode.
     */
    EMOJI_SEARCH,
    
    /**
     * D-621: the first accepted next-word prediction - a [de.froehlichmedia.adaptkey.suggestion.
     * SuggestionController.Kind.NORMAL] chip tapped with empty composing (the D-43
     * prediction/time/speedUnit acceptance path).
     */
    NEXTWORD_ACCEPT,
    
    /**
     * D-622: the first D-130 sustained-language promotion - the moment the keyboard followed the
     * user's language switch on its own. Beside the existing toast, not instead of it; the chip
     * text carries the promoted language's label and teaches the G-01 space swipe.
     */
    LANGUAGE_PROMOTION,
    
    /**
     * D-623: the first successfully resolved glide stroke (D-516/G-09). Only reachable with the
     * glide opt-in active - without it this tip never fires, by design.
     */
    GLIDE,
    
    /**
     * D-624 / D-694: the first word in the bar that the mini-LLM put into another form. The tip explains the amber letters.
     */
    TIER3_REFINE,
    
    /** D-684: the first word of the second language in the bar. Armed when it is shown, not at a tap that may never come. */
    SECOND_LANGUAGE,
    
    /** D-682: the first emoji offered for a typed word. Armed when it is shown, like [SECOND_LANGUAGE]. */
    EMOJI_CHIP,
    
    /** D-677: the first text snippet inserted. Armed at the tap, as the tip would otherwise hide the very chip it explains. */
    SNIPPETS,
    
    /** D-729: the code mode switched on for the first time. Shown at once, while the button it explains has just appeared beside it. */
    CODE_MODE,
    
    /**
     * D-632: the first swipe-opened period/comma alt popup - the instant-popup gesture itself is the
     * trigger (both of the view's swipe-open sites report it, the mid-stroke open and the fast-flick
     * release commit). Armed at the OPENING: the selection-commit moment belongs to the finger, the
     * popup never covers the tip (the takeover lands on the next ordinary refresh, the D-619 shape).
     */
    ALT_SWIPE,
    
    /**
     * D-642: the space-bar update marker's first VISIBLE switch-on (D-593/D-594) - the visible
     * marker event, never the catalog's mere knowledge of a pending update: armed at the label
     * refresh whose push actually turns the marker on (the letters surface's labelled space key;
     * the D-334-suppressed case never arms, the predicate is false there by construction). The chip
     * teaches the D-595 shortcut - long-press on space opens the language packs screen, highlighted.
     * Existing installs arm at their next pending-update display; a discarded arming (another tip
     * active) leaves the flag unwritten, so the next marker-visible refresh tries again.
     */
    SPACE_UPDATE_SHORTCUT,
    
    /**
     * D-647: the first completed retroactive double-shift case change - G-05's flip actually
     * changing the composing token (a no-op flip on a non-letter first character never arms). The
     * D-646 learning migration has already been queued behind the flip when this fires; armed
     * AFTER the action's text rewrite and migration call, never over the action moment itself (the
     * D-619 discipline - the takeover lands on the next ordinary refresh). The chip explains the
     * trick in full: repeated flips cycle the case, suggestions and learnings follow the text.
     */
    CASE_CHANGE,
    
    /**
     * D-647: the first successful retroactive reclaim - a committed word pulled back into
     * composing, whatever path performed it (the manual Reclaim chip, the reactive caret-move
     * reclaim and the backspace reclaims all funnel through reclaimWordAtCaret). Armed after the
     * reclaim's own refresh, teaching that a double-tap on Shift changes the reclaimed word's
     * case. The Nutzer-Vorgabe suppression: once the case change has been demonstrated directly
     * (the [CASE_CHANGE] tip has fired), this tip never arms - the demonstration replaces the
     * lesson ([DoubleShiftTipPolicy], read fresh at the arming site).
     */
    RECLAIM_CASE,
    
    /**
     * D-670: the first successful double-space → period conversion - two fast Spaces at a word end
     * made the first one a sentence period. Arming at the CONVERSION, never at the settings switch
     * (the demonstration is the lesson - the D-619/D-647 discipline): the takeover lands on the next
     * ordinary refresh after the gesture, and the chip teaches the window (the shared double-tap
     * delay) and the one-Backspace cleanup.
     */
    DOUBLE_SPACE_PERIOD,

    /**
     * D-686: the first dictation hand-off's RETURN - the enter key's long-press switched to the
     * system's voice input and the system handed the field back. Armed at the return, never at the
     * tap (the demonstration is the lesson - the D-620 discipline): the hand-off's session flag is
     * consumed in `onStartInputView`, so the chip lands right when the user is back and looking at
     * the keyboard. The no-voice-IME toast case never arms anything.
     */
    DICTATION,
    
    /**
     * D-725: tells users who set AdaptKey up long ago about the mini-LLM. Served by [GestureTipQueue] ahead of the gestures while
     * [LlmPromotion] has something to offer. The only tip whose tap leads somewhere: to the card in "Try it out".
     */
    LLM_PROMOTION,

    /**
     * D-626: the five gesture tips, served sequentially from [GestureTipQueue] for existing
     * installs - gestures have no natural "first use" event (whoever performs one already knows
     * it), so they are SCHEDULED instead: one per keyboard session, in the fixed
     * [GestureTipQueue.SESSION_ORDER], until the queue is exhausted. The ids exist so the store's
     * per-id flags and the overview page's reset treat them exactly like the event tips.
     */
    GESTURE_PAGE_SWIPE,
    GESTURE_WORD_DELETE,
    GESTURE_CURSOR_CONTROL,
    GESTURE_LANGUAGE_SWIPE,
    GESTURE_DISMISS
}

/**
 * D-563: a tip's display payload while it owns the suggestion bar - its id plus the finished chip
 * text. The service builds the text at arming time with the tip's real before/after words, so this
 * class stays free of any Android/locale dependency (the same shape that keeps
 * `BlacklistConfirmation` JVM-testable). A tap, the commit budget or a field change ends the tip;
 * nothing is ever committed by it.
 */
data class ActiveTip(val id: FeatureTipId, val chipText: String)

/**
 * D-560: the pure state machine behind the feature-tip chip. Holds at most one active tip; the chip
 * takes the suggestion bar over (D-562's takeover, injected by the service's ordinary render
 * pipeline) until it ends one of three ways:
 *
 * - **Tap = dismiss** ([onTap]) - purely informational, never commits anything.
 * - **Budget = dismiss** ([onWordCommitted]): each subsequently committed word counts; the second
 *   one yields the bar (the user's own framing: gone "nach dem nächsten oder übernächsten Wort" -
 *   two commits give the tip one word's worth of reading time without it sticking around).
 * - **Field change = dismiss** ([onFieldFinished]) - a tip never resumes across a field boundary.
 *
 * Whether a trigger may arm at all is the persistence layer's decision (`FeatureTipStore`: exactly
 * the first, still-unannounced occurrence ever shows - the user's explicit requirement, "nicht bei
 * der ersten Auto-Korrektur der App, sondern bei der ersten, die noch nicht gemeldet wurde"); this
 * machine only shapes the active window. Free of any Android dependency so it can be unit-tested on
 * the JVM; the service owns rendering, the store writes and the trigger sites, exactly like
 * `BlacklistConfirmation`'s own division of labour.
 */
class FeatureTips {
    
    /** The currently active tip, or null while no chip is up. */
    var active: ActiveTip? = null
        private set
    
    private var commitsSinceArmed = 0
    
    /**
     * Arms [id] with its finished [chipText], unless a tip is already active - the first one wins
     * (a second feature's trigger while one tip is up is dropped; it was never marked shown, so it
     * triggers again at its feature's next occurrence).
     *
     * @return true when [id] was armed - the caller marks it shown in `FeatureTipStore` right after
     *         this (D-561: at arming, i.e. the first display, never at dismissal)
     */
    fun arm(id: FeatureTipId, chipText: String): Boolean {
        if (active != null) {
            return false
        }
        active = ActiveTip(id, chipText)
        commitsSinceArmed = 0
        return true
    }
    
    /** The chip was tapped: dismissed outright, nothing committed. */
    fun onTap() {
        active = null
    }
    
    /**
     * One subsequently committed word while the tip is up. The first commit keeps it up (the user is
     * simply mid-flow; the tip stays readable for one more word), the second yields the bar - the
     * same two-commit yield `BlacklistConfirmation` established for its own chip.
     */
    fun onWordCommitted() {
        if (active == null) {
            return
        }
        commitsSinceArmed++
        if (commitsSinceArmed >= COMMIT_BUDGET) {
            active = null
        }
    }
    
    /** The input field ended (or the keyboard hid): dismissed, never resumed in the next field. */
    fun onFieldFinished() {
        active = null
    }
    
    companion object {
        
        /**
         * How many words committed while the tip is up end it: two. The tip appears at a commit
         * boundary; the first following commit is the word typed right past it, the second means the
         * user has moved on (Nutzer-Call 2026-11-18, §4 of plan `feature-tips.md`). Deliberately a
         * named, visible constant like `SuggestionBarView`'s own FLY_* and LOADING_* tuning material -
         * this number is exactly the "liest sich gut vs. nervt" knob the device round will judge.
         */
        const val COMMIT_BUDGET = 2
    }
}
