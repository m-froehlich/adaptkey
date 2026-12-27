// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import de.froehlichmedia.adaptkey.prediction.llama.SentenceVariant

/**
 * D-673 (Proofread Panel): a word that should probably be another one.
 *
 * @property word the word as written
 * @property correction the word that fits better
 * @property lead how much more likely the sentence is with it, as a difference of log probabilities
 */
data class ProofreadFinding(val word: ProofreadWord, val correction: String, val source: ProofreadAlternatives.Source, val lead: Float)

/** D-673: what became of one sentence. */
sealed interface ProofreadResult {
    
    /** The sentence was checked. No findings do not mean that it is right. */
    data class Checked(val findings: List<ProofreadFinding>) : ProofreadResult
    
    /** The answer took too long or failed. The next sentence may work. */
    data object Skipped : ProofreadResult
    
    /** The run was cancelled, or there is no model any more. */
    data object Stopped : ProofreadResult
}

/**
 * D-673 (Proofread Panel): checks a text sentence by sentence. For every word the mini-LLM compares the sentence as written with the
 * sentence containing each alternative. Blocks while the model works, so it must not run on the main thread.
 *
 * @param text the whole text
 * @param language what is known about the language
 * @param abbreviations the language's abbreviations
 * @param alternatives the words that may stand in place of a written one
 * @param score compares a sentence after a text with its variants, see
 *        [de.froehlichmedia.adaptkey.prediction.llama.LlmSession.scoreSentence]
 */
