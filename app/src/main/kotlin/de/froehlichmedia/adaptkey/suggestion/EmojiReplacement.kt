// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-682: a word that an emoji chip has just replaced, and how Backspace brings it back: at once, or with the second of two fast taps
 * if the user has chosen that for corrections (D-348). Then the first tap only deletes the emoji.
 *
 * @property word the replaced word as it stood there
 * @property emoji the emoji in its place
 * @property before up to [LOOKBACK] characters before the word
 * @property isEmojiDeleted whether the first of two taps has deleted the emoji
 */
data class EmojiReplacement(val word: String, val emoji: String, val before: String, val isEmojiDeleted: Boolean = false) {
    
    /** What a Backspace does. */
    enum class Step {
        
        /** The word comes back, in place of the emoji if that still stands there. */
        RESTORE,
        
        /** The whole emoji goes, and a second fast tap may follow. */
        DELETE_EMOJI,
        
        /** An ordinary Backspace on white space typed after the emoji; the word can still come back. */
        ORDINARY,
        
        /** An ordinary Backspace; the word can no longer come back. */
        OVER
    }
    
    /** How many characters before the caret [step] needs to see. */
    val lookback: Int get() = LOOKBACK + if (isEmojiDeleted) 0 else emoji.length
    
    /**
     * @param text the last [lookback] characters before the caret
     * @param needsTwoTaps whether the user wants two fast taps
     * @param isSecondTap whether this tap follows another Backspace fast enough
     *
     * @return what the Backspace does
     */
    fun step(text: String, needsTwoTaps: Boolean, isSecondTap: Boolean): Step = when {
        isEmojiDeleted -> if (isSecondTap && text == before) Step.RESTORE else Step.OVER
        text == before + emoji -> if (!needsTwoTaps || isSecondTap) Step.RESTORE else Step.DELETE_EMOJI
        text.lastOrNull()?.isWhitespace() == true -> Step.ORDINARY
        else -> Step.OVER
    }
    
    companion object {
        
        /** The length of [before], unless the text is shorter. */
        const val LOOKBACK = 32
    }
}
