// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * Suggestion-bar configuration (C-02, C-03, C-04).
 *
 * @property maxSuggestions maximum number of stabilised suggestions shown (C-03, recommended 6-10, default 8)
 * @property reSortDelayMs pause with no input after which the bar re-sorts (C-02 / S-04, 0-600 ms, default 0 - D-556)
 * @property highlightEnabled whether a recognised, complete word is highlighted while composing (C-04 / S-05)
 * @property highlightColor the highlight colour as an ARGB int (C-04 / S-05)
 * @property showVerbatimChip whether the S-06 verbatim "keep as typed" chip is surfaced at all
 *   (D-618, default on). Off hides only the verbatim chip itself: the pending-replacement preview
 *   stays pinned and tappable, so the bar still shows what the next delimiter would silently
 *   apply - the switch removes the "keep as typed" escape hatch (and with it the chip's own
 *   learn-on-tap channel), never the preview of the pending change.
 * @property showEmojiChips whether the emoji of the word being typed is offered (D-682, default on)
 */
data class SuggestionConfig(
    val maxSuggestions: Int = 8,
    val reSortDelayMs: Long = 0L,
    val highlightEnabled: Boolean = true,
    val highlightColor: Int = DEFAULT_HIGHLIGHT_COLOR,
    val showVerbatimChip: Boolean = true,
    val showEmojiChips: Boolean = true
) {
    
    init {
        require(maxSuggestions in 1..50) { "maxSuggestions out of range: $maxSuggestions" }
        require(reSortDelayMs in 0L..600L) { "reSortDelayMs out of range: $reSortDelayMs" }
    }
    
    companion object {
        
        /**
         * Default recognised-word text colour (D-25). D-240: moved from a dark, muted green (`#2E7D32`,
         * Material Green 800) - contrast against the light background was never the issue, but a *dark*
         * green sits too close in lightness to ordinary black/dark-grey body text for the human eye to
         * reliably tell apart at a glance; hue discrimination degrades sharply as lightness approaches
         * either extreme. First tried the vivid Material Green A700 (`#00C853`, confirmed clearly
         * distinguishable on device); D-241 settled on the more subdued Material Green 600 (`#43A047`)
         * instead - still clearly brighter/more saturated than the original 800, without reading as neon.
         */
        const val DEFAULT_HIGHLIGHT_COLOR: Int = 0xFF43A047.toInt()
    }
}
