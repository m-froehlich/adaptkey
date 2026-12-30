// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * Which of the keyboard's input surfaces is currently shown (L-03): the base letter layout, the
 * numeric/symbol layer (?123), the emoji panel, or the clipboard history (V-05).
 */
enum class InputSurface {
    LETTERS,
    SYMBOLS,
    EMOJI,
    CLIPBOARD;
    
    /** Whether a panel of its own takes the place of the keys. */
    val isPanel: Boolean
        get() = this == EMOJI || this == CLIPBOARD
}
