// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * Pure toggle policy for the emoji panel's favorites (L-03, D-665): the user-curated, never-decaying
 * counterpart to [RecentEmojis]' MRU. Favorites store exact emoji strings (never indices or category
 * references), so dataset rebuilds cannot corrupt them; an emoji that later leaves the dataset
 * simply remains a favorited, still-committable string - the same free-form rule the recents keep.
 */
object FavoriteEmojis {
    
    /** Capacity cap; favoriting beyond it evicts the oldest (most-recently-favorited stays first). */
    const val MAX_SIZE = 64
    
    /**
     * Toggles [emoji]'s favorite mark in [current]: present -> removed (un-favorite, from wherever
     * it sat, order of the rest untouched); absent -> added at the front (most-recently-favorited
     * first), evicting from the back beyond [maxSize].
     *
     * @param current the current favorites list, most recently favorited first
     * @param emoji the emoji whose mark was long-pressed
     * @param maxSize the maximum list length to keep
     * @return the updated list
     * @throws IllegalArgumentException if [emoji] is empty or [maxSize] is not positive
     */
    fun toggle(current: List<String>, emoji: String, maxSize: Int = MAX_SIZE): List<String> {
        require(emoji.isNotEmpty()) { "emoji must not be empty" }
        require(maxSize > 0) { "maxSize must be positive: $maxSize" }
        val without = current.filterNot { it == emoji }
        if (without.size == current.size) {
            // Absent: favorite it, at the front, capped (the 65th evicts the oldest silently).
            return (listOf(emoji) + without).take(maxSize)
        }
        // Present: un-favorite.
        return without
    }
}
