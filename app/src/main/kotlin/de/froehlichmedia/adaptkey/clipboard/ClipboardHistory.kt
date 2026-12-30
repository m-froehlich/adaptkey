// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

/**
 * One remembered clip.
 *
 * @property text the copied text, exactly as it was copied
 * @property capturedAt when it was last copied, in epoch milliseconds
 * @property pinnedAt when it was pinned, or null if it is not
 */
data class ClipEntry(val text: String, val capturedAt: Long, val pinnedAt: Long? = null) {
    
    val isPinned: Boolean
        get() = pinnedAt != null
}

/**
 * D-676: the rules of the clipboard history (V-05, V-06) on an immutable list: order, limits, duplicates and expiry. The list is always
 * in display order, the pinned clips first (last pinned on top), then the others (last copied on top).
 */
object ClipboardHistory {
    
    /** So many clips that are not pinned are kept; the oldest one makes room. */
    const val MAX_UNPINNED = 20
    
    /** So many clips can be pinned; a further one is refused, never pushed out silently. */
    const val MAX_PINNED = 6
    
    /** A longer text is not remembered at all. */
    const val MAX_LENGTH = 10_000
    
    private val DISPLAY_ORDER = compareByDescending<ClipEntry> { it.isPinned }.thenByDescending { it.pinnedAt ?: it.capturedAt }
    
    /** Puts [entries], e.g. from a file, into display order and applies the limits. */
    fun normalise(entries: List<ClipEntry>): List<ClipEntry> {
        val (pinned, others) = entries.sortedWith(DISPLAY_ORDER).distinctBy { it.text }.partition { it.isPinned }
        return pinned.take(MAX_PINNED) + others.take(MAX_UNPINNED)
    }
    
    /**
     * Adds a copied text. One that is there already is not added again: it only gets the new time, and a pin and its place stay.
     *
     * @return the new list
     */
    fun capture(entries: List<ClipEntry>, text: String, now: Long): List<ClipEntry> {
        val known = entries.firstOrNull { it.text == text }
        val entry = known?.copy(capturedAt = now) ?: ClipEntry(text, now)
        // First, so that it stays in front of a clip copied in the same millisecond.
        return normalise(listOf(entry) + entries.filter { it.text != text })
    }
    
    /**
     * Pins the clip with [text].
     *
     * @return the new list, or null if [MAX_PINNED] clips are pinned already
     */
    fun pin(entries: List<ClipEntry>, text: String, now: Long): List<ClipEntry>? {
        val entry = entries.firstOrNull { it.text == text && !it.isPinned } ?: return entries
        if (entries.count { it.isPinned } >= MAX_PINNED) {
            return null
        }
        return normalise(listOf(entry.copy(pinnedAt = now)) + (entries - entry))
    }
    
    /**
     * Unpins the clip with [text]. It counts as copied now, or a clip pinned for long would expire the moment it is unpinned.
     *
     * @return the new list
     */
    fun unpin(entries: List<ClipEntry>, text: String, now: Long): List<ClipEntry> {
        val entry = entries.firstOrNull { it.text == text && it.isPinned } ?: return entries
        return normalise(listOf(ClipEntry(text, now)) + (entries - entry))
    }
    
    fun remove(entries: List<ClipEntry>, text: String): List<ClipEntry> = entries.filter { it.text != text }
    
    fun clearUnpinned(entries: List<ClipEntry>): List<ClipEntry> = entries.filter { it.isPinned }
    
    /**
     * Drops the clips older than the retention. Pinned ones never expire.
     *
     * @return the remaining list
     */
    fun purge(entries: List<ClipEntry>, retention: ClipboardRetention, now: Long): List<ClipEntry> {
        val duration = retention.durationMs ?: return entries
        return entries.filter { it.isPinned || now - it.capturedAt < duration }
    }
}
