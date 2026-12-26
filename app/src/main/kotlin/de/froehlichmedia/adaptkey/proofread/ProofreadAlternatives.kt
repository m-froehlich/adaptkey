// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.FormPatterns
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordForm
import de.froehlichmedia.adaptkey.dictionary.WordFormsResult
import de.froehlichmedia.adaptkey.suggestion.EditDistance

/**
 * D-673 (Proofread Panel): the closed set of words that may stand in place of a written one. The mini-LLM only chooses among them, so
 * nothing gets into the text that is not in here.
 *
 * Words that would be just as right are kept out on purpose: another tense, another person, a second spelling of the same form.
 *
 * @param store the dictionary of the text's language
 * @param language what is known about the language besides
 */
class ProofreadAlternatives(private val store: DictionaryStore, private val language: ProofreadLanguage) {
    
    /** Where an alternative comes from. The model is less reliable about words the dictionary does not know. */
    enum class Source { CONFUSED, FORM, CASING, TYPO }
    
    /**
     * @param word a word of the text
     * @param isFirst whether it begins a sentence
     *
     * @return the alternatives in the casing the place asks for, each with its first source; empty if there is nothing to ask
     */
    fun of(word: String, isFirst: Boolean): Map<String, Source> {
        val result = LinkedHashMap<String, Source>()
        val small = word.replaceFirstChar { it.lowercaseChar() }
        for (spelling in if (isFirst) listOf(word, small).distinct() else listOf(word)) {
            val readings = readings(spelling)
            language.confusedWith(spelling).forEach { result.putIfAbsent(it, Source.CONFUSED) }
            readings.filter { it.text == spelling }.flatMap(::family).forEach { result.putIfAbsent(it, Source.FORM) }
            if (!isFirst) {
                otherCasing(spelling, readings)?.let { result.putIfAbsent(it, Source.CASING) }
            }
            if (!isKnown(spelling, readings)) {
                neighbours(spelling).forEach { result.putIfAbsent(it, Source.TYPO) }
            }
        }
        val inPlace = if (isFirst) result.mapKeysTo(LinkedHashMap()) { (text, _) -> text.replaceFirstChar { it.uppercaseChar() } } else result
        inPlace.remove(word)
        return inPlace
    }
    
    /**
     * @param word a word of the text
     *
     * @return whether the dictionary, the learned words included, has no idea of it
     */
    fun isUnknown(word: String): Boolean = !isKnown(word, readings(word))
    
    private fun readings(word: String): List<WordForm> =
        (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().filter { FormPatterns.RARE !in it.lexeme.features }
    
    private fun isKnown(word: String, readings: List<WordForm>): Boolean {
        if (readings.isNotEmpty()) {
            return true
        }
        val entry = store.entryOf(word) ?: return false
        // "fiber" is not known because there is a name "Fiber".
        return word.first().isUpperCase() || entry.word == word || PartOfSpeech.PROPER_NOUN !in entry.partsOfSpeech
    }
    
    /** The other forms of the word family that say something else, but nothing that would be right in any sentence. */
    private fun family(reading: WordForm): List<String> {
        val lexeme = reading.lexeme
        val own = usual(reading)
        if (own.isEmpty() || lexeme.partOfSpeech == PROPER_NOUN || lexeme.features.any { it in PERSONAL }) {
            return emptyList()
        }
        val isVerb = lexeme.partOfSpeech == VERB
        val tenses = own.flatMap(::tensesOf).toSet()
        val degrees = own.flatten().filter { it in DEGREES }.toSet()
        return store.formsOf(lexeme).filter { form ->
            val bundles = usual(form)
            val fits = if (isVerb) {
                bundles.any { bundle -> tensesOf(bundle).any { it in tenses } }
            } else {
                degrees.isEmpty() || bundles.any { bundle -> bundle.any { it in degrees } }
            }
            // "Theaterstückes" can do nothing that "Theaterstücks" cannot.
            fits && !own.containsAll(bundles)
        }.map { it.text }
    }
    
    /** The functions of a form without old and colloquial ones. */
    private fun usual(form: WordForm): List<Set<String>> = form.bundles.filter { bundle -> bundle.none { it.startsWith('*') } }
    
    /** The groups of verb forms that may replace each other: one tense each, and infinitive, participle and "er geht". */
    private fun tensesOf(bundle: Set<String>): List<String> {
        val tense = if ("PST" in bundle) "PST" else "PRS"
        val isFinite = "IND" in bundle
        return listOfNotNull(
            "IND $tense".takeIf { isFinite },
            "SBJV $tense".takeIf { "SBJV" in bundle },
            "NFIN".takeIf { bundle == setOf("NFIN") || bundle == PARTICIPLE || isFinite && tense == "PRS" && "3" in bundle }
        )
    }
    
    private fun otherCasing(word: String, readings: List<WordForm>): String? {
        val isSmall = word.first().isLowerCase()
        val other = word.replaceFirstChar { if (isSmall) it.uppercaseChar() else it.lowercaseChar() }
        val isWord = readings.any { it.text == other && if (isSmall) it.lexeme.partOfSpeech == NOUN else it.lexeme.partOfSpeech != PROPER_NOUN }
        return other.takeIf { isWord || !isSmall && store.bundledCasingOf(word) == other }
    }
    
    private fun neighbours(word: String): List<String> {
        if (word.length < MIN_TYPO_LENGTH) {
            return emptyList()
        }
        val key = word.lowercase()
        val minFrequency = if (word.length < LONG_WORD) MIN_FREQUENCY else 1
        return store.correctionCandidates(key, setOf(key[0], key[1]))
            .filter { candidate -> isOneSlipAway(key, candidate.lowercase()) }
            .map { it to store.frequencyOf(it) }
            .filter { it.second >= minFrequency }
            .sortedByDescending { it.second }
            .take(MAX_NEIGHBOURS)
            .map { it.first }
    }
    
    private fun isOneSlipAway(a: String, b: String): Boolean =
        a != b && (EditDistance.isSwap(a, b) || EditDistance.weightedDistance(a, b, 1, 1) { x, y -> if (x == y) 0 else 1 } <= 1)
    
    private companion object {
        
        // The form layer's own codes, see `WordForms.kt`.
        const val VERB = "V"
        const val NOUN = "N"
        const val PROPER_NOUN = "PROPN"
        val PERSONAL = setOf("PERS", "REFL")
        val DEGREES = setOf("POS", "CMPR", "SPRL")
        val PARTICIPLE = setOf("PTCP", "PST")
        
        const val MIN_TYPO_LENGTH = 3
        const val MAX_NEIGHBOURS = 12
        
        /** A long word has so few neighbours that a rare one is worth asking for. */
        const val LONG_WORD = 8
        const val MIN_FREQUENCY = 20L
    }
}
