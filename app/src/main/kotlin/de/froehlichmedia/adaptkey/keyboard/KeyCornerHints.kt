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
     * @param showAltHints the user setting D-636 ("the corner alt-hint glyphs are drawn")
     */
    fun visible(keyCode: KeyCode, showAltHints: Boolean): Boolean {
        // The combined `?123` key never shows a corner - it already reads "?123".
        return showAltHints && keyCode != KeyCode.SYMBOL
    }
    
    /**
     * Whether a key without a right corner glyph shows the "◢" triangle there. A letter with a left corner does not (D-727): its
     * corner already announces the long press.
     *
     * @param key the key
     *
     * @return true if the triangle is drawn
     */
    fun showsMoreTriangle(key: Key): Boolean {
        return key.alternatives.size >= 2 && (key.leftHint == null || key.char?.isLetter() != true)
    }
}
