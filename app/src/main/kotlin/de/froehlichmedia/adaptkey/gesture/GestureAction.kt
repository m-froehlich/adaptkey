// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.gesture

/**
 * The action a recognised keyboard swipe maps to (§4). [NONE] means the swipe carries no behaviour
 * for the key it started on and the touch should be ignored as a gesture.
 */
enum class GestureAction {
    NONE,
    
    /** G-02: a left swipe on the backspace key deletes the whole previous word. */
    DELETE_WORD,
    
    /** G-03: a downward swipe anywhere on the keyboard dismisses it. */
    DISMISS_KEYBOARD,
    
    /** G-01: a left swipe on the space bar switches to the previous input language. */
    LANGUAGE_PREV,
    
    /** G-01: a right swipe on the space bar switches to the next input language. */
    LANGUAGE_NEXT,
    
    // L-03's OPEN_SYMBOL_LAYER (the combined key's upward layer switch) retired with D-635: the number
    // layer is auto-only plus the kept long-press, so no swipe action leads there any more.
    
    /** D-19: a right swipe across the key field advances to the next surface/page (letters → symbols → numbers). */
    SWITCH_SURFACE_NEXT,
    
    /** D-19: a left swipe across the key field goes back to the previous surface/page. */
    SWITCH_SURFACE_PREV,
    
    /** §48: an upward swipe anywhere on the keyboard (except the combined key, whose swipe stays swallowed since D-635) reveals the settings row. */
    OPEN_SETTINGS_ROW,
    
    /**
     * D-632: a swipe (left, right or up) on the letters surface's period/comma keys opens their alt
     * popup immediately - no long-press wait. The view consumes this action itself: the popup is view
     * mechanics (it opens mid-stroke and the same touch's release commits through the D-614 hysteresis),
     * so [de.froehlichmedia.adaptkey.AdaptKeyService] never dispatches it.
     */
    OPEN_ALT_POPUP
}
