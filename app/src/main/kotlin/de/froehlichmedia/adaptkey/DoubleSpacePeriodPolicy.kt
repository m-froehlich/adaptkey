// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * D-670: the pure decision behind the double-space → period gesture (the classic smart punctuation,
 * Gboard/SwiftKey muscle memory) - a second Space pressed within the shared double-tap window turns
 * the just-written trailing space into a sentence period. Extracted as a plain decision object in the
 * [DeferredSpacePolicy] split (pure policy JVM-testable, the service keeps the live reads), with one
 * deliberate difference: the conversion is not a decision the service re-derives per call site - it
 * has exactly one trigger site, the ordinary `KeyCode.SPACE` branch of `handleKey`.
 *
 * The gesture's contract, agreed in the planning chat (2026-12-21):
 *
 * - **The first Space behaves exactly as today in every case.** Only the *second* Space press is
 *   reinterpreted, and only when it can be - otherwise it falls through to the ordinary space path
 *   unchanged, so A-12's own "an explicit Space is simply an ordinary Space press" bullet stays
 *   literally true.
 * - **The conversion is a genuine period commit, not a physical ". " write**: the service deletes the
 *   trailing space and feeds `'.'` through `handlePunctuationDelimiter` - the exact path a typed
 *   period takes. Everything downstream is therefore free and untouched: the D-416 pending auto-space
 *   arms (the space-key dot lights, the gesture's visible confirmation), the §6 sentence-start
 *   capital arms live (D-405/D-406), D-651 cuts the n-gram chain, D-370's closing-quote carry
 *   applies, and the commit itself closes the A-07/D-348 revert window (a non-whitespace commit
 *   forecloses it, D-265's rule inside `finalizeAndCommit`). No new state kind, no second flavour of
 *   "sentence end" - the post-gesture document is byte-identical to a manually typed period.
 * - **The precondition is read fresh from the real document** (the D-416 "never trust a stored flag"
 *   discipline): the character immediately before the caret must genuinely be the written space, and
 *   the character before *that* one a word character ([isTriggerChar]) - a letter or a digit. The
 *   digit admits the `"1. "` list idiom; D-320's decimal glue is untouched by this (it needs a digit
 *   *before* the mark, where here a space separates). Punctuation (`"…"`, `")"`, `"-"`, a quote), an
 *   emoji and a second space never trigger - which is also what makes the D-416 case
 *   `"Wort." + Space + Space` a non-case: the first Space resolves the pending state ordinarily, the
 *   second reads a `.` before it and stays ordinary (`"Wort.  "`, never `".."`).
 * - **The window breaks like D-489's Shift pair** - any keystroke on a key other than Space, a
 *   long-press and its popup alternative, the D-269 selection consumption, a genuine external caret
 *   move (broken in the debounced caret-move reclaim's genuine-move branch, where the ledger's
 *   own-commit early-out has already exempted our own commit's echo - breaking in
 *   `onUpdateSelection` itself is what killed every pair in the first device round) and every field
 *   change. The service zeroes its timestamp at those sites; this policy only ever sees the
 *   precomputed [withinWindow] answer. A chip or glide acceptance's `suggestionTrailingSpace`
 *   counts as a valid "first space" (`"gut"` + chip + fast Space converts), so those commit sites
 *   arm the window like the Space key itself does.
 * - **A Space tap carrying a T-05 letter-ambiguity verdict never converts** ([letterAmbiguousTap]) -
 *   that tap carries A-06's merge intent and must keep its ordinary meaning.
 *
 * The service folds its field gates into one boolean ([fieldAllowsConversion]): no conversion in
 * URL/email/login fields (E-01/U-01 - the same exclusion A-12's deferred space already applies, and
 * a period inside a domain or address must never grow), no-suggestions fields, or password fields
 * (the D-650 Password Field Hygiene field concept, the same gate family as the deferred-space line).
 * The incognito mode (D-669) deliberately does NOT gate the gesture - it is neither a learning nor a
 * personal read, and D-669 explicitly left the D-416 auto-space line unchanged there.
 *
 * Cleanup needs one Backspace: nothing has been typed since the mark committed, so A-12's
 * direct-mark-delete rule removes the period outright - the gesture is fully undone with a single
 * press, without any undo machinery of its own (the user's call: no dedicated undo window, no
 * D-348 involvement; Gboard has no revert at all).
 */
object DoubleSpacePeriodPolicy {
    
    /**
     * Whether [c] may stand before the first space of the gesture: a letter (any script - the
     * trigger alphabet is deliberately not language-gated, matching [Character.isLetter]'s own
     * breadth, so a Greek or Cyrillic word ends a sentence just as well) or a digit (the
     * `"1. "` enumerator idiom). Everything else - punctuation, whitespace, a quote, an emoji -
     * keeps the gesture off.
     */
    fun isTriggerChar(c: Char): Boolean = c.isLetter() || c.isDigit()
    
    /**
     * Whether the Space press currently being handled converts the trailing space into a period
     * (`true`), or falls through to the ordinary space path (`false`). All parameters are read
     * fresh at the call site; none is cached anywhere.
     *
     * @param featureEnabled the C-29 switch (`double_space_period`, default on - an explicitly
     *   stored Off keeps the space key byte-identical to today)
     * @param fieldAllowsConversion the service's folded field gate: true only in a plain text
     *   field that is neither login/email/URL nor no-suggestions nor a password field
     * @param withinWindow whether the trailing space was written within
     *   `settings.doubleTapDelayMs` (the G-05 window, shared with D-348/D-361) and no break
     *   site fired since - false when no space write is armed at all
     * @param trailingChar the character immediately before the caret, read from the real document
     *   - `null` when nothing is there (an empty document, or a composing state whose lookback
     *   the caller does not even attempt)
     * @param charBeforeTrailing the character before [trailingChar], from the same read
     * @param composingEmpty whether no token is composing - a Space press that would finalise a
     *   composing word (D-119's mid-word split territory) is always an ordinary delimiter press
     * @param letterAmbiguousTap whether this tap carries a T-05 `LETTER_AMBIGUOUS` verdict (the
     *   upper-band Space whose inferred letter feeds A-06's merge) - such a tap never converts
     * @return true when the trailing space is to be deleted and a period committed in its place
     */
    fun shouldConvert(
        featureEnabled: Boolean,
        fieldAllowsConversion: Boolean,
        withinWindow: Boolean,
        trailingChar: Char?,
        charBeforeTrailing: Char?,
        composingEmpty: Boolean,
        letterAmbiguousTap: Boolean
    ): Boolean {
        if (!featureEnabled) {
            return false
        }
        if (!fieldAllowsConversion) {
            return false
        }
        if (!withinWindow) {
            return false
        }
        // Document-grounded, not state-grounded: the space this gesture would convert must
        // genuinely sit before the caret right now. This is what makes the gesture self-limiting -
        // after a conversion the document trails the period, so a further Space press cannot
        // reconvert no matter what any timestamp says.
        if (trailingChar == null || trailingChar != ' ') {
            return false
        }
        if (charBeforeTrailing == null || !isTriggerChar(charBeforeTrailing)) {
            return false
        }
        if (!composingEmpty) {
            return false
        }
        if (letterAmbiguousTap) {
            return false
        }
        return true
    }
}
