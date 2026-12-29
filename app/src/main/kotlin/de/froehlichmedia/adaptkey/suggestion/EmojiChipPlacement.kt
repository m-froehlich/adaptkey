// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/** D-682: where the emoji chip stands in the bar. */
object EmojiChipPlacement {
    
    private const val POSITION = 2
    
    /**
     * @param items the bar without the chip
     * @param chip the chip
     * @param maxSuggestions the most entries the bar may have (C-03)
     *
     * @return the bar with [chip] in third place, or at the end of a shorter bar; the last word of a full bar gives way
     */
    fun insert(
        items: List<SuggestionController.DisplayItem>,
        chip: SuggestionController.DisplayItem,
        maxSuggestions: Int
    ): List<SuggestionController.DisplayItem> {
        val kept = if (items.size >= maxSuggestions) items.take(maxSuggestions - 1) else items
        val position = minOf(POSITION, kept.size)
        return kept.take(position) + chip + kept.drop(position)
    }
}
