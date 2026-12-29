// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import java.text.Normalizer

/**
 * D-703: makes the search terms and the typed text comparable: lowercase, without accents, and with one spelling for letters
 * and apostrophes that have several.
 */
object EmojiSearchText {
    
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    
    // Letters that Unicode does not decompose into a base letter and an accent.
    private val LETTERS = mapOf(
        'ß' to "ss", 'ø' to "o", 'æ' to "ae", 'œ' to "oe", 'đ' to "d", 'ł' to "l", 'ı' to "i", 'ς' to "σ",
        '’' to "'", '‘' to "'", 'ʻ' to "'", 'ʼ' to "'", '`' to "'", '´' to "'"
    )
    
    private val SERBIAN_LATIN = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ђ' to "đ", 'е' to "e", 'ж' to "ž", 'з' to "z", 'и' to "i",
        'ј' to "j", 'к' to "k", 'л' to "l", 'љ' to "lj", 'м' to "m", 'н' to "n", 'њ' to "nj", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'ћ' to "ć", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "c", 'ч' to "č", 'џ' to "dž", 'ш' to "š"
    )
    
    /**
     * @param text a search term or what the user typed
     * @return the text to compare
     */
    fun fold(text: String): String {
        val lower = replaceLetters(text.trim().lowercase(), LETTERS)
        return if (lower.all { it.code < 128 }) lower else Normalizer.normalize(lower, Normalizer.Form.NFD).replace(COMBINING_MARKS, "")
    }
    
    /**
     * @param text a lowercase Serbian term in Cyrillic letters
     * @return the same term in Latin letters
     */
    fun serbianLatin(text: String): String = replaceLetters(text, SERBIAN_LATIN)
    
    private fun replaceLetters(text: String, table: Map<Char, String>): String {
        if (text.none(table::containsKey)) {
            return text
        }
        return buildString(text.length + 2) {
            text.forEach { letter -> append(table[letter] ?: letter) }
        }
    }
}
