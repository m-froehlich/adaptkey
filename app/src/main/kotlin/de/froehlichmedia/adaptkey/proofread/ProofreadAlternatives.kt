// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.FormPatterns
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordForm
import de.froehlichmedia.adaptkey.dictionary.WordFormsResult
import de.froehlichmedia.adaptkey.suggestion.DiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.EditDistance
import de.froehlichmedia.adaptkey.suggestion.NoOpDiacriticFolding

/**
 * D-673 (Proofread Panel): the closed set of words that may stand in place of a written one. The mini-LLM only chooses among them, so
 * nothing gets into the text that is not in here.
 *
 * Words that would be just as right are kept out on purpose: another tense, another person, a second spelling of the same form.
 *
 * @param store the dictionary of the text's language
 * @param language what is known about the language besides
 * @param folding how the language's letters look without their marks, for words typed without them ("Strasse", "schon")
 */
class ProofreadAlternatives(
    private val store: DictionaryStore,
    private val language: ProofreadLanguage,
    private val folding: DiacriticFolding = NoOpDiacriticFolding
) {
    
    /** Where an alternative comes from. The model is less reliable about words the dictionary does not know. */
    enum class Source { SLIP, CONFUSED, AGREEMENT, FORM, CASING, MARK, UNMARKED, TYPO, RARE, SPACE }
    
    /**
     * @param word a word of the text
     * @param isFirst whether it begins a sentence
     * @param isAfterPronoun whether a personal pronoun stands before it as the subject, see [ProofreadLanguage.pronouns]
     *
     * @return the alternatives in the casing the place asks for, each with its first source; empty if there is nothing to ask
     */
    fun of(word: String, isFirst: Boolean, isAfterPronoun: Boolean = false): Map<String, Source> {
        val result = LinkedHashMap<String, Source>()
        val small = language.small(word)
        for (spelling in if (isFirst) listOf(word, small).distinct() else listOf(word)) {
            val readings = readings(spelling)
            // The dictionary has its own idea of capitals: it knows "iki", but not the Turkish "İki".
            val isKnown = isKnown(spelling, readings) || isFirst && !isUnknown(small)
            language.oftenMeant(spelling).forEach { result.putIfAbsent(it, Source.SLIP) }
            language.confusedWith(spelling).forEach { result.putIfAbsent(it, Source.CONFUSED) }
            language.soundingAlike(spelling).filter { !isUnknown(it) }.forEach { result.putIfAbsent(it, Source.CONFUSED) }
            if (isAfterPronoun) {
                // All persons of the verb: here the model knows very well which one is right.
                readings.filter { it.text == spelling && it.lexeme.partOfSpeech == VERB }.flatMap(::family).forEach { result.putIfAbsent(it, Source.AGREEMENT) }
            }
            readings.filter { language.asksForForms && it.text == spelling }.flatMap(::family)
                .filter { !language.hasNearFormsOnly || isOneSlipAway(language.allSmall(spelling), language.allSmall(it)) }.forEach { result.putIfAbsent(it, Source.FORM) }
            if (!isFirst) {
                otherCasing(spelling, readings, isKnown)?.let { result.putIfAbsent(it, Source.CASING) }
            }
            // Without the marks the word does not exist: then hardly anything else can be meant.
            marked(spelling).forEach { result.putIfAbsent(it, if (isKnown) Source.MARK else missingMark(it)) }
            if (isKnown && isRare(spelling)) {
                neighbours(spelling).forEach { result.putIfAbsent(it, Source.RARE) }
            }
            if (!isKnown) {
                sameWithoutMarks(spelling).forEach {
                    // "geschaft" is rather "geschafft" than "Geschäft".
                    val hasSameCase = it.first().isUpperCase() == spelling.first().isUpperCase()
                    result.putIfAbsent(it, if (hasSameCase) missingMark(it) else Source.TYPO)
                }
                neighbours(spelling).forEach { result.putIfAbsent(it, Source.TYPO) }
                separated(spelling).forEach { result.putIfAbsent(it, Source.SPACE) }
            }
        }
        val inPlace = LinkedHashMap<String, Source>()
        result.forEach { (text, source) -> inPlace.putIfAbsent(if (isFirst) language.capital(text) else text, source) }
        inPlace.remove(word)
        return inPlace
    }
    
    /**
     * @param first a word of the text
     * @param second the word behind it
     *
     * @return both as one word if a space has slipped in ("Zwischensta nd"), otherwise null
     */
    fun joined(first: String, second: String): String? =
        (first + second).takeIf { second.first().isLowerCase() && (isUnknown(first) || isUnknown(second)) && (!isUnknown(it) || isCompound(it)) }
    
    /**
     * @param word a word of the text
     *
     * @return whether the dictionary, the learned words included, has no idea of it
     */
    fun isUnknown(word: String): Boolean = !isKnown(word, readings(word))
    
    private fun readings(word: String): List<WordForm> =
        (store.readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().filter { FormPatterns.RARE !in it.lexeme.features }
    
    private fun isKnown(word: String, readings: List<WordForm>): Boolean {
        // Nor is "wills" because of the name "Wills".
        if (readings.any { word.first().isUpperCase() || it.text == word || it.lexeme.partOfSpeech != PROPER_NOUN }) {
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
        val finite = tenses - NON_FINITE
        val degrees = own.flatten().filter { it in DEGREES }.toSet()
        return store.formsOf(lexeme).filter { form ->
            val bundles = usual(form)
            val fits = if (isVerb) {
                val others = bundles.flatMap(::tensesOf).toSet()
                // An English participle is mostly the past tense as well: "says" must not become "said".
                val isOtherTense = finite.isNotEmpty() && (others - NON_FINITE).let { it.isNotEmpty() && it.none { tense -> tense in finite } }
                !isOtherTense && others.any { it in tenses }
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
        val tense = bundle.filter { it in TENSES }.sorted().joinToString(" ").ifEmpty { "PRS" }
        val isFinite = "IND" in bundle
        val isParticiple = bundle - NEUTRAL == PARTICIPLE
        return listOfNotNull(
            "IND $tense".takeIf { isFinite },
            "SBJV $tense".takeIf { "SBJV" in bundle },
            "COND $tense".takeIf { "COND" in bundle && !isFinite },
            NON_FINITE.takeIf { bundle == setOf(NON_FINITE) || isParticiple || isFinite && tense == "PRS" && "3" in bundle }
        )
    }
    
    private fun otherCasing(word: String, readings: List<WordForm>, isKnown: Boolean): String? {
        val isSmall = word.first().isLowerCase()
        if (word in language.capitals) {
            return null
        }
        val other = if (isSmall) language.capital(word) else language.small(word)
        val isWord = readings.any {
            // A name only if the word means nothing else: "paris", but not "mark".
            val isRight = if (isSmall) it.lexeme.partOfSpeech == NOUN || !isKnown else it.lexeme.partOfSpeech != PROPER_NOUN
            it.text == other && isRight
        }
        return other.takeIf { isWord || !isSmall && store.bundledCasingOf(word) == other }
    }
    
    /** The words that differ only in the marks of their letters, the most common one first. */
    private fun marked(word: String): List<String> {
        val small = language.small(word)
        // All combinations are too many for a long word; one missing mark is always among them.
        val oneMark = small.indices.flatMap { at -> folding.variantsOf(small[at]).map { small.replaceRange(at, at + 1, it.toString()) } }
        return (folding.unfoldCandidates(small) + oneMark).distinct()
            // Asked for in small letters: in Turkish "I" is not the capital of "i", but the dictionary takes it for one.
            .filter { it != small && (store.frequencyOf(it) > 0 || !isUnknown(it) || isCompound(language.capital(it))) }
            .map { if (word.first().isUpperCase()) language.capital(it) else it }
            .filter { !isUnknown(it) || isCompound(it) }
            .sortedByDescending { store.frequencyOf(it) }
    }
    
    /** With a capital letter only a common word is certain without the model: "Hochbett" is not "Höchbett", nor is "Sanne" "Sänne". */
    private fun missingMark(other: String): Source {
        val minFrequency = if (other.first().isUpperCase()) MIN_FREQUENCY else 1
        return if (store.frequencyOf(other) >= minFrequency) Source.UNMARKED else Source.SLIP
    }
    
    /** The words that are the same without marks. Unlike [marked] also those with fewer or other ones: "paßt" and "passt", "perchè" and "perché". */
    private fun sameWithoutMarks(word: String): List<String> {
        val key = language.allSmall(word)
        val folded = folding.fold(key)
        val firsts = setOf(key[0], folded[0]) + folding.variantsOf(folded[0])
        return store.diacriticCandidates(key, firsts).filter { candidate ->
            val other = language.allSmall(candidate)
            other != key && folded in folding.foldVariants(other)
        }.map { if (word.first().isUpperCase()) language.capital(it) else it }.sortedByDescending { store.frequencyOf(it) }
    }
    
    private fun neighbours(word: String): List<String> {
        if (word.length < MIN_TYPO_LENGTH) {
            return emptyList()
        }
        val key = language.allSmall(word)
        val frequency = store.frequencyOf(word)
        val minFrequency = when {
            frequency > 0 && !isUnknown(word) -> maxOf(MIN_FREQUENCY, frequency * MORE_COMMON)
            word.length < MIN_USUAL_LENGTH -> VERY_COMMON
            word.length < LONG_WORD -> MIN_FREQUENCY
            else -> 1
        }
        return (store.correctionCandidates(key, setOf(key[0], key[1]) + folding.variantsOf(key[0])) + withOtherStart(key)).distinct()
            .filter { candidate -> candidate.length >= MIN_TYPO_LENGTH && isOneSlipAway(key, language.allSmall(candidate)) }
            .map { it to store.frequencyOf(it) }
            .filter { it.second >= minFrequency }
            .sortedByDescending { it.second }
            .take(MAX_NEIGHBOURS)
            .map { it.first }
    }
    
    /** The dictionary looks for neighbours with the same first letter only, but that one can be wrong or missing, too ("vicicleta"). */
    private fun withOtherStart(key: String): List<String> {
        val letters = ALPHABETS.firstOrNull { alphabet -> key.any { it in alphabet } }.orEmpty()
        return letters.flatMap { listOf(it + key.drop(1), it + key) }.filter { store.frequencyOf(it) > 0 }.map { store.bundledCasingOf(it) ?: it }
    }
    
    /** A word so rare that a common one beside it may be meant. Every dictionary contains some typing errors ("puelo", Norwegian "ike"). */
    private fun isRare(word: String): Boolean = store.frequencyOf(word) in 1 until RARE_FREQUENCY
    
    /** Two words without the space between them, or with a letter of the bottom row in its place ("ungefährbeiner"). */
    private fun separated(word: String): List<String> {
        val pairs = ArrayList<Pair<String, String>>()
        for (at in MIN_PART..word.length - MIN_PART) {
            pairs.add(word.take(at) to word.drop(at))
            if (word[at].lowercaseChar() in language.besideSpace) {
                pairs.add(word.take(at) to word.drop(at + 1))
            }
        }
        // A capital inside leaves only one place for the space.
        val capital = (1 until word.length).firstOrNull { word[it].isUpperCase() }
        return pairs.filter { (left, right) -> right.length >= MIN_PART && (capital == null || right.first().isUpperCase()) }
            .mapNotNull { (left, right) ->
                // "Vereinsheim" is a compound the dictionary does not know, not "Vereins heim".
                val isCompound = capital == null && left.first().isUpperCase() && isNoun(language.capital(right))
                if (isCompound || !isCommon(left) || !isCommon(right)) null else "$left $right" to minOf(store.frequencyOf(left), store.frequencyOf(right))
            }
            .sortedByDescending { it.second }.take(MAX_SEPARATED).map { it.first }
    }
    
    /** A noun the dictionary does not know, made of two words it knows ("Zwischenstand"). */
    private fun isCompound(word: String): Boolean = word.first().isUpperCase() && (MIN_COMPOUND_PART..word.length - MIN_COMPOUND_PART).any { at ->
        val left = word.take(at)
        val right = language.capital(word.drop(at))
        isNoun(right) && store.frequencyOf(right) >= MIN_FREQUENCY && store.frequencyOf(left) >= MIN_FREQUENCY
    }
    
    private fun isCommon(word: String): Boolean = store.frequencyOf(word) >= MIN_FREQUENCY &&
        (store.bundledCasingOf(word) == word || readings(word).any { it.text == word } || word.first().isUpperCase() && store.bundledCasingOf(word) == language.allSmall(word))
    
    private fun isNoun(word: String): Boolean = readings(word).any { it.text == word && it.lexeme.partOfSpeech == NOUN }
    
    private fun isOneSlipAway(a: String, b: String): Boolean =
        a != b && (EditDistance.isSwap(a, b) || EditDistance.weightedDistance(a, b, 1, 1) { x, y -> if (x == y) 0 else 1 } <= 1)
    
    private companion object {
        
        // The form layer's own codes, see `WordForms.kt`.
        const val VERB = "V"
        const val NOUN = "N"
        const val PROPER_NOUN = "PROPN"
        const val NON_FINITE = "NFIN"
        val PERSONAL = setOf("PERS", "REFL")
        val DEGREES = setOf("POS", "CMPR", "SPRL")
        val PARTICIPLE = setOf("PTCP", "PST")
        
        /** The functions a participle has in front of no particular word: "acheté" beside "acheter". */
        val NEUTRAL = setOf("MASC", "SG")
        
        /** What a verb form says besides its person. A form that says something else about it would be just as right. */
        val TENSES = setOf("PST", "IPFV", "FUT", "PLUP", "AOR", "PRF", "PROG", "HAB", "EVID", "NEC", "OPT", "NEG", "POT")
        
        const val MIN_TYPO_LENGTH = 2
        
        /** Shorter words have too many neighbours, so only the very common ones are asked for ("ed" for "es"). */
        const val MIN_USUAL_LENGTH = 3
        const val VERY_COMMON = 10_000L
        const val MIN_PART = 2
        const val MAX_SEPARATED = 3
        const val MIN_COMPOUND_PART = 4
        const val MAX_NEIGHBOURS = 12
        
        /** A long word has so few neighbours that a rare one is worth asking for. */
        const val LONG_WORD = 8
        const val MIN_FREQUENCY = 20L
        const val RARE_FREQUENCY = 10L
        const val MORE_COMMON = 100L
        val ALPHABETS = listOf(('a'..'z').toList(), ('а'..'я') + "ґђєіїјљњћџ".toList(), ('α'..'ω').toList())
    }
}
