// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import java.util.Locale

/**
 * D-673 (Proofread Panel): what proofreading knows about one language besides its dictionary, read from `assets/proofread/`.
 *
 * @property opening the text the mini-LLM reads before the user's own, so that it knows the language from the first word on
 * @property titles words that are followed by a name, lower-cased
 * @property pronouns the personal pronouns that can only be the subject, lower-cased. The verb behind one is looked at more closely
 * @property capitals words that may have a capital letter anywhere, like the polite "Lei" of Italian
 * @property elisions the short words that lose their last letter before a vowel, lower-cased and without the apostrophe ("l", "qu")
 * @property signs signs that are letters of the language, like the apostrophe of Ukrainian
 * @property asksForForms whether other forms of a word are asked for at all. Where words have many of them, that takes too long
 * @property hasNearFormsOnly whether only those forms of a word are asked for that are one slip away. Elsewhere than in German and English the
 *           others found nearly nothing and caused most false alarms
 * @property besideSpace the letters a finger hits that aims at the space bar
 */
class ProofreadLanguage private constructor(
    val opening: String,
    val titles: Set<String>,
    val pronouns: Set<String>,
    val capitals: Set<String>,
    val elisions: Set<String>,
    val signs: String,
    val asksForForms: Boolean,
    val hasNearFormsOnly: Boolean,
    val besideSpace: String,
    private val locale: Locale,
    private val limits: Map<ProofreadAlternatives.Source, Float>,
    private val endings: List<List<String>>,
    private val sets: Map<String, Set<String>>,
    private val slips: Map<String, Set<String>>
) {
    
    /**
     * @param word a word in its usual casing
     *
     * @return the words it is often confused with, without itself
     */
    fun confusedWith(word: String): Set<String> = sets[word].orEmpty()
    
    /**
     * @param word a word in its usual casing
     *
     * @return the words that are really meant when so many people write this one, e.g. "dass" for "das"
     */
    fun oftenMeant(word: String): Set<String> = slips[word].orEmpty()
    
    /**
     * @param word a word
     *
     * @return whether the language file names it, so that it is checked even if it is written with a sign ("it's")
     */
    fun names(word: String): Boolean = word in sets || word in slips || small(word).let { it in sets || it in slips }
    
    /**
     * @param source where an alternative comes from
     *
     * @return how clearly it has to win in this language, or null if the usual limit holds
     */
    fun limitOf(source: ProofreadAlternatives.Source): Float? = limits[source]
    
    /**
     * @param word a word in its usual casing
     *
     * @return the same word with the endings that sound like its own ("mangé" for "manger"); not all of them are words
     */
    fun soundingAlike(word: String): List<String> = endings.flatMap { group ->
        val own = group.filter { word.endsWith(it) && word.length > it.length + 1 }.maxByOrNull { it.length }
        if (own == null) emptyList() else (group - own).map { word.dropLast(own.length) + it }
    }
    
    /** The word with a capital letter in front, by the language's own rules ("iyi" becomes "İyi" in Turkish). */
    fun capital(word: String): String = word.replaceFirstChar { it.toString().uppercase(locale) }
    
    /** The word with a small letter in front, by the language's own rules. */
    fun small(word: String): String = word.replaceFirstChar { it.toString().lowercase(locale) }
    
    /** The whole word in small letters, by the language's own rules. */
    fun allSmall(word: String): String = word.lowercase(locale)
    
    companion object {
        
        private const val LATIN_BOTTOM_ROW = "xcvbnm"
        
        /**
         * @param text the content of a language file: a kind, a tab and the words per line, `_` stands for a space inside a word's correction; `#` starts a comment
         *
         * @return the language, or null if the file has no opening
         */
        fun parse(text: String): ProofreadLanguage? {
            var opening = ""
            val titles = HashSet<String>()
            val pronouns = HashSet<String>()
            val capitals = HashSet<String>()
            val elisions = HashSet<String>()
            val limits = HashMap<ProofreadAlternatives.Source, Float>()
            val endings = ArrayList<List<String>>()
            var forms = ""
            var signs = ""
            var besideSpace = LATIN_BOTTOM_ROW
            var locale = Locale.ROOT
            val sets = HashMap<String, MutableSet<String>>()
            val slips = HashMap<String, MutableSet<String>>()
            for (line in text.lineSequence().map { it.trim() }) {
                val value = line.substringAfter('\t', "")
                if (line.startsWith("#") || value.isEmpty()) {
                    continue
                }
                val words = value.split(' ').filter { it.isNotEmpty() }.map { it.replace('_', ' ') }
                when (line.substringBefore('\t')) {
                    "opening" -> opening = value
                    "title" -> words.mapTo(titles) { it.lowercase() }
                    "pronoun" -> pronouns.addAll(words)
                    "capital" -> capitals.addAll(words)
                    "elision" -> elisions.addAll(words)
                    "limit" -> limits[ProofreadAlternatives.Source.valueOf(words[0])] = words[1].toFloat()
                    "ending" -> endings.add(words)
                    "forms" -> forms = value
                    "signs" -> signs = value
                    "space" -> besideSpace = value
                    "locale" -> locale = Locale.forLanguageTag(value)
                    "slip" -> slips.getOrPut(words.first()) { LinkedHashSet() }.addAll(words.drop(1))
                    "set" -> words.forEach { word -> sets.getOrPut(word) { LinkedHashSet() }.addAll(words - word) }
                }
            }
            return if (opening.isEmpty()) null else ProofreadLanguage(opening, titles, pronouns, capitals, elisions, signs, forms != "none", forms == "near", besideSpace, locale, limits, endings, sets, slips)
        }
    }
}
