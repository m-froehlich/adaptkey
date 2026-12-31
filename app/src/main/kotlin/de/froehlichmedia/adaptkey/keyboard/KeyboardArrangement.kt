// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import de.froehlichmedia.adaptkey.touch.TypingPattern
import kotlin.math.min

/**
 * A horizontal area, in dp from the left edge of the keyboard. Like the keyboard itself it includes one [KeyboardArrangement.KEY_GAP_DP] at each end.
 *
 * @property left the left edge
 * @property width the width
 */
data class HorizontalArea(val left: Float, val width: Float) {
    
    val right: Float
        get() = left + width
}

/**
 * D-716: which form the keyboard takes and where its parts lie. All sizes are in dp.
 *
 * What counts is the width of the window, not whether the device is a tablet, so foldables and phones held sideways are covered as well.
 *
 * @property form the form
 * @property letters the letters, or their left half when the keyboard is split
 * @property rightLetters the right half of the letters when the keyboard is split, otherwise null
 * @property block the number block or number field, null at full width
 * @property pages where the number and symbol pages lie
 */
data class KeyboardArrangement(
    val form: KeyboardForm,
    val letters: HorizontalArea,
    val rightLetters: HorizontalArea?,
    val block: HorizontalArea?,
    val pages: HorizontalArea
) {
    
    /** The width the letters take together, for distances that are measured in key widths. */
    val lettersWidth: Float
        get() = letters.width + (rightLetters?.width ?: 0f)
    
    companion object {
        
        /** The space between two keys and at the edges. */
        const val KEY_GAP_DP = 5f
        
        /** From this width on the keyboard no longer takes the whole width. */
        const val WIDE_FROM_DP = 600f
        
        private const val BLOCK_COLUMNS = 3
        private const val BLOCK_PITCH_DP = 56f
        private const val MAX_LETTERS_DP = 600f
        private const val MAX_HALF_DP = 300f
        private const val MAX_PAGES_DP = 790f
        
        // Between letters and number block, measured between the keys.
        private const val NARROW_GAP_DP = 16f
        private const val NARROW_MIN_BLOCK_PITCH_DP = 48f
        
        // The dead strip between a half and the number field, measured between the keys.
        private const val MIN_STRIP_DP = 14f
        private const val MAX_STRIP_DP = 24f
        private const val SPLIT_MIN_BLOCK_PITCH_DP = 40f
        
        /** At this width the split keyboard has reached its full size; any more only widens the gaps. */
        private const val SPLIT_FULL_SIZE_FROM_DP = 800f
        
        /** From this width on the middle is out of reach for the thumbs, so the number field moves to the right half. */
        private const val FIELD_AT_RIGHT_HALF_FROM_DP = 1100f
        
        private const val BAR_HEIGHT_DP = 44f
        private const val MAX_SCREEN_SHARE = 0.5f
        private const val MIN_ROW_HEIGHT_DP = 40f
        
        /** For the pages with five rows, on a phone held sideways. */
        private const val MIN_ROW_HEIGHT_FIVE_ROWS_DP = 36f
        
        private fun blockWidth(pitch: Float): Float = BLOCK_COLUMNS * pitch + KEY_GAP_DP
        
        /** The value between [from] and [to] that belongs to [width] between [WIDE_FROM_DP] and [fullSizeFrom]. */
        private fun growing(width: Float, fullSizeFrom: Float, from: Float, to: Float): Float {
            val share = ((width - WIDE_FROM_DP) / (fullSizeFrom - WIDE_FROM_DP)).coerceIn(0f, 1f)
            return from + (to - from) * share
        }
        
        private fun fullWidth(width: Float): KeyboardArrangement {
            val all = HorizontalArea(0f, width)
            return KeyboardArrangement(KeyboardForm.FULL_WIDTH, all, null, null, all)
        }
        
        private fun narrow(width: Float, pattern: TypingPattern): KeyboardArrangement {
            val gap = NARROW_GAP_DP - 2 * KEY_GAP_DP
            val fullSize = MAX_LETTERS_DP + gap + blockWidth(BLOCK_PITCH_DP)
            val block = blockWidth(growing(width, fullSize, NARROW_MIN_BLOCK_PITCH_DP, BLOCK_PITCH_DP))
            val letters = min(MAX_LETTERS_DP, width - gap - block)
            val total = letters + gap + block
            val lettersFirst = pattern != TypingPattern.RIGHT_THUMB && pattern != TypingPattern.RIGHT_INDEX_FINGER
            val left = when (pattern) {
                TypingPattern.LEFT_THUMB, TypingPattern.LEFT_INDEX_FINGER -> 0f
                TypingPattern.RIGHT_THUMB, TypingPattern.RIGHT_INDEX_FINGER -> width - total
                TypingPattern.TWO_THUMBS, TypingPattern.UNKNOWN -> (width - total) / 2
            }
            return KeyboardArrangement(
                form = KeyboardForm.NARROW,
                letters = HorizontalArea(if (lettersFirst) left else left + block + gap, letters),
                rightLetters = null,
                block = HorizontalArea(if (lettersFirst) left + letters + gap else left, block),
                pages = HorizontalArea(left, total)
            )
        }
        
        private fun split(width: Float): KeyboardArrangement {
            val block = blockWidth(growing(width, SPLIT_FULL_SIZE_FROM_DP, SPLIT_MIN_BLOCK_PITCH_DP, BLOCK_PITCH_DP))
            val gap = growing(width, SPLIT_FULL_SIZE_FROM_DP, MIN_STRIP_DP, MAX_STRIP_DP) - 2 * KEY_GAP_DP
            val half = min(MAX_HALF_DP, (width - block) / 2 - gap)
            val rightLetters = HorizontalArea(width - half, half)
            val pages = min(MAX_PAGES_DP, width)
            return KeyboardArrangement(
                form = KeyboardForm.SPLIT,
                letters = HorizontalArea(0f, half),
                rightLetters = rightLetters,
                block = HorizontalArea(if (width < FIELD_AT_RIGHT_HALF_FROM_DP) (width - block) / 2 else rightLetters.left - gap - block, block),
                pages = HorizontalArea((width - pages) / 2, pages)
            )
        }
        
        /**
         * Chooses the form and places its parts.
         *
         * @param width the width the keyboard can use
         * @param pattern the chosen typing style
         * @param mode when to split, or null to always take the whole width
         *
         * @return the arrangement
         */
        fun of(width: Float, pattern: TypingPattern, mode: SplitMode?): KeyboardArrangement {
            if (mode == null || width < WIDE_FROM_DP) {
                return fullWidth(width)
            }
            // Thumbs mean two hands on a device this wide, even for somebody who holds the phone in one.
            val isIndexFinger = pattern == TypingPattern.LEFT_INDEX_FINGER || pattern == TypingPattern.RIGHT_INDEX_FINGER
            val isSplit = mode == SplitMode.ALWAYS || mode == SplitMode.AUTOMATIC && !isIndexFinger
            return if (isSplit) split(width) else narrow(width, pattern)
        }
        
        /**
         * The height of a row, spacing included. Beside full width it leaves half of the screen to the app where possible.
         *
         * @param form the form of the keyboard
         * @param rowCount the number of rows on the page
         * @param extraSpacing the additional spacing between rows (D-55)
         * @param screenHeight the height of the screen
         * @param chosen the row height the user has chosen (D-681), never exceeded
         *
         * @return the row height
         */
        fun rowHeight(form: KeyboardForm, rowCount: Int, extraSpacing: Float, screenHeight: Float, chosen: Float): Float {
            if (form == KeyboardForm.FULL_WIDTH || rowCount == 0) {
                return chosen
            }
            val fitting = (screenHeight * MAX_SCREEN_SHARE - BAR_HEIGHT_DP - KEY_GAP_DP - extraSpacing) / rowCount
            return fitting.coerceAtLeast(if (rowCount > 4) MIN_ROW_HEIGHT_FIVE_ROWS_DP else MIN_ROW_HEIGHT_DP).coerceAtMost(chosen)
        }
    }
}
