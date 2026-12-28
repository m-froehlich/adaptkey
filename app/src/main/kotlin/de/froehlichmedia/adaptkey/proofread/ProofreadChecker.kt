// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import de.froehlichmedia.adaptkey.prediction.llama.SentenceVariant
import java.util.Locale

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
 * @param trace receives one line per sentence for the diagnostic log: what was asked and how it ended. Null if nobody reads it
 * @param score compares a sentence after a text with its variants, see
 *        [de.froehlichmedia.adaptkey.prediction.llama.LlmSession.scoreSentence]
 */
class ProofreadChecker(
    private val text: String,
    private val language: ProofreadLanguage,
    abbreviations: Set<String>,
    private val alternatives: ProofreadAlternatives,
    private val trace: ((String) -> Unit)? = null,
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
     * @return the findings in the order of the text, at most one per word
     */
    fun check(sentence: ProofreadSentence, limit: (ProofreadAlternatives.Source) -> Float = ::limitOf): ProofreadResult {
        val options = sentence.words.filter { it.text !in names && !isRightPart(it) }.flatMap { word ->
            alternatives.of(word.text, word.isFirst, isAfterPronoun(word)).map { (text, source) -> ProofreadFinding(word, text, source, 0f) }
        } + sentence.words.zipWithNext().mapNotNull(::joined)
        if (options.isEmpty()) {
            return ProofreadResult.Checked(emptyList())
        }
        val first = when (val answer = ask(sentence, options, emptyList())) {
            is FormScores.Scored -> options.mapIndexed { i, option -> option.copy(lead = answer.values[i]) }
            else -> return withoutAnswer(sentence, answer, options.size)
        }
        val findings = clear(first, limit)
        // One error can hide another beside it, so what is left there is compared again in the corrected sentence.
        val rest = options.filter { option ->
            findings.none { it.word.start < option.word.end && option.word.start < it.word.end } && findings.any { isNear(it.word, option.word) }
        }
        val second = if (findings.isEmpty() || rest.isEmpty()) emptyList() else when (val answer = ask(sentence, rest, findings)) {
            is FormScores.Scored -> rest.mapIndexed { i, option -> option.copy(lead = answer.values[i]) }
            else -> return withoutAnswer(sentence, answer, rest.size)
        }
        val all = (findings + clear(second, limit)).sortedBy { it.word.start }
        trace?.invoke(describe(sentence, first, second, all, limit))
        return ProofreadResult.Checked(all)
    }
    
    /** Side by side or with one word between them. */
    private fun isNear(a: ProofreadWord, b: ProofreadWord): Boolean {
        val between = if (a.start < b.start) text.substring(a.end, maxOf(a.end, b.start)) else text.substring(b.end, maxOf(b.end, a.start))
        return between.trim().none { it.isWhitespace() }
    }
    
    /** "ich mache", also "j'ai", but not "a-t-il mangé". */
    private fun isAfterPronoun(word: ProofreadWord): Boolean {
        val before = text.substring(0, word.start)
        val pronoun = before.dropLast(1).takeLastWhile { it.isLetter() }
        val isBeside = before.isNotEmpty() && (before.last() == ' ' || before.last() in ProofreadText.APOSTROPHES)
        return isBeside && language.allSmall(pronoun) in language.pronouns && before.getOrNull(before.length - pronoun.length - 2) != '-'
    }
    
    /** @param corrected the findings that are already put right in the sentence */
    private fun ask(sentence: ProofreadSentence, options: List<ProofreadFinding>, corrected: List<ProofreadFinding>): FormScores {
        val written = StringBuilder(text.substring(sentence.start, sentence.end))
        corrected.asReversed().forEach { written.replace(it.word.start - sentence.start, it.word.end - sentence.start, it.correction) }
        val variants = options.map { option ->
            val moved = corrected.filter { it.word.start < option.word.start }.sumOf { it.correction.length - it.word.text.length }
            SentenceVariant(option.word.start - sentence.start + moved, option.word.text.length, option.correction)
        }
        return score(textBefore(sentence.start), oneLine(written.toString()), variants)
    }
    
    private fun withoutAnswer(sentence: ProofreadSentence, answer: FormScores, variants: Int): ProofreadResult {
        trace?.invoke("@${sentence.start} $answer variants=$variants")
        return if (answer == FormScores.Cancelled || answer == FormScores.Unavailable) ProofreadResult.Stopped else ProofreadResult.Skipped
    }
    
    /** The options that win clearly enough, at most one per word and only the clearer one of two neighbours. */
    private fun clear(scored: List<ProofreadFinding>, limit: (ProofreadAlternatives.Source) -> Float): List<ProofreadFinding> = withoutNeighbours(
        scored.groupBy { it.word }.mapNotNull { (_, sameWord) ->
            sameWord.maxBy { it.lead - limit(it.source) }.takeIf { it.lead >= limit(it.source) } ?: unmarked(sameWord)
        }
    ) { it.lead - limit(it.source) }
    
    /** Everything that came close, and the unknown words there was nothing to ask about. The text itself is not in it. */
    private fun describe(
        sentence: ProofreadSentence, first: List<ProofreadFinding>, second: List<ProofreadFinding>, findings: List<ProofreadFinding>, limit: (ProofreadAlternatives.Source) -> Float
    ): String {
        // The second comparison is the better one for a word that was asked for twice.
        val asked = second.map { it.word }.toSet()
        val scored = first.filter { it.word !in asked } + second
        val close = scored.filter { it.lead > 0 || it in findings }.groupBy { it.word }.values.flatMap { sameWord ->
            sameWord.sortedByDescending { it.lead - limit(it.source) }.take(TRACED)
        }.sortedBy { it.word.start }.joinToString("; ") {
            "${if (it in findings) "+" else "-"}${it.word.text}>${it.correction} ${it.source} ${"%.1f".format(Locale.ROOT, it.lead)}/${limit(it.source)}"
        }
        val starts = scored.map { it.word.start }.toSet()
        val open = sentence.words.filter { it.start !in starts && alternatives.isUnknown(it.text) }.joinToString(" ") { it.text }
        return "@${sentence.start} words=${sentence.words.size} variants=${scored.size} [$close]" + if (open.isEmpty()) "" else " nothing for: $open"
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
        
        /** So many alternatives of one word are worth a look in the log. */
        private const val TRACED = 2
        
        /** The text before a sentence is one to two windows long. */
        private const val WINDOW = 240
        
        private const val LIMIT = 4f
        private const val SLIP_LIMIT = 2.5f
        private const val UNKNOWN_LIMIT = 6f
        
        /** After "ich" the model hardly errs about the verb: in eight languages it found 357 of 388 wrong forms and doubted 3 of 529 right ones. */
        private const val AGREEMENT_LIMIT = 2.5f
        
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
            ProofreadAlternatives.Source.AGREEMENT -> AGREEMENT_LIMIT
            ProofreadAlternatives.Source.UNMARKED -> UNMARKED_LIMIT
            ProofreadAlternatives.Source.RARE -> RARE_LIMIT
            ProofreadAlternatives.Source.TYPO, ProofreadAlternatives.Source.SPACE -> UNKNOWN_LIMIT
            else -> LIMIT
        }
    }
}
