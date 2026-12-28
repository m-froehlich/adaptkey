// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The llama.cpp (GGUF) engine wrapper (the qwen3-model-transfer plan, M1; D-694): compares existing word forms as the
 * continuation of a text.
 *
 * The engine owns the native handle's discipline:
 * - a single daemon-thread executor serializes every native call (the concept's own
 *   principle: one thread owns the model, no concurrent decodes);
 * - the public API is synchronous and blocks on that executor's turn - callers are
 *   already off the IME main thread (the tier-3 dispatch discipline);
 * - [loadModel]'s success/failure is the whole availability story; while unavailable
 *   (or closed) the query calls short-circuit without touching the native side at all;
 * - [close] is idempotent and clears availability.
 *
 * The native contract is abstracted as [Native] so JVM tests pin every one of these
 * behaviours with a fake; the real bridge ([RealNative] over [LlamaJni]) loads only
 * on first use, so tests never touch the shared library.
 */
class LlamaNwpEngine(
    private val native: Native,
    private val executor: ExecutorService
) : AutoCloseable {
    
    /**
     * The native contract, mirroring the plan primitives in
     * `app/src/main/cpp/adaptkey-llm.cpp`. Every method is synchronous and may be
     * heavy; implementers must tolerate being called repeatedly.
     */
    interface Native {
        
        /**
         * Loads the GGUF at [path] with the fixed context parameters. Returns true
         * when the model is loaded and ready; false (never an exception) on failure.
         */
        fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean
        
        /** D-673: the same with a second copy of the weights in memory, which makes reading long texts faster. */
        fun loadModelWithCopy(path: String, nCtx: Int, nThreads: Int): Boolean = loadModel(path, nCtx, nThreads)
        
        /**
         * D-694: scores [forms] as the next word after [text]. Gives up after [budgetMs] or once [request] is cancelled.
         *
         * @return [STATUS_OK] followed by one score per form, or only [STATUS_ABORTED] or another status
         */
        fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray
        
        /**
         * D-673: tells how much more likely [sentence] after [before] is with each of [variants]. Gives up like [scoreForms].
         *
         * @return [STATUS_OK] followed by one lead per variant, or only [STATUS_ABORTED] or another status
         */
        fun scoreSentence(before: String, sentence: String, variants: List<SentenceVariant>, budgetMs: Int, request: Int): FloatArray =
            floatArrayOf()
        
        /** D-694: aborts every [scoreForms] call with a number up to [request]. Called from any thread, returns at once. */
        fun cancelScoring(request: Int)
        
        /** D-694: returns the ARM level of the CPU library in use, e.g. "armv8.6_1". */
        fun getCpuVariant(): String
        
        /** Frees the native model. After this the native side fails cleanly until a
         *  successful [loadModel]. */
        fun close()
    }
    
    @Volatile
    private var available = false
    
    @Volatile
    private var closed = false
    
    /** D-694: the number of the latest form comparison, and the number up to which they are withdrawn. */
    private val scoreRequests = AtomicInteger()
    private val cancelledRequests = AtomicInteger()
    
    /** True when a model is loaded and ready; false short-circuits every query. */
    val isAvailable: Boolean
        get() = available && !closed
    
    /**
     * Loads the GGUF at [path] (the single model slot - a re-load closes the previous
     * model first, mirroring the import flow's own single-slot replacement). Returns
     * true when the engine is available afterwards.
     *
     * D-673: [weightCopy] keeps a second copy of the weights in memory (370 MB), for reading long texts only.
     */
    fun loadModel(path: String, nCtx: Int = DEFAULT_N_CTX, nThreads: Int = DEFAULT_N_THREADS, weightCopy: Boolean = false): Boolean {
        if (closed) {
            return false
        }
        return executor.submit(Callable {
            if (available) {
                runCatching { native.close() }
            }
            val ok = runCatching {
                if (weightCopy) native.loadModelWithCopy(path, nCtx, nThreads) else native.loadModel(path, nCtx, nThreads)
            }.getOrDefault(false)
            available = ok
            ok
        }).get()
    }
    
    /**
     * D-694 (LLM Integration): compares existing word forms as the next word after [text]. The time limit includes the wait
     * for earlier calls, so an answer that comes back is never older than [limitMs].
     *
     * @param text the text before the word, without a trailing space
     * @param forms the forms to compare, at most [MAX_FORMS] different ones
     * @param limitMs the time limit in milliseconds
     *
     * @return the scores, or why there are none
     */
    fun scoreForms(text: String, forms: List<String>, limitMs: Int = SCORE_LIMIT_MS): FormScores =
        ask(forms.size, limitMs) { left, request -> native.scoreForms(text, forms, left, request) }
    
    /**
     * D-673 (Proofread Panel): compares a sentence with variants of itself.
     *
     * @param before the text before the sentence, without a trailing space
     * @param sentence the sentence as written, without line breaks
     * @param variants the variants, each with one other word
     * @param limitMs the time limit in milliseconds, see [scoreForms]
     *
     * @return for every variant how much more likely the sentence is with it, as a difference of log probabilities; negative
     *         infinity for a variant that was given up early. Or why there is no answer.
     */
    fun scoreSentence(before: String, sentence: String, variants: List<SentenceVariant>, limitMs: Int): FormScores =
        ask(variants.size, limitMs) { left, request -> native.scoreSentence(before, sentence, variants, left, request) }
    
    private fun ask(count: Int, limitMs: Int, question: (Int, Int) -> FloatArray): FormScores {
        if (closed || !available) {
            return FormScores.Unavailable
        }
        val request = scoreRequests.incrementAndGet()
        val askedAt = System.nanoTime()
        val task = Callable {
            val left = limitMs - ((System.nanoTime() - askedAt) / 1_000_000).toInt()
            when {
                !available -> FormScores.Unavailable
                request <= cancelledRequests.get() -> FormScores.Cancelled
                left <= 0 -> FormScores.Late
                else -> {
                    val answer = runCatching { question(left, request) }.getOrDefault(floatArrayOf())
                    when {
                        answer.firstOrNull() == STATUS_OK && answer.size == count + 1 -> FormScores.Scored(answer.drop(1))
                        answer.firstOrNull() != STATUS_ABORTED -> FormScores.Failed
                        request <= cancelledRequests.get() -> FormScores.Cancelled
                        else -> FormScores.Late
                    }
                }
            }
        }
        return executor.submit(task).get()
    }
    
    /** D-694: withdraws every [scoreForms] call made so far. Returns at once and may be called from any thread. */
    fun cancelScoring() {
        val request = scoreRequests.get()
        cancelledRequests.set(request)
        if (available && !closed) {
            runCatching { native.cancelScoring(request) }
        }
    }
    
    /** D-694: frees the native model but keeps the engine usable; [loadModel] brings the model back. */
    fun unload() {
        if (closed) {
            return
        }
        executor.submit {
            if (available) {
                available = false
                runCatching { native.close() }
            }
        }.get()
    }
    
    /** D-694: the ARM level of the CPU library chosen for this phone, for the diagnostic log; also known after a failed load. */
    fun cpuVariant(): String {
        if (closed) {
            return ""
        }
        return executor.submit(Callable {
            runCatching { native.getCpuVariant() }.getOrDefault("")
        }).get()
    }
    
    /**
     * Frees the native model and stops the executor. Idempotent; every call after
     * this short-circuits with the unavailable results.
     */
    override fun close() {
        if (closed) {
            return
        }
        closed = true
        executor.submit {
            if (available) {
                runCatching { native.close() }
            }
            available = false
        }.get()
        executor.shutdown()
    }
    
    companion object {
        
        /** The plan's capped context (n_ctx=512, M1). */
        const val DEFAULT_N_CTX = 512
        
        /** The plan's battery discipline (n_threads=4, §3.7). */
        const val DEFAULT_N_THREADS = 4
        
        /**
         * D-694: after this time an answer at a word end comes too late. A Pixel 9a needs 230 to 330 ms in real typing, more than
         * under the steady load of a measurement, since its cores are clocked down between two words.
         */
        const val SCORE_LIMIT_MS = 600
        
        /** D-694: so many different forms fit into one question (`FormScorer::MAX_SEQUENCES` minus the text itself). */
        const val MAX_FORMS = 39
        
        /**
         * D-673: a variant that is worse by so much after the text up to its own end is given up, as are all but [BEST] of one word. Both are
         * generous, since a right word can look bad until the words after it are read; tighter ones were twice as fast but lost corrections.
         */
        const val HOPELESS = 12f
        const val BEST = 99
        
        /** D-694: the first element of a native answer, see `ScoreStatus` in `app/src/main/cpp/form-scorer.h`. */
        const val STATUS_OK = 0f
        const val STATUS_ABORTED = 1f
        
        /**
         * Builds the engine over the real JNI bridge on its own single daemon-thread
         * executor. The real bridge loads lazily, so passing a custom [native] keeps
         * JVM tests off the shared library entirely.
         */
        fun create(native: Native = RealNative): LlamaNwpEngine {
            return LlamaNwpEngine(native, singleDaemonExecutor())
        }
        
        private fun singleDaemonExecutor(): ExecutorService {
            val counter = AtomicInteger(1)
            return Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "adaptkey-llm-" + counter.getAndIncrement()).apply {
                    isDaemon = true
                }
            }
        }
    }
}

