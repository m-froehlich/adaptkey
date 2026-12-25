// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/**
 * D-694 (LLM Integration): the forms of nouns that the form layer does not know, derived from nouns it knows. Nothing is stored.
 *
 * Two sources, both of them the dictionary itself:
 * - the last part of a compound: "Testpaket" is declined like "Paket",
 * - the ending: a word in "-ung" is declined like nearly all words in "-ung" ([prepare]).
 *
 * If two ways to read a word lead to different forms, there is no answer. Measured on nouns taken out of the German dictionary,
 * this covers about 61 % of the base forms and 68 % of the plural forms, 98 % of them without a wrong form.
 *
 * Not on the main thread, except for words asked for before. Every method may be called from several threads.
 *
 * @param store the dictionary
 * @param links how the first part of a compound may differ from a word of its own: an ending to drop and one to add. The pair
 *              of two empty endings stands for no difference.
 */
class WordFamilies(private val store: DictionaryStore, private val links: List<Pair<String, String>>) {
    
    /**
     * The derived family of one word.
     *
     * @property reading the word itself; its lexeme is not part of the dictionary, so no store may be asked about it
     * @property forms all forms of the family
     */
    class Family(val reading: WordForm, val forms: List<WordForm>)
    
    /** How the words with one ending are declined; [suffix] is what they have after the stem. */
    private data class Declension(val pattern: Int, val gender: Set<String>, val suffix: String)
    
    @Volatile
    private var endings: Map<String, Declension> = emptyMap()
    
    private val known = ConcurrentHashMap<String, Optional<Family>>()
    
    /**
     * Learns from the common nouns how words with a certain ending are declined. Takes a moment, but only once; until then
     * only compounds count.
     */
    fun prepare() {
        if (endings.isNotEmpty()) {
            return
        }
        val counts = HashMap<String, HashMap<Declension, Int>>()
        for (lexeme in store.lexemes(NOUN, COMMON_NOUNS)) {
            if (FormPatterns.RARE in lexeme.features) {
                continue
            }
            val gender = lexeme.features intersect GENDERS
            for (text in usualForms(store.formsOf(lexeme)).map { it.text }.distinct()) {
                if (!text.startsWith(lexeme.stem)) {
                    continue
                }
                val declension = Declension(lexeme.pattern, gender, text.substring(lexeme.stem.length))
                for (length in maxOf(MIN_ENDING, declension.suffix.length)..minOf(MAX_ENDING, text.length - MIN_REST)) {
                    counts.getOrPut(text.takeLast(length).lowercase()) { HashMap() }.merge(declension, 1, Int::plus)
                }
            }
        }
        endings = counts.mapNotNull { (ending, declensions) ->
            val total = declensions.values.sum()
            val (declension, count) = declensions.maxBy { it.value }
            if (total > MIN_WORDS && count >= MIN_SHARE * total) ending to declension else null
        }.toMap()
        known.clear()
    }
    
    /**
     * @param word a word the form layer does not know, in its own casing
     *
     * @return its family, or null if there is no clear one
     */
    fun of(word: String): Family? {
        if (known.size > MAX_KNOWN) {
            known.clear()
        }
        return known.getOrPut(word) { Optional.ofNullable(derive(word)) }.orElse(null)
    }
    
    private fun derive(word: String): Family? {
        val families = (byLastPart(word) ?: return null) + listOfNotNull(byEnding(word))
        val first = families.firstOrNull() ?: return null
        return first.takeIf { families.all { agree(first, it) } }
    }
    
