// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlichmedia

package de.froehlichmedia.adaptkey.prediction.llama

/**
 * The real JNI bridge to the `adaptkey_llm` native library (the qwen3-model-transfer
 * plan, M1): the plan primitives over the vendored llama.cpp snapshot, declared
 * in `app/src/main/cpp/adaptkey-llm.cpp`.
 *
 * Exists only so [RealNative] can hold it; nothing else touches this class. The
 * shared library loads on the first construction (the companion init) - JVM unit
 * tests never construct it, they drive [LlamaNwpEngine] through a fake
 * [LlamaNwpEngine.Native] instead, so the whole wrapper contract stays testable
 * without a native runtime.
 *
 * All calls are synchronous and heavy; the caller must invoke them off the IME main
 * thread (the wrapper's own executor owns that discipline).
 */
internal class LlamaJni {
    
    companion object {
        init {
            System.loadLibrary("adaptkey_llm")
        }
    }
    
    /** Loads the GGUF at [path] with the fixed context parameters (n_batch=128,
     *  n_seq_max=2, flash attention on, CPU-only). Returns false on any failure. */
    external fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean
    
    /** Tokenizes [text], applies the 32-48-token window cap, LCP-truncates the
     *  persistent cache and decodes only the appended tail. Returns the new resident
     *  token count, or -1 on failure. */
    external fun syncContext(text: String): Int
    
    /** Rolls the synced context out into up to [topK] next words on the scratch
     *  sequence and returns the RAW continuation text (no prefix echo). */
    external fun predictNextWords(prefix: String, topK: Int): String
    
    /** The last rollout's seed word-choice confidence (the top-1 softmax probability of the
     *  first word-start decision, 0..1), or -1.0 when that rollout produced no reading. The
     *  confidence gate's Kotlin-facing reading (the Qwen3 echo finding): the device round
     *  tunes the native floor against the values the diagnostic lines carry. */
    external fun getLastTop1Probability(): Float
    
    /** D-694: scores [forms] as the next word after [text] within [budgetMs]. The first element of the answer is the status
     *  (0 = ok, 1 = aborted, 2 = failed); only after 0 one score per form follows. */
    external fun scoreForms(text: String, forms: Array<String>, budgetMs: Int, request: Int): FloatArray
    
    /** D-694: aborts [scoreForms] calls whose request number is at most [request]. The only call that may come from
     *  another thread while one is running. */
    external fun cancelScoring(request: Int)
    
    /** D-694: the ARM level of the CPU library that [loadModel] chose for this phone, for the diagnostic log. */
    external fun getCpuVariant(): String
    
    /** Debug hook: the first vocabulary pieces of the GGUF-carried tokenizer. */
    external fun getVocabDebug(): Array<String>
    
    /** Frees the loaded model and context. After this, every call fails cleanly
     *  until [loadModel] succeeds again. */
    external fun close()
}
