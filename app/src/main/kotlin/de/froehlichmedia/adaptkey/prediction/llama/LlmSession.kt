// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

/**
 * D-694 (LLM Integration): decides when the model is in memory and whether this phone is fast enough for it.
 *
 * The model is loaded when typing starts ([warmUp]) and given back under memory pressure ([release]) or after a longer pause
 * ([releaseIfIdle]). A phone that repeatedly misses the time limit gets no further questions until the process starts anew.
 *
 * Everything but [cancel] and [isPaused] blocks and must not run on the main thread.
 *
 * @param engine the engine that owns the native side
 * @param modelPath returns the path of the installed model, or null without one; asked anew before every load
 * @param now the clock in milliseconds; must not jump
 */
class LlmSession(
    private val engine: LlamaNwpEngine,
    private val modelPath: () -> String?,
    private val now: () -> Long
) {
    
    private var lastUse = 0L
    private var lateInARow = 0
    private var lateOptionalInARow = 0
    private var firstAnswer = true
    
    /** True once this phone has missed the time limit [LATE_LIMIT] times in a row. */
    @Volatile
    var isPaused = false
        private set
    
    /**
     * Loads the model unless it is loaded already.
     *
     * @return true if questions can be asked now
     */
    @Synchronized
    fun warmUp(): Boolean {
        if (isPaused) {
            return false
        }
        lastUse = now()
        if (engine.isAvailable) {
            return true
        }
        firstAnswer = true
        return modelPath()?.let { engine.loadModel(it) } ?: false
    }
    
    /**
     * D-673 (Proofread Panel): loads the model for reading a long text. [release] has to follow, so that the memory of the copy is
     * given back.
     *
     * @param weightCopy whether to keep a second copy of the weights, see [LlamaNwpEngine.loadModel]
     *
     * @return true if questions can be asked now
     */
    @Synchronized
    fun warmUpForReading(weightCopy: Boolean): Boolean {
        if (isPaused) {
            return false
        }
        lastUse = now()
        if (!weightCopy && engine.isAvailable) {
            return true
        }
        firstAnswer = true
        return modelPath()?.let { engine.loadModel(it, weightCopy = weightCopy) } ?: false
    }
    
    /**
     * Compares the forms as the next word after the text. Never loads the model: a missing answer is better than a late one.
     *
     * @param text the text before the word, without a trailing space
     * @param forms the existing forms, at most [LlamaNwpEngine.MAX_FORMS] different ones
     * @param limitMs the time limit in milliseconds
     * @param isOptional D-698: true for a long question the phone may be too slow for although it manages the others. It is
     *        counted on its own: after [LATE_LIMIT] late answers in a row only such questions are not asked any more.
     *
     * @return the scores, or why there are none
     */
    @Synchronized
    fun score(text: String, forms: List<String>, limitMs: Int = LlamaNwpEngine.SCORE_LIMIT_MS, isOptional: Boolean = false): FormScores {
        if (isPaused || isOptional && lateOptionalInARow >= LATE_LIMIT) {
            return FormScores.Unavailable
        }
        lastUse = now()
        val answer = engine.scoreForms(text, forms, limitMs)
        when (answer) {
            // Right after loading, the weights still come from the storage. That says nothing about the phone's speed.
            is FormScores.Late -> if (!firstAnswer) {
                if (isOptional) lateOptionalInARow++ else lateInARow++
            }
            is FormScores.Scored -> if (isOptional) lateOptionalInARow = 0 else lateInARow = 0
            else -> return answer
        }
        firstAnswer = false
        if (lateInARow >= LATE_LIMIT) {
            isPaused = true
            engine.unload()
        }
        return answer
    }
    
    /**
     * D-673 (Proofread Panel): compares a sentence with variants of itself, see [LlamaNwpEngine.scoreSentence]. A late answer says
     * nothing about the speed while typing, so it is not counted.
     *
     * @param before the text before the sentence, without a trailing space
     * @param sentence the sentence as written, without line breaks
     * @param variants the variants, each with one other word
     * @param limitMs the time limit in milliseconds
     *
     * @return the lead of every variant, or why there is no answer
     */
    @Synchronized
    fun scoreSentence(before: String, sentence: String, variants: List<SentenceVariant>, limitMs: Int): FormScores {
        lastUse = now()
        return if (isPaused) FormScores.Unavailable else engine.scoreSentence(before, sentence, variants, limitMs)
    }
    
    /** Withdraws all questions asked so far. Returns at once and may be called from any thread. */
    fun cancel() = engine.cancelScoring()
    
    /** Frees the memory of the model. The next [warmUp] loads it again. */
    @Synchronized
    fun release() = engine.unload()
    
    /** @return the ARM level of the CPU library in use, for the diagnostic log */
    fun cpuVariant(): String = engine.cpuVariant()
    
    /** Ends the session for good. */
    @Synchronized
    fun close() = engine.close()
    
    /**
     * Frees the memory of the model if nothing was asked for [IDLE_MS].
     *
     * @return true if the model is not in memory any more
     */
    @Synchronized
    fun releaseIfIdle(): Boolean {
        if (engine.isAvailable && now() - lastUse >= IDLE_MS) {
            engine.unload()
        }
        return !engine.isAvailable
    }
    
    companion object {
        
        /** So many late answers in a row mean that the phone is too slow. */
        const val LATE_LIMIT = 5
        
        /** Loading takes about 0.3 s, so the pause may be short. */
        const val IDLE_MS = 5 * 60_000L
    }
}
