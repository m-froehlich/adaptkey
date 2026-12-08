// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * Whether a key's corner glyphs (right/left hint, the "±" sign-flip glyph, the "◢" more-alternatives
 * triangle) are drawn. Pure policy kept out of [AdaptKeyboardView] so it is unit-testable.
 *
 * Draw-only: hiding the corners never touches [Key.hint], [Key.leftHint] or [Key.alternatives], so the
 * long-press popup and its default commit keep working.
 */
object KeyCornerHints {
    
    /**
     * @param keyCode the key's [KeyCode]
     * @param showKeyHints the user setting "Show long-press symbols on keys"
     */
    fun visible(keyCode: KeyCode, showKeyHints: Boolean): Boolean {
        // The combined `?123` key never shows a corner - it already reads "?123".
        return showKeyHints && keyCode != KeyCode.SYMBOL
    }
}
