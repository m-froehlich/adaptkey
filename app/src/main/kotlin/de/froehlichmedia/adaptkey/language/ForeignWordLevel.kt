// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

/**
 * D-684: what happens to a word of another installed language.
 *
 * @property key the stored preference value
 * @property isProtecting whether foreign words are kept from autocorrect and learning, and may be routed to their own dictionary
 */
enum class ForeignWordLevel(val key: String, val isProtecting: Boolean) {
    /** For writing in one language only: a foreign word is corrected like any unknown word, and no language is detected. */
    CORRECT("correct", false),
    
    /** Foreign words stay as typed. */
    ACCEPT("accept", true),
    
    /** Like [ACCEPT], and the bar offers words of a second language. */
    SUGGEST("suggest", true);
    
    companion object {
        
        val DEFAULT = ACCEPT
        
        /** @return the level stored as [key], [DEFAULT] for a missing or unknown value */
        fun fromKey(key: String?): ForeignWordLevel = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
