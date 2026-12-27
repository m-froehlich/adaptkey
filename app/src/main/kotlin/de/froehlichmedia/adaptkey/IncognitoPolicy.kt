// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * D-669: the pure decision behind the incognito mode - the platform's
 * `IME_FLAG_NO_PERSONALIZED_LEARNING` (API 26) plus the extra row's manual incognito toggle, joined
 * into one field mode. Extracted from the service so the flag decode and the toggle's state machine
 * are JVM-unit-testable without any Android dependency, matching this project's usual split between
 * pure policy and Android glue (the `LoginFieldDetector`/`DeferredSpacePolicy` precedents). The
 * service keeps the three live inputs this policy works on as plain booleans: the focused field's
 * own flag (re-decoded fresh in `onStartInput`), the manual session state, and the per-field OFF
 * override.
 *
 * What the mode means once effective is decided by the guards, not here: nothing is learned from
 * the field, nothing personal is read into the suggestion bar (candidates from the bundled
 * dictionary and the bundled bigram tables only), touch-zone learning freezes for the field
 * (write-only - the learned model still drives key resolution), and diagnostics deliberately keep
 * logging (the user's 2026-12-21 call: the log is settings-gated, default off, on-device only).
 */
object IncognitoPolicy {
    
    // android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING as a plain Int literal -
    // keeps this class free of any android.* import, so it needs no Robolectric shadow to unit-test.
    // Verified via javap against android-35's real android.jar (16777216 = 1 << 24), the same
    // verify-don't-assume discipline LoginFieldDetector's own constants follow. Deliberately NOT
    // merged with TYPE_TEXT_FLAG_NO_SUGGESTIONS: the platform doc says an IME with a distinct
    // personalized-learning concept must keep the two apart, and AdaptKey has that concept
    // (noSuggestionsField stays own-app-only, D-303).
    private const val FLAG_NO_PERSONALIZED_LEARNING = 0x01000000
    
    /**
     * Whether the focused field asked for no personalized learning, from the raw `EditorInfo.imeOptions`
     * (masked here itself, so a call site cannot forget the mask - the `LoginFieldDetector.isPasswordField`
     * precedent).
     */
    fun isFlagged(imeOptions: Int): Boolean {
        return imeOptions and FLAG_NO_PERSONALIZED_LEARNING != 0
    }
    
    /**
     * The incognito state for one moment: where the mode currently stands across its three sources.
     *
     * @property sessionOn the manual session state - ON until the user taps it off, persisting across
     *   field changes (this is what pins the extra row open); in-memory for the service's lifetime
     * @property fieldOverrideOff a per-field OFF override, set only by tapping the flag-pressed button
     *   off; dies at every field change (the `credentialModeManuallyActivated` reset precedent)
     * @property flagged whether the focused field itself sent the platform flag (per-field)
     */
    data class State(
        val sessionOn: Boolean,
        val fieldOverrideOff: Boolean,
        val flagged: Boolean
    ) {
        /** The mode the guards consult: the session wins, otherwise the flag unless overridden off. */
        val effective: Boolean
            get() = sessionOn || (flagged && !fieldOverrideOff)
    }
    
    /** A fresh field's state: the per-field override dies, the flag is re-decoded, the session persists. */
    fun forNewField(sessionOn: Boolean, imeOptions: Int): State {
        return State(sessionOn = sessionOn, fieldOverrideOff = false, flagged = isFlagged(imeOptions))
    }
    
    /**
     * Whether [state] pins the extra row open, so that swiping down neither closes it nor hides the
     * keyboard. The app's own try-it-out field (D-671) is the exception: it is flagged, but the gesture must
     * be possible to try there. A manual session pins the row everywhere.
     *
     * @param ownField whether the focused field belongs to AdaptKey itself
     */
    fun pinsRow(state: State, ownField: Boolean): Boolean {
        return state.effective && (state.sessionOn || !ownField)
    }
    
    /**
     * The extra row's toggle tap, per the confirmed state model (2026-12-21): the tap always flips the
     * *effective* mode, and where the mode came from decides what the tap moves.
     *
     * - Unflagged field, session off: the tap starts the manual session (the row pins open).
     * - Unflagged field, session on: the tap ends it (the row closes immediately).
     * - Flagged field, session off, flag-pressed: the tap sets the per-field OFF override - this field
     *   only; the next field re-evaluates its own flag.
     * - Flagged field, override already set: the tap clears it (pressed again).
     * - Flagged field, session on: the tap ends the session AND sets the override, so the just-expressed
     *   wish holds for this field instead of the flag pressing the button straight back on.
     */
    fun onToggle(state: State): State {
        return when {
            state.sessionOn -> State(
                sessionOn = false,
                fieldOverrideOff = state.flagged,
                flagged = state.flagged
            )
            state.flagged && !state.fieldOverrideOff -> state.copy(fieldOverrideOff = true)
            state.flagged -> state.copy(fieldOverrideOff = false)
            else -> State(sessionOn = true, fieldOverrideOff = false, flagged = state.flagged)
        }
    }
}
