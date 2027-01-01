// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.codemode

/**
 * D-729: when the code mode is on, in which everything stays exactly as it is typed. It is switched on by hand, because no app says
 * reliably that its field takes code: either for the current field only, or remembered for the app. Without any Android dependency,
 * like `IncognitoPolicy`.
 */
object CodeModePolicy {
    
    /**
     * Where the mode stands in the current field.
     *
     * @property manualOn whether it was switched on for this field only
     * @property appRemembered whether the app of the field is remembered
     * @property fieldOverrideOff whether it was switched off in this field although the app is remembered
     */
    data class State(val manualOn: Boolean = false, val appRemembered: Boolean = false, val fieldOverrideOff: Boolean = false) {
        
        val effective: Boolean
            get() = manualOn || appRemembered && !fieldOverrideOff
    }
    
    /**
     * What tells one field from another.
     *
     * @property packageName the app of the field
     * @property fieldId its view id; 0 or less if the app gives none, as browsers do
     */
    data class Field(val packageName: String?, val fieldId: Int)
    
    /**
     * Whether an input start belongs to the field that had the focus before. Some apps report the same field as a new one; without an id
     * it then counts as another one, so that the mode rather ends too early than stays on unnoticed.
     *
     * @param restarting what Android says about the input start
     * @param previous the field before, or null if there was none
     * @param next the field that starts now
     */
    fun isSameField(restarting: Boolean, previous: Field?, next: Field): Boolean {
        return previous != null && (restarting || next.fieldId > 0 && previous == next)
    }
    
    /**
     * The state at an input start. What was switched in a field ends with it.
     *
     * @param state the state before
     * @param isSameField see [isSameField]
     * @param appRemembered whether the app of the field is remembered
     */
    fun onFieldStart(state: State, isSameField: Boolean, appRemembered: Boolean): State {
        return if (isSameField) state.copy(appRemembered = appRemembered) else State(appRemembered = appRemembered)
    }
    
    /** The state after a tap on "Code mode" or on the button in the suggestion bar. A remembered app stays remembered. */
    fun onToggle(state: State): State {
        return if (state.effective) {
            State(appRemembered = state.appRemembered, fieldOverrideOff = state.appRemembered)
        } else {
            State(manualOn = !state.appRemembered, appRemembered = state.appRemembered)
        }
    }
    
    /** The state after a tap on "Code mode for this app"; the caller remembers or forgets the app accordingly. */
    fun onToggleApp(state: State): State = State(appRemembered = !state.appRemembered)
}
