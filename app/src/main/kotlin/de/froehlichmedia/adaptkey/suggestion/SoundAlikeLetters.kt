// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-724: pairs of letters a language writes for the same sound, such as c and k in German. Who is unsure about the spelling
 * picks the wrong one of the two, so autocorrect takes the swap for as small a slip as a neighbouring key.
 *
 * Each language books its own pairs, see [de.froehlichmedia.adaptkey.language.LanguageRules.soundAlikeLetters].
 *
 * @param pairs the pairs as two lower-case letters each, e.g. "ck" for c and k; their order does not matter
 *
 * @throws IllegalArgumentException if a pair does not consist of two different letters
 */
class SoundAlikeLetters(vararg pairs: String) {
    
    private val partners: Map<Char, Set<Char>>
    
    init {
        val result = HashMap<Char, MutableSet<Char>>()
        for (pair in pairs) {
            require(pair.length == 2 && pair[0] != pair[1]) { "No pair of letters: $pair" }
            result.getOrPut(pair[0]) { HashSet() }.add(pair[1])
            result.getOrPut(pair[1]) { HashSet() }.add(pair[0])
        }
        partners = result
    }
    
    /**
     * @param a a lower-case letter
     * @param b another lower-case letter
     *
     * @return true if the two are a pair; false for the same letter twice
     */
    fun soundAlike(a: Char, b: Char): Boolean = partners[a]?.contains(b) == true
    
    /**
     * @param letter a lower-case letter
     *
     * @return the letters that sound like it, without itself
     */
    fun partnersOf(letter: Char): Set<Char> = partners[letter] ?: emptySet()
    
    /**
     * @param word a lower-case word
     *
     * @return true if at least one of its letters belongs to a pair
     */
    fun occursIn(word: String): Boolean = word.any { it in partners }
    
    companion object {
        
        /** No letters sound alike. */
        val NONE = SoundAlikeLetters()
    }
}
