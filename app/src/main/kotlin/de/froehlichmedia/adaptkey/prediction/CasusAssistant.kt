// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.prediction.llama.FormScores

/**
 * D-694 (LLM Integration): decides when the mini-LLM is asked for the case of the next word, and keeps the answer.
 *
 * One text is asked about once, and once more only if the first answer was too late. Typing on in the same word neither repeats
 * nor aborts the question, since the text before the word stays the same. A new text aborts the question before it. While the
 * caret is being moved, every stop on the way withdraws the last question; only where it rests long enough one question reaches
 * the model.
 *
 * All functions are called on the main thread.
 *
 * @param score asks the model and blocks: the text, the forms, the time limit in milliseconds
 * @param abort aborts the question that is running
 * @param inBackground runs a task off the main thread, one after the other
 * @param onMain runs a task on the main thread after a delay in milliseconds; the returned function withdraws it
 * @param onAnswer called when the answer to the current text has become better
 * @param onSource called for every question answered: true if the user's own texts were enough, false if the model was needed
 */
class CasusAssistant(
    private val score: (String, List<String>, Int) -> FormScores,
    private val abort: () -> Unit,
    private val inBackground: (() -> Unit) -> Unit,
    private val onMain: (Long, () -> Unit) -> () -> Unit,
    private val onAnswer: () -> Unit,
    private val onSource: (Boolean) -> Unit = {}
) {
    
    private class Question(val text: String, val isRepeated: Boolean) {
        
        var answer: CasusEngine.Answer? = null
        var running = false
        var isLate = false
        var askedAdjectives = false
        var withdraw: () -> Unit = {}
    }
    
    private var current: Question? = null
    
    /**
     * @param text the text before the word
     *
     * @return what is known about the word after this text, or null without an answer yet
     */
    fun answerFor(text: String): CasusEngine.Answer? = current?.takeIf { it.text == text }?.answer
    
    /** The text of the current question, or null without one. */
    val currentText: String?
        get() = current?.text
    
    /**
     * Asks about the word after the text, unless that has happened already.
     *
     * @param text the text before the word, without a trailing space
     * @param engine returns the engine of the language; called in the background
     * @param restMs so long nothing else may be asked before the question goes to the model
     * @param limitMs the time limit for the model
     * @param useLearned whether the user's own texts may be used; false in incognito fields
     */
    fun ask(text: String, engine: () -> CasusEngine?, restMs: Long, limitMs: Int, useLearned: Boolean = true) {
        val same = current?.takeIf { it.text == text }
        if (same != null && (!same.isLate || same.isRepeated)) {
            return
        }
        forget()
        val question = Question(text, isRepeated = same != null)
        current = question
        question.withdraw = onMain(restMs) {
            question.running = true
            inBackground {
                val casus = engine()
                val answer = casus?.questionFor(text, useLearned)
                val learned = answer?.let { casus.learnedAnswer(it) }
                val scores = if (learned == null) casus?.let { score(text, it.nounForms, limitMs) } else null
                onMain(0) {
                    question.running = false
                    question.isLate = scores is FormScores.Late
                    val complete = learned ?: (scores as? FormScores.Scored)?.let { answer?.withNouns(it.values) }
                    if (complete != null) {
                        onSource(learned != null)
                        if (current === question) {
                            question.answer = complete
                            onAnswer()
                        }
                    }
                }
            }
        }
    }
    
    /**
     * Asks the second question for the current text, the one about adjectives. Only needed if there is one among the
     * suggestions, which saves battery.
     *
     * @param engine returns the engine of the language; called in the background
     * @param limitMs the time limit for the model
     */
    fun askAdjectives(engine: () -> CasusEngine?, limitMs: Int) {
        val question = current ?: return
        val answer = question.answer ?: return
        if (question.askedAdjectives) {
            return
        }
        question.askedAdjectives = true
        question.running = true
        inBackground {
            val scores = engine()?.let { score(question.text, it.adjectiveForms, limitMs) }
            onMain(0) {
                question.running = false
                if (answer.isLearned && scores is FormScores.Scored) {
                    onSource(false)
                }
                if (current === question && scores is FormScores.Scored) {
                    question.answer = answer.withAdjectives(scores.values)
                    onAnswer()
                }
            }
        }
    }
    
    /** Drops the current text with its question and answer, e.g. because the caret moves or the field changes. */
    fun forget() {
        val question = current ?: return
        current = null
        question.withdraw()
        if (question.running) {
            abort()
        }
    }
}
