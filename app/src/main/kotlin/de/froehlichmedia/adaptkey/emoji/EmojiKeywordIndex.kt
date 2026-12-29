// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * The emoji search terms of one language (L-03, D-317, D-703).
 *
 * @property entries one entry per emoji, in dataset order
 * @property chipWords the word list of the emoji chips (D-682): a folded word and its one emoji
 */
data class EmojiKeywordIndex(val entries: List<Entry>, val chipWords: Map<String, String> = emptyMap()) {
    
    /**
     * @property emoji the emoji without a skin tone
     * @property terms its terms as [EmojiSearchText.fold] returns them, never empty; the first [nameCount] are its name
     * @property nameCount how many of the terms are spellings of the name: 1, or 2 for a language with two scripts
     */
    data class Entry(val emoji: String, val terms: List<String>, val nameCount: Int = 1)
}
