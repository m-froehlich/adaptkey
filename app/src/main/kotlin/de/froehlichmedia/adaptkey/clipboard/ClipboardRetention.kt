// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

/**
 * D-676: how long the clipboard history keeps a clip that is not pinned.
 *
 * @property key the stored preference value
 * @property durationMs the time an entry is kept, or null if the history lives in memory only and is never written to disk
 */
enum class ClipboardRetention(val key: String, val durationMs: Long?) {
    SESSION("session", null),
    DAY("day", 24 * 60 * 60 * 1000L),
    WEEK("week", 7 * 24 * 60 * 60 * 1000L);
    
    companion object {
        
        val DEFAULT = DAY
        
        /**
         * @param key the stored value, or null if unset
         *
         * @return the matching retention, or [DEFAULT] for an unset or unknown value
         */
        fun fromKey(key: String?): ClipboardRetention {
            return entries.firstOrNull { it.key == key } ?: DEFAULT
        }
    }
}