/**
 * D-673 (Proofread Panel): a sentence with another word at one place.
 *
 * @property start the place of the written word in the sentence
 * @property length the length of the written word
 * @property word the other word
 */
data class SentenceVariant(val start: Int, val length: Int, val word: String)

/**
 * The real [LlamaNwpEngine.Native] over [LlamaJni]. The shared library loads on
 * first use only - constructing [LlamaNwpEngine] with a fake native (the tests) never
 * touches it.
 */
private object RealNative : LlamaNwpEngine.Native {
    
    private val jni: LlamaJni by lazy { LlamaJni() }
    
    override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean {
        return jni.loadModel(path, nCtx, nThreads, false)
    }
    
    override fun loadModelWithCopy(path: String, nCtx: Int, nThreads: Int): Boolean {
        return jni.loadModel(path, nCtx, nThreads, true)
    }
    
    override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
        return jni.scoreForms(text, forms.toTypedArray(), budgetMs, request)
    }
    
    override fun scoreSentence(before: String, sentence: String, variants: List<SentenceVariant>, budgetMs: Int, request: Int): FloatArray {
        val places = variants.flatMap { variant ->
            val start = sentence.substring(0, variant.start).toByteArray().size
            listOf(start, sentence.substring(variant.start, variant.start + variant.length).toByteArray().size)
        }
        val words = variants.map { it.word }.toTypedArray()
        return jni.scoreSentence(before, sentence, places.toIntArray(), words, LlamaNwpEngine.HOPELESS, LlamaNwpEngine.BEST, budgetMs, request)
    }
    
    override fun cancelScoring(request: Int) {
        jni.cancelScoring(request)
    }
    
    override fun getCpuVariant(): String {
        return jni.getCpuVariant()
    }
    
    override fun close() {
        jni.close()
    }
}
