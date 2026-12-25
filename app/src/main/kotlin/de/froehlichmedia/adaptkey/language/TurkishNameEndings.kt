// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.gesture.WordExtent

/**
 * D-688 (Dictionary Word Forms): Turkish writes the endings of a name after an apostrophe, "Ankara'da" (in Ankara), "Ahmet'in"
 * (Ahmet's). There are far too many such words for a dictionary, but the endings follow from the last vowel and the last letter
 * of the name.
 */
object TurkishNameEndings {
    
    private const val BACK = "aıou"
    private const val ROUND = "oöuü"
    private const val VOWELS = "aeıioöuü"
    private const val VOICELESS = "çfhkpsşt"
    private const val MIN_NAME_LENGTH = 2
    
    /**
     * After a consonant and after a vowel, the most common first (counted in Turkish everyday sentences). A stands for a or e, I for
     * ı, i, u or ü, D for d or t.
     */
    private val ENDINGS = listOf(
        "In" to "nIn", "A" to "yA", "DA" to "DA", "I" to "yI", "DAn" to "DAn", "lA" to "ylA", "DAki" to "DAki", "DIr" to "DIr",
        "lAr" to "lAr", "DI" to "yDI", "sA" to "ysA", "mIş" to "ymIş",
        // A name of several words is already marked: "Topkapı Sarayı'nda", "Anadolu Ajansı'na".
        "ndA" to "ndA", "nA" to "nA", "nI" to "nI",
        // "my, your, our Istanbul".
        "Im" to "m", "ImIz" to "mIz", "InIz" to "nIz"
    )
    
    /** How many of [ENDINGS] are offered as a word to complete; the others are only recognised. */
    private const val OFFERED = 7
    
    private fun attach(name: String, ending: String): String {
        val word = StringBuilder(name)
        for (letter in ending) {
            val vowel = word.lastOrNull { it in VOWELS } ?: 'e'
            val back = vowel in BACK
            word.append(
                when (letter) {
                    'A' -> if (back) 'a' else 'e'
                    'I' -> if (vowel in ROUND) (if (back) 'u' else 'ü') else (if (back) 'ı' else 'i')
                    'D' -> if (word.last() in VOICELESS) 't' else 'd'
                    else -> letter
                }
            )
        }
        return word.substring(name.length)
    }
    
    private fun endingsOf(name: String): List<String> {
        // "Mary" ends in a vowel, "Hatay" does not.
        val spoken = if (name.last() == 'y' && name[name.length - 2] !in VOWELS) name.dropLast(1) + 'i' else name
        val afterVowel = spoken.last() in VOWELS
        return ENDINGS.map { (consonant, vowel) -> attach(spoken, if (afterVowel) vowel else consonant) }
    }
    
    /**
     * Every shape of every ending. Which one follows a foreign name depends on how it is spoken, not on how it is written: "Stockholm'e",
     * "Google'da", "Mary'nin".
     */
    private val SHAPES: Regex = ENDINGS.flatMap { listOf(it.first, it.second) }.distinct().joinToString("|", "(", ").*") { ending ->
        ending.replace("A", "[ae]").replace("I", "[ıiuü]").replace("D", "[dt]")
    }.toRegex()
    
    /** "ankara'da" as "ankara" and "da"; null for a word without an apostrophe or with nothing before it. */
    private fun split(token: String): Pair<String, String>? {
        val at = token.indexOf(WordExtent.APOSTROPHE)
        return if (at < MIN_NAME_LENGTH) null else token.substring(0, at) to token.substring(at + 1)
    }
    
    /**
     * @param token a lower-cased word
     *
     * @return whether the word is a name with an ending, alone or with more behind it ("Ankara'dakiler")
     */
    fun isNameWithEnding(token: String): Boolean {
        val (_, ending) = split(token) ?: return false
        return ending.all { it.isLetter() } && SHAPES.matches(ending)
    }
    
    /**
     * @param token a lower-cased word that has just got its apostrophe or the first letters of its ending
     *
     * @return the name and the endings that complete the word, the most common first; null if there is nothing to complete
     */
    fun completions(token: String): NameEndings? {
        val (name, typed) = split(token) ?: return null
        val endings = endingsOf(name).take(OFFERED).filter { it.startsWith(typed) && it != typed }
        return if (endings.isEmpty()) null else NameEndings(name, endings.distinct())
    }
}
