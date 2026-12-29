// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * D-703: finds the skin-tone variants of an emoji, for the panel (D-666) and the search alike.
 *
 * @param emoji all emoji to know, in dataset order
 */
class EmojiTones(emoji: Iterable<String>) {
    
    // Only families with exactly five toned members: two-person emoji have 20 or 25 tone combinations and no single
    // variant per tone, so they always stay in their base form.
    private val variants: Map<String, List<String>> = emoji
        .groupBy(::familyOf)
        .mapValues { (_, members) -> members.filter(::hasTone) }
        .filterValues { it.size == TONE_COUNT }
    
    /**
     * @param base an emoji without a skin tone
     * @param tone the remembered tone: 0 for the base form, 1..5 for the tones from light to dark
     *
     * @return the variant in this tone, or [base] itself if there is none
     */
    fun inTone(base: String, tone: Int): String = variants[familyOf(base)]?.getOrNull(tone - 1) ?: base
    
    companion object {
        
        /** The number of skin tones. */
        const val TONE_COUNT = 5
        
        // Whole code points, not characters: all five share their first half with hundreds of other emoji.
        private val TONES = 0x1F3FB..0x1F3FF
        private const val VARIATION_SELECTOR = 0xFE0F
        
        /**
         * @param emoji any emoji
         * @return whether it has a skin tone
         */
        fun hasTone(emoji: String): Boolean = emoji.codePoints().anyMatch { it in TONES }
        
        /**
         * @param emoji any emoji
         * @return what all skin-tone variants of an emoji have in common. U+FE0F is left out as well, as the toned form of
         *         some emoji lacks it.
         */
        fun familyOf(emoji: String): String {
            val family = StringBuilder(emoji.length)
            emoji.codePoints().filter { it !in TONES && it != VARIATION_SELECTOR }.forEach(family::appendCodePoint)
            return family.toString()
        }
    }
}
