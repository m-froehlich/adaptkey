// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.FormPatterns
import de.froehlichmedia.adaptkey.dictionary.Lexeme
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordFamilies
import de.froehlichmedia.adaptkey.dictionary.WordForm
import de.froehlichmedia.adaptkey.dictionary.WordFormsResult
import de.froehlichmedia.adaptkey.language.CaseProbe
import de.froehlichmedia.adaptkey.suggestion.Suggestion
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * D-694 (LLM Integration): finds the form in which nouns and adjectives fit after a text.
 *
 * The mini-LLM scores the forms of a few probe words as the next word ([nounForms], [adjectiveForms]). Together with what the
 * article before the word allows, this tells which grammatical function the next word has, and the dictionary supplies the form
 * of any other word for it. For a noun it does not know, [WordFamilies] derives the forms from those it knows. Without a clear
 * answer a word stays as it is.
 *
 * Feature names follow the dictionary's form layer ("DAT", "PL", "GOV.WEAK"); nothing here is specific to a language.
 *
 * Not on the main thread: [create] and [questionFor] read the dictionary.
 */
class CasusEngine private constructor(
    private val store: DictionaryStore,
    private val nounProbes: List<Probe>,
    private val adjectiveProbe: Probe,
    private val families: WordFamilies?
) {
    
    /** One form of a word with one of its grammatical functions. */
    private class Cell(val text: String, val features: Set<String>)
    
    /** A probe word; [features] is the gender of a noun. */
    private class Probe(val features: Set<String>, val cells: List<Cell>) {
        
        val forms = cells.map { it.text }.distinct()
        
        /** @return the score of the best form that fits the function, relative to the best form at all; 0 if none fits */
        fun score(function: Set<String>, scores: Map<String, Float>): Double {
            val best = forms.maxOf { scores.getValue(it) }
            return cells.filter { !contradict(it.features, function) }.maxOfOrNull { (scores.getValue(it.text) - best).toDouble() } ?: 0.0
        }
    }
    
    /** The forms for the question about nouns, each one once. */
    val nounForms: List<String> = nounProbes.flatMap { it.forms }.distinct()
    
    /** The forms for the question about adjectives, each one once. */
    val adjectiveForms: List<String> = adjectiveProbe.forms
    
    /**
     * What is known about the word after one text. Nouns stay as they are until their scores are there ([withNouns]), adjectives
     * likewise ([withAdjectives]). An answer never changes, so it may be used from several threads.
     *
     * @property text the text before the word, as given to [questionFor]
     */
    inner class Answer internal constructor(
        val text: String,
        private val determiners: List<Set<String>>,
        private val nounScores: Map<String, Float>? = null,
        private val adjectiveScores: Map<String, Float>? = null
    ) {
        
        /** The words looked up so far; a word that stays as it is has no form. */
        private val known = ConcurrentHashMap<String, Optional<WordForm>>()
        
        /**
         * @param scores one score per entry of [nounForms]
         *
         * @return the answer with these scores
         */
        fun withNouns(scores: List<Float>): Answer = Answer(text, determiners, nounForms.zip(scores).toMap(), adjectiveScores)
        
        /**
         * @param scores one score per entry of [adjectiveForms]
         *
         * @return the answer with these scores
         */
        fun withAdjectives(scores: List<Float>): Answer = Answer(text, determiners, nounScores, adjectiveForms.zip(scores).toMap())
        
        private fun allowed(features: Set<String>): Boolean = determiners.isEmpty() || determiners.any { !contradict(it, features) }
        
        /**
         * The best cell of a noun. The probe word of its own gender counts most; the others help where that one is undecided
         * ("Ich helfe den Nachbarn") or where its forms look alike ("den Jungen").
         */
        private fun nounForm(lexeme: Lexeme, forms: List<WordForm>, scores: Map<String, Float>): String? {
            val gender = lexeme.features intersect GENDERS
            val cells = usualCells(forms).filter { it.features.any { f -> f in CASES } }
            // Nouns made of adjectives ("der Bekannte", "ein Bekannter") are declined like them: strong without an article.
            val declined = if (determiners.isEmpty()) cells.filter { !contradict(it.features, STRONG) } else cells
            // Nothing fits after "des" if the noun is feminine; then the word stays as it is.
            val possible = declined.filter { allowed(it.features + gender) }
            val own = nounProbes.firstOrNull { it.features.any { f -> f in gender } }
            return possible.maxByOrNull { cell ->
                rounded(nounProbes.sumOf { it.score(cell.features, scores) * if (it === own) 1.0 else OTHER_PROBES_WEIGHT })
            }?.text
        }
        
        /** The form of an adjective that has all functions of the best form of the probe word, in the degree it has already. */
        private fun adjectiveForm(reading: WordForm, scores: Map<String, Float>): String? {
            val degree = reading.bundles.first() intersect DEGREES
            val possible = adjectiveProbe.cells.filter { cell ->
                determiners.isEmpty() || (cell.features.any { it in CASES } && allowed(cell.features))
            }
            val best = possible.maxByOrNull { scores.getValue(it.text) } ?: return null
            val functions = adjectiveProbe.cells.filter { it.text == best.text }.map { it.features + degree }
            return usualCells(store.formsOf(reading.lexeme)).groupBy({ it.text }, { it.features }).entries
                .firstOrNull { (_, features) -> features.containsAll(functions) }?.key
        }
        
        /** A learned noun the form layer does not know. Everything else keeps its form: "deswegen" is no kind of "Wegen". */
        private fun findUnknown(word: String): WordForm? {
            val scores = nounScores ?: return null
            if (families == null || store.learnedCasingOf(word) != word) {
                return null
            }
            val categories = store.entryOf(word)?.partsOfSpeech.orEmpty()
            if (PartOfSpeech.NOUN !in categories || PartOfSpeech.PROPER_NOUN in categories) {
                return null
            }
            val family = families.of(word) ?: return null
            return nounForm(family.reading.lexeme, family.forms, scores)?.let { family.reading.copy(text = it) }
        }
        
        private fun find(word: String): WordForm? {
            val result = store.readingsOf(word)
            if (result == WordFormsResult.UnknownWord) {
                return findUnknown(word)
            }
            val readings = (result as? WordFormsResult.Found)?.forms.orEmpty().filter {
                it.text == word && FormPatterns.RARE !in it.lexeme.features && it.lexeme.partOfSpeech != PROPER_NOUN && usualCells(listOf(it)).isNotEmpty()
            }
            // "Essen" is the food rather than a form of "Esse".
            val lemmas = readings.filter { it.lexeme.partOfSpeech == NOUN && it.lexeme.lemma == word }.ifEmpty { readings }
            // Of several families the most common one counts, unless the article rules it out: "Kunde" is also a feminine noun,
            // but not after "dem".
            if (lemmas.isNotEmpty() && lemmas.all { it.lexeme.partOfSpeech == NOUN }) {
                val scores = nounScores ?: return null
                val reading = lemmas.firstOrNull { reading ->
                    val gender = reading.lexeme.features intersect GENDERS
                    usualCells(store.formsOf(reading.lexeme)).any { allowed(it.features + gender) }
                } ?: lemmas.first()
                return nounForm(reading.lexeme, store.formsOf(reading.lexeme), scores)?.let { reading.copy(text = it) }
            }
            if (lemmas.isNotEmpty() && lemmas.all { it.lexeme.partOfSpeech == ADJECTIVE && isDeclined(it) }) {
                val scores = adjectiveScores ?: return null
                return adjectiveForm(lemmas.first(), scores)?.let { lemmas.first().copy(text = it) }
            }
            return null
        }
        
        /** Only forms with an ending and in a clear degree: "gut" may be an adverb, "schöner" may be a comparative. */
        private fun isDeclined(form: WordForm): Boolean {
            val cells = usualCells(listOf(form))
            return cells.all { cell -> cell.features.any { it in CASES } } && cells.map { it.features intersect DEGREES }.distinct().size == 1
        }
        
        /**
         * @param word a word in its dictionary spelling
         *
         * @return true if the word may change its form here but the scores of the adjectives are still missing
         */
        fun needsAdjectives(word: String): Boolean {
            if (adjectiveScores != null) {
                return false
            }
            val readings = (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().filter { it.text == word && FormPatterns.RARE !in it.lexeme.features }
            return readings.isNotEmpty() && readings.all { it.lexeme.partOfSpeech == ADJECTIVE && isDeclined(it) }
        }
        
        /**
         * Looks the word up if that has not happened yet. Called in the background beforehand, so that [apply] need not wait for
         * the dictionary.
         *
         * @param word a word in its dictionary spelling
         *
         * @return the right form, or null if the word stays as it is
         */
        fun rightForm(word: String): WordForm? = known.getOrPut(word) { Optional.ofNullable(find(word)) }.orElse(null)
        
        /**
         * Puts the suggestions into the right form. Every word family is offered once, in its best place.
         *
         * @param suggestions the suggestions, the best one first
         * @param typed what the user has typed of the word so far, empty for a prediction. A form that takes back typed letters
         *              is not offered.
         *
         * @return the suggestions, and for every changed word (lower-cased) the word it replaces, except for words that were
         *         among the suggestions anyway
         */
        fun apply(suggestions: List<Suggestion>, typed: String): Pair<List<Suggestion>, Map<String, String>> {
            val offered = suggestions.mapTo(HashSet()) { it.word.lowercase() }
            val result = LinkedHashMap<String, Suggestion>()
            val changes = HashMap<String, String>()
            for (suggestion in suggestions) {
                val right = rightForm(suggestion.word)
                val fits = right != null && (right.text.startsWith(typed, ignoreCase = true) || right.lexeme.lemma.startsWith(typed, ignoreCase = true))
                val word = if (right != null && fits) right.text else suggestion.word
                val key = word.lowercase()
                if (key !in result) {
                    result[key] = if (word == suggestion.word) suggestion else suggestion.copy(word = word)
                    if (key !in offered) {
                        changes[key] = suggestion.word
                    }
                }
            }
            return result.values.toList() to changes
        }
    }
    
    /**
     * Prepares the answer for one text.
     *
     * @param text the text before the word, without a trailing space
     *
     * @return the answer, still without scores
     */
    fun questionFor(text: String): Answer = Answer(text, determinersBefore(text))
    
    /** What the article or pronoun before the next word allows; adjectives in between are skipped. Empty without one. */
    private fun determinersBefore(text: String): List<Set<String>> {
        for (word in LAST_WORDS.find(text)?.value.orEmpty().split(' ').asReversed().take(MAX_WORDS_BACK)) {
            if (word.isEmpty()) {
                continue
            }
            val readings = (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().filter { FormPatterns.RARE !in it.lexeme.features }
            val determiners = readings.flatMap { reading ->
                val type = reading.lexeme.features.firstOrNull { it.startsWith(GOVERNS) }?.removePrefix(GOVERNS)
                if (type == null) emptyList() else usualCells(listOf(reading)).map { it.features + type }
            }
            if (determiners.isNotEmpty()) {
                return determiners
            }
            if (readings.none { it.lexeme.partOfSpeech == ADJECTIVE && usualCells(listOf(it)).any { cell -> cell.features.any { f -> f in CASES } } }) {
                break
            }
        }
        return emptyList()
    }
    
    /** Prepares the derivation of unknown nouns, see [WordFamilies.prepare]. */
    fun prepareUnknownNouns() {
        families?.prepare()
    }
    
    companion object {
        
        private const val NOUN = "N"
        private const val PROPER_NOUN = "PROPN"
        private const val ADJECTIVE = "ADJ"
        private const val GOVERNS = "GOV."
        private const val MAX_WORDS_BACK = 5
        
        private val GENDERS = WordFamilies.GENDERS
        private val CASES = setOf("NOM", "ACC", "DAT", "GEN", "INS", "LOC", "VOC")
        private val STRONG = setOf("STR")
        private const val BASIC_DEGREE = "POS"
        private val DEGREES = setOf(BASIC_DEGREE, "CMPR", "SPRL")
        
        /** Measured with `german_casus_scores.tsv`: more help spoils correct forms, none misses dative plurals. */
        private const val OTHER_PROBES_WEIGHT = 0.15
        
        /** Two functions exclude each other if they differ within one of these groups. */
        private val GROUPS = listOf(GENDERS, CASES, setOf("SG", "PL"), setOf("WEAK", "MIX", "STR"))
        
        /** The words directly before the next one, without punctuation in between. */
        private val LAST_WORDS = Regex("[\\p{L}\\p{M}'’ -]*$")
        
        private fun contradict(a: Set<String>, b: Set<String>): Boolean {
            return GROUPS.any { group ->
                val inA = a intersect group
                val inB = b intersect group
                inA.isNotEmpty() && inB.isNotEmpty() && (inA intersect inB).isEmpty()
            }
        }
        
        /** Equal scores must stay equal in spite of the rounding of floating-point numbers. */
        private fun rounded(score: Double): Int = (score * 1000).roundToInt()
        
        private fun usualCells(forms: List<WordForm>): List<Cell> {
            return forms.flatMap { form -> form.bundles.filter { bundle -> bundle.none { it.startsWith('*') } }.map { Cell(form.text, it) } }
        }
        
        private fun lexemeOf(store: DictionaryStore, word: String, partOfSpeech: String): Lexeme? {
            return (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().map { it.lexeme }
                .firstOrNull { it.lemma == word && it.partOfSpeech == partOfSpeech && FormPatterns.RARE !in it.features }
        }
        
        /**
         * @param probe the language's probe words
         * @param store the language's dictionary
         *
         * @return the engine, or null if the installed dictionary has no form layer or lacks a probe word
         */
        fun create(probe: CaseProbe, store: DictionaryStore): CasusEngine? {
            val nouns = probe.nouns.map { word ->
                val lexeme = lexemeOf(store, word, NOUN) ?: return null
                // One form per function: "Mannes", not also "Manns".
                val cells = usualCells(store.formsOf(lexeme)).filter { cell -> cell.features.any { it in CASES } }.distinctBy { it.features }
                Probe(lexeme.features intersect GENDERS, cells)
            }
            val adjective = lexemeOf(store, probe.adjective, ADJECTIVE) ?: return null
            // The form without an ending comes last, so that a tie goes to a declined one.
            val cells = usualCells(store.formsOf(adjective)).filter { BASIC_DEGREE in it.features }
                .map { Cell(it.text, it.features - DEGREES) }.sortedBy { cell -> cell.features.none { it in CASES } }
            if (cells.isEmpty() || nouns.any { it.cells.isEmpty() }) {
                return null
            }
            val families = if (probe.compoundLinks.isEmpty()) null else WordFamilies(store, probe.compoundLinks)
            return CasusEngine(store, nouns, Probe(emptySet(), cells), families)
        }
    }
}
