// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * D-650: the pure decision behind the deferred A-12 sentence-punctuation auto-space (D-262/D-416/D-320)
 * - extracted verbatim from the service's `shouldMaterializeSpace` so the guard decisions are
 * JVM-unit-testable, matching this project's usual split between pure policy and Android glue (the
 * `LoginFieldDetector` precedent). The service keeps the two live reads this policy receives as plain
 * values: whether Shift is currently armed (`isUpperArmed()`) and whether the caret position is a
 * sentence start (`sentenceStartBefore()`), both re-derived fresh from the real document at the call
 * site under the D-416 "read fresh, never trust a stored flag" philosophy.
 *
 * @property pendingMark the mark a space is pending against (`.`/`!`/`?`/`,`, possibly under a closing
 * quote), resolved from the document by the caller - `null` when none is pending
 */
object DeferredSpacePolicy {
    
    // D-416-followup: the subset of the sentence punctuation that ever arms a capital in the first place -
    // used to decide whether an explicit lower-case override right there should also suppress the deferred
    // space. A comma is deliberately excluded: it never arms a capital, so "caps is currently off" is
    // simply its normal, expected state, not a signal of anything the user explicitly did. (Lifted from
    // the service's companion constant of the same name - this policy is its only consumer.)
    const val SENTENCE_TERMINATORS = ".!?"
    
    /**
     * Whether a deferred A-12 space should actually be materialised before the character about to
     * start, given [pendingMark]. For a genuine sentence terminator ([SENTENCE_TERMINATORS]), a
     * disarmed Shift is treated as a deliberate "continue directly, no separator" override -
     * suppressing the space along with the capital - **only** when the position genuinely would have
     * auto-armed a capital in the first place ([sentenceStart] true). A comma is exempt outright - it
     * never arms a capital in the first place, so Caps being off there carries no such signal and the
     * space still materialises as always.
     *
     * D-404-followup (history, carried from the service function this decision was extracted from):
     * the original version assumed [upperArmed] could only be false for a terminator because of that
     * explicit user override - true for an ordinary sentence end, but wrong for a known abbreviation/
     * enumerator ("bzgl.", "1.") deliberately excluded from sentence-start auto-arming in the first
     * place (§6's own "No Sentence Start After Known Abbreviations and Enumerators" rule) - there,
     * Caps is *correctly* off with nothing to override at all, and the missing sentence-start check
     * silently suppressed the space too, even though two genuinely separate tokens are still being
     * typed. Reported directly: the space-key's own pending dot stayed lit (a space genuinely was
     * still pending), but no space actually materialised once the next letter arrived.
     *
     * D-650: a password field never materialises the deferred space - the reported bug (a password
     * typed through a period/comma grew a trailing space at the latest when the next character
     * landed). The whole deferred-space mechanism bypasses login/URL/no-suggestions fields at its
     * arming site already (`handlePunctuationDelimiter`'s own early return); the materialisation is
     * the *other* half of the same mechanism, and it read the document fresh - so a mark left in the
     * field's own text (typed before the field was classified, pre-filled content, an external
     * writer's edit) still armed a materialisation here with no field awareness at all. The
     * [isPasswordField] gate closes exactly that gap for the reported class; it sits inside the
     * decision so all three of the service's materialisation sites (the ordinary CHAR branch, the
     * long-press letter path, the emoji commit) share the one answer.
     *
     * @param isPasswordField whether the focused field is a password field in the D-650 sense
     * (`LoginFieldDetector.isPasswordField`, beside `urlMode`/`emailMode` in `onStartInput`)
     * @param pendingMark the pending mark, or `null` when none is pending
     * @param upperArmed whether a one-shot Shift is armed or Caps Lock is engaged
     * @param sentenceStart whether the caret position is a sentence start (fresh re-derivation)
     * @return true when a real space should be committed before the next character
     */
    fun shouldMaterializeSpace(
        isPasswordField: Boolean,
        pendingMark: Char?,
        upperArmed: Boolean,
        sentenceStart: Boolean
    ): Boolean {
        if (isPasswordField) {
            return false
        }
        if (pendingMark == null) {
            return false
        }
        if (pendingMark !in SENTENCE_TERMINATORS) {
            return true
        }
        return upperArmed || !sentenceStart
    }
}
