// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The llama.cpp (GGUF) next-word engine wrapper (the qwen3-model-transfer plan, M1) -
 * the native foundation behind the later `LlamaTier3Provider` (M2), with no keyboard
 * behaviour wired to it yet: a build with this class ships the dormant runtime only.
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
        
        /** Returns the new resident token count, or -1 on failure (see the plan's
         *  LCP-sync contract). */
        fun syncContext(text: String): Int
        
        /** Returns the raw continuation text, empty when nothing usable was produced. */
        fun predictNextWords(prefix: String, topK: Int): String
        
        /** Returns the last rollout's seed word-choice confidence (the top-1 softmax
         *  probability of the first word-start decision, 0..1), or -1.0 when that rollout
         *  produced no reading. Implementers must tolerate being called repeatedly. */
        fun getLastTop1Probability(): Float
        
        /**
         * D-694: scores [forms] as the next word after [text]. Gives up after [budgetMs] or once [request] is cancelled.
         *
         * @return [STATUS_OK] followed by one score per form, or only [STATUS_ABORTED] or another status
         */
        fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray
        
        /** D-694: aborts every [scoreForms] call with a number up to [request]. Called from any thread, returns at once. */
        fun cancelScoring(request: Int)
        
        /** D-694: returns the ARM level of the CPU library in use, e.g. "armv8.6_1". */
        fun getCpuVariant(): String
        
        /** Returns the debug vocab sample (possibly empty). */
        fun getVocabDebug(): Array<String>
        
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
     */
    fun loadModel(path: String, nCtx: Int = DEFAULT_N_CTX, nThreads: Int = DEFAULT_N_THREADS): Boolean {
        if (closed) {
            return false
        }
        return executor.submit(Callable {
            if (available) {
                runCatching { native.close() }
            }
            val ok = runCatching { native.loadModel(path, nCtx, nThreads) }.getOrDefault(false)
            available = ok
            ok
        }).get()
    }
    
    /**
     * Syncs the persistent context to [text] (tokenize + token-window cap + LCP
     * truncate + append-decode). Returns the new resident token count, or -1 on
     * failure or while unavailable.
     */
    fun syncContext(text: String): Int {
        if (closed || !available) {
            return -1
        }
        return executor.submit(Callable {
            runCatching { native.syncContext(text) }.getOrDefault(-1)
        }).get()
    }
    
    /**
     * Rolls the synced context out into up to [topK] next words. Returns the RAW
     * continuation text (empty when nothing usable was produced or while unavailable).
     */
    fun predictNextWords(prefix: String, topK: Int): String {
        if (closed || !available) {
            return ""
        }
        return executor.submit(Callable {
            runCatching { native.predictNextWords(prefix, topK) }.getOrDefault("")
        }).get()
    }
    
    /**
     * Returns the last rollout's seed word-choice confidence (the top-1 softmax probability
     * of the first word-start decision, 0..1), or -1.0 when that rollout produced no reading
     * or while unavailable. Read it right after [predictNextWords] - the value belongs to
     * that call.
     */
    fun getLastTop1Probability(): Float {
        if (closed || !available) {
            return -1f
        }
        return executor.submit(Callable {
            runCatching { native.getLastTop1Probability() }.getOrDefault(-1f)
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
    fun scoreForms(text: String, forms: List<String>, limitMs: Int = SCORE_LIMIT_MS): FormScores {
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
                    val answer = runCatching { native.scoreForms(text, forms, left, request) }.getOrDefault(floatArrayOf())
                    when {
                        answer.firstOrNull() == STATUS_OK && answer.size == forms.size + 1 -> FormScores.Scored(answer.drop(1))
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
    
    /** Returns the debug vocab sample of the loaded tokenizer (empty while unavailable). */
    fun getVocabDebug(): Array<String> {
        if (closed || !available) {
            return arrayOf()
        }
        return executor.submit(Callable {
            runCatching { native.getVocabDebug() }.getOrDefault(arrayOf())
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
        
        /** D-694: after this time the answer is of no use any more. */
        const val SCORE_LIMIT_MS = 300
        
        /** D-694: so many different forms fit into one question (`FormScorer::MAX_SEQUENCES` minus the text itself). */
        const val MAX_FORMS = 39
        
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
 * The real [LlamaNwpEngine.Native] over [LlamaJni]. The shared library loads on
 * first use only - constructing [LlamaNwpEngine] with a fake native (the tests) never
 * touches it.
 */
private object RealNative : LlamaNwpEngine.Native {
    
    private val jni: LlamaJni by lazy { LlamaJni() }
    
    override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean {
        return jni.loadModel(path, nCtx, nThreads)
    }
    
    override fun syncContext(text: String): Int {
        return jni.syncContext(text)
    }
    
    override fun predictNextWords(prefix: String, topK: Int): String {
        return jni.predictNextWords(prefix, topK)
    }
    
    override fun getLastTop1Probability(): Float {
        return jni.getLastTop1Probability()
    }
    
    override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
        return jni.scoreForms(text, forms.toTypedArray(), budgetMs, request)
    }
    
    override fun cancelScoring(request: Int) {
        jni.cancelScoring(request)
    }
    
    override fun getCpuVariant(): String {
        return jni.getCpuVariant()
    }
    
    override fun getVocabDebug(): Array<String> {
        return jni.getVocabDebug()
    }
    
    override fun close() {
        jni.close()
    }
}