    /** @return the families of all possible last parts, the longest part first; null if one of them is ambiguous itself */
    private fun byLastPart(word: String): List<Family>? {
        val result = ArrayList<Family>()
        for (start in MIN_FIRST_PART..word.length - MIN_LAST_PART) {
            if (word[start] == '-') {
                continue
            }
            val part = word.substring(start).replaceFirstChar { it.uppercaseChar() }
            val readings = readings(part).filter { it.lexeme.partOfSpeech == NOUN && it.text == part }
            if (readings.isEmpty() || !isFirstPart(word.substring(0, start))) {
                continue
            }
            // "Formen" are several shapes, but also "das Formen".
            if (readings.map { it.lexeme.lemma == part }.distinct().size > 1) {
                return null
            }
            readings.mapTo(result) { compound(word, word.substring(0, start), it) }
        }
        return result
    }
    
    private fun isFirstPart(text: String): Boolean {
        val part = text.trimEnd('-')
        return part.length >= MIN_FIRST_PART && links.any { (dropped, added) ->
            part.endsWith(dropped) && part.length > dropped.length &&
                readings(part.removeSuffix(dropped) + added).any { it.lexeme.partOfSpeech != PROPER_NOUN }
        }
    }
    
    private fun compound(word: String, firstPart: String, last: WordForm): Family {
        fun join(text: String) = firstPart + if (firstPart.endsWith('-')) text else text.replaceFirstChar { it.lowercaseChar() }
        val lexeme = Lexeme(firstPart, DERIVED, NOUN, last.lexeme.features, join(last.lexeme.lemma))
        return Family(WordForm(word, lexeme, last.bundles), store.formsOf(last.lexeme).map { WordForm(join(it.text), lexeme, it.bundles) })
    }
    
    private fun byEnding(word: String): Family? {
        for (length in minOf(MAX_ENDING, word.length - MIN_REST) downTo MIN_ENDING) {
            val declension = endings[word.takeLast(length).lowercase()] ?: continue
            if (!word.endsWith(declension.suffix)) {
                continue
            }
            val source = Lexeme(word.removeSuffix(declension.suffix), declension.pattern, NOUN, declension.gender, "")
            val forms = store.formsOf(source)
            val reading = forms.firstOrNull { it.text == word } ?: return null
            // The first form of a pattern is always the base form.
            val lexeme = source.copy(pattern = DERIVED, lemma = forms.first().text)
            return Family(reading.copy(lexeme = lexeme), forms.map { it.copy(lexeme = lexeme) })
        }
        return null
    }
    
    private fun readings(word: String): List<WordForm> {
        return usualForms((store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty()).filter { FormPatterns.RARE !in it.lexeme.features }
    }
    
    companion object {
        
        /** The features that tell the gender. */
        val GENDERS = setOf("MASC", "FEM", "NEUT")
        
        private const val NOUN = "N"
        private const val PROPER_NOUN = "PROPN"
        
        /** Not a pattern of the dictionary. */
        private const val DERIVED = -1
        
        private const val MIN_FIRST_PART = 3
        private const val MIN_LAST_PART = 4
        private const val MIN_REST = 2
        private const val MIN_ENDING = 3
        private const val MAX_ENDING = 6
        private const val COMMON_NOUNS = 20000
        private const val MIN_WORDS = 20
        private const val MIN_SHARE = 0.95
        private const val MAX_KNOWN = 1000
        
        /** Without archaic and rare forms. */
        private fun usualForms(forms: List<WordForm>): List<WordForm> {
            return forms.mapNotNull { form ->
                val bundles = form.bundles.filter { bundle -> bundle.none { it.startsWith('*') } }
                if (bundles.isEmpty()) null else form.copy(bundles = bundles)
            }
        }
        
        private fun functions(family: Family): Map<Set<String>, Set<String>> {
            return usualForms(family.forms).flatMap { form -> form.bundles.map { it to form.text } }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        }
        
        private fun agree(a: Family, b: Family): Boolean {
            if (a === b) {
                return true
            }
            val first = a.reading.lexeme
            val second = b.reading.lexeme
            if (first.lemma != second.lemma || first.features intersect GENDERS != second.features intersect GENDERS) {
                return false
            }
            val others = functions(b)
            return functions(a).all { (function, texts) -> others[function]?.any { it in texts } ?: true }
        }
    }
}