class ProofreadChecker(
    private val text: String,
    private val language: ProofreadLanguage,
    abbreviations: Set<String>,
    private val alternatives: ProofreadAlternatives,
    private val score: (String, String, List<SentenceVariant>) -> FormScores
) {
    
    val sentences: List<ProofreadSentence> = ProofreadText.sentences(text, language, abbreviations)
    
    /** Unknown capitalised words that come up again: nobody makes the same typing error twice, but names return. */
    private val names: Set<String> = sentences.flatMap { it.words }
        .filter { it.text.first().isUpperCase() }
        .groupingBy { it.text }.eachCount()
        .filter { it.value > 1 && alternatives.isUnknown(it.key) }.keys
    
    /**
     * @param sentence one of [sentences]
     * @param limit how clearly an alternative of a source has to win
     *
     * @return the findings in the order of the text, at most one per word and only the clearer one of two neighbours
     */
    fun check(sentence: ProofreadSentence, limit: (ProofreadAlternatives.Source) -> Float = ::limitOf): ProofreadResult {
        val options = sentence.words.filter { it.text !in names && !isRightPart(it) }.flatMap { word ->
            alternatives.of(word.text, word.isFirst).map { (text, source) -> ProofreadFinding(word, text, source, 0f) }
        } + sentence.words.zipWithNext().mapNotNull(::joined)
        if (options.isEmpty()) {
            return ProofreadResult.Checked(emptyList())
        }
        val variants = options.map { SentenceVariant(it.word.start - sentence.start, it.word.text.length, it.correction) }
        val leads = when (val answer = score(textBefore(sentence.start), oneLine(text.substring(sentence.start, sentence.end)), variants)) {
            is FormScores.Scored -> answer.values
            FormScores.Late, FormScores.Failed -> return ProofreadResult.Skipped
            FormScores.Cancelled, FormScores.Unavailable -> return ProofreadResult.Stopped
        }
        val best = options.mapIndexed { i, option -> option.copy(lead = leads[i]) }
            .groupBy { it.word }
            .mapNotNull { (_, sameWord) -> sameWord.maxBy { it.lead - limit(it.source) }.takeIf { it.lead >= limit(it.source) } ?: unmarked(sameWord) }
        return ProofreadResult.Checked(withoutNeighbours(best) { it.lead - limit(it.source) })
    }
    
    /** The parts of a word with hyphens are only checked if the dictionary knows neither them nor the whole. */
    private fun isRightPart(word: ProofreadWord): Boolean = word.whole != null && !(alternatives.isUnknown(word.text) && alternatives.isUnknown(word.whole))
    
    /** @return how clearly an alternative of the source has to win in the text's language */
    fun limitOf(source: ProofreadAlternatives.Source): Float = language.limitOf(source) ?: limitFor(source)
    
    private fun textBefore(start: Int): String {
        // The window moves in large steps, so that the model has read most of it already with the sentence before.
        val from = maxOf(0, (start / WINDOW - 1) * WINDOW)
        val near = text.substring(from, start)
        // A window that begins inside a word would show the model a word that does not exist.
        val whole = if (from > 0) near.dropWhile { !it.isWhitespace() } else near
        return ("\n" + language.opening + " " + oneLine(whole).replace(SPACES, " ").trim()).trimEnd()
    }
    
    /**
     * Line breaks become spaces: after a salutation the model would expect a capital letter. So do emojis, which the native side cannot
     * read. Every character keeps its place.
     */
    private fun oneLine(part: String): String = part.map { if (it.isWhitespace() || it.isSurrogate()) ' ' else it }.joinToString("")
    
    private fun joined(words: Pair<ProofreadWord, ProofreadWord>): ProofreadFinding? {
        val (first, second) = words
        if (text.substring(first.end, second.start) != " ") {
            return null
        }
        val word = ProofreadWord(text.substring(first.start, second.end), first.start, first.isFirst)
        return alternatives.joined(first.text, second.text)?.let { ProofreadFinding(word, it, ProofreadAlternatives.Source.SPACE, 0f) }
    }
    
    /**
     * The word exists with marks only, so it is wrong even if the model does not say so: many people leave the marks out, and it has read
     * their texts. In 80,000 right words of 24 languages this rule was wrong 14 times.
     */
    private fun unmarked(sameWord: List<ProofreadFinding>): ProofreadFinding? =
        sameWord.firstOrNull { it.source == ProofreadAlternatives.Source.UNMARKED }?.copy(lead = UNMARKED_LIMIT)
    
    /** A word the dictionary does not know is wrong whatever stands beside it. */
    private fun isCertain(finding: ProofreadFinding): Boolean = finding.source == ProofreadAlternatives.Source.TYPO || finding.source == ProofreadAlternatives.Source.UNMARKED
    
    /** Of two findings side by side only the clearer one stays: often one error makes both look wrong. */
    private fun withoutNeighbours(findings: List<ProofreadFinding>, clarity: (ProofreadFinding) -> Float): List<ProofreadFinding> {
        val kept = ArrayList<ProofreadFinding>()
        for (finding in findings.sortedByDescending(clarity)) {
            val hasClearerNeighbour = kept.any { other ->
                val (first, second) = if (other.word.start < finding.word.start) other.word to finding.word else finding.word to other.word
                second.start < first.end || text.substring(first.end, second.start).isBlank()
            }
            if (!hasClearerNeighbour || isCertain(finding) && kept.none { it.word.start < finding.word.end && finding.word.start < it.word.end }) {
                kept.add(finding)
            }
        }
        return kept.sortedBy { it.word.start }
    }
    
    companion object {
        
        private val SPACES = Regex(" +")
        
        /** The text before a sentence is one to two windows long. */
        private const val WINDOW = 240
        
        private const val LIMIT = 4f
        private const val SLIP_LIMIT = 2.5f
        private const val UNKNOWN_LIMIT = 6f
        
        /** The dictionary knows the word with marks only. The model hesitates, since many people leave them out. */
        private const val UNMARKED_LIMIT = 0f
        private const val RARE_LIMIT = 10f
        
        /**
         * @param source where an alternative comes from
         *
         * @return how clearly it has to win unless the language has a limit of its own. Measured, see the plan `proofread-panel.md`.
         */
        fun limitFor(source: ProofreadAlternatives.Source): Float = when (source) {
            ProofreadAlternatives.Source.SLIP -> SLIP_LIMIT
            ProofreadAlternatives.Source.UNMARKED -> UNMARKED_LIMIT
            ProofreadAlternatives.Source.RARE -> RARE_LIMIT
            ProofreadAlternatives.Source.TYPO, ProofreadAlternatives.Source.SPACE -> UNKNOWN_LIMIT
            else -> LIMIT
        }
    }
}
