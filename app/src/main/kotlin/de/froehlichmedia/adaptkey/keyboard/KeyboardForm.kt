// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/** D-716: how the letters are laid out across the width of the window. */
enum class KeyboardForm {
    
    /** The keys take the whole width, as on a phone held upright. */
    FULL_WIDTH,
    
    /** The letters keep a comfortable width, with a number block beside them. */
    NARROW,
    
    /** One half of the letters at each edge, with a number field between them. */
    SPLIT
}

/**
 * D-716: when the keyboard is split. It only matters where the window is wide enough, see [KeyboardArrangement].
 *
 * @property key the stored preference value
 */
enum class SplitMode(val key: String) {
    
    /** Split for typing with thumbs, narrow for typing with an index finger. */
    AUTOMATIC("automatic"),
    ALWAYS("always"),
    NEVER("never");
    
    companion object {
        
        val DEFAULT = AUTOMATIC
        
        /**
         * @param key the stored preference value
         *
         * @return the mode, or [DEFAULT] for a missing or unknown value
         */
        fun fromKey(key: String?): SplitMode = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
