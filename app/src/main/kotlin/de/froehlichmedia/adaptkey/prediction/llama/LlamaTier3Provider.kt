// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import android.content.Context
import de.froehlichmedia.adaptkey.prediction.Tier3Decoding
import de.froehlichmedia.adaptkey.prediction.Tier3Prompt
import de.froehlichmedia.adaptkey.prediction.Tier3Provider
import de.froehlichmedia.adaptkey.prediction.Tier3Request
import de.froehlichmedia.adaptkey.prediction.Tier3ResponseParser
import de.froehlichmedia.adaptkey.prediction.Tier3Result
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import java.io.File

/**
 * The llama.cpp (GGUF) tier-3 backend (the qwen3-model-transfer plan, M2): the Qwen3
 * mini-LLM behind the UNCHANGED [Tier3Provider] seam, replacing the ONNX backend at the
 * same place ([de.froehlichmedia.adaptkey.AdaptKeyService]'s provider build). Orchestrator,
 * merge with the agreement boost, amber marking, parsers and gates all stay model-agnostic
 * (the Befund-11-Grundsatz holds into the new runtime).
 *
 * The production task runs as a RAW continuation over the persistent KV cache:
 * - [predict] (the composing-refine): the context window including the composing token
 *   ([Tier3Prompt.build]) syncs the cache, the rollout completes the token, and the
 *   completion-only parser ([Tier3ResponseParser], Befund 8) takes the letter head. The
 *   rollout asks for exactly ONE word - a completion is one word, and the parser never
 *   wanted the continuation's rest (finding 8 removed that spillover).
 *
 * The word-end next-word task (predictNextWord) was REMOVED with the D-654 M2 drop (the
 * user's verdict: five device rounds never produced a usable free next-word chip - the
 * word-end bar is pure tier-1 now). The parser, the echo/loop filters and the next-word
 * decoding budget (Tier3Decoding.NEXT_WORD) died with it; the alternatives rollout itself
 * stays - the refine (topK=1) rides it, and the D-654 M3 casus inflection (the plan's frame
 * loop over the delivered candidates, splicing each into the current line and reading the
 * completion's letter head) reuses this same [predict] seam and its rollout.
 * - [predictFamily] is deliberately NOT overridden: the interface default returns
 *   [de.froehlichmedia.adaptkey.prediction.Tier3FamilyResult.EMPTY] - the plan's §3.8 call
 *   parks family GENERATION under a BASE model (the finding-10 lesson: instruction prompts
 *   cannot survive what even the Instruct model ignored), while family LEARNING from real
 *   chips keeps harvesting. The family-reprocess channel runs inert with this backend.
 *
 * Synchronous and heavy like the seam demands: the caller invokes every task off the IME
 * main thread (the service's own executors; the engine serializes the native side on its
 * own executor on top).
 */
class LlamaTier3Provider internal constructor(
    private val engine: LlamaNwpEngine,
    private val decoding: Tier3Decoding
) : Tier3Provider, AutoCloseable {
    
    /** The runtime pin travels in the provider-build diagnostic line (the swap verification). */
    val architectureInfo: String get() = "llama.cpp/v$LLAMA_PIN n_ctx=${LlamaNwpEngine.DEFAULT_N_CTX}"
    
    override val isAvailable: Boolean
        get() = engine.isAvailable
    
    override fun predict(request: Tier3Request): Tier3Result {
        val context = Tier3Prompt.build(request)
        if (engine.syncContext(context) < 0) {
            return Tier3Result.EMPTY
        }
        val raw = engine.predictNextWords("", 1)
        // D-654 round 7: the raw continuation rides the result - the refine's llm=[] answers
        // were undiagnosable on the device without it (the rollout's start-token selection and
        // the completion-cap discards are invisible otherwise).
        return Tier3Result(
            Tier3ResponseParser.parse(request.input, raw, decoding.numCandidates),
            raw = raw.take(120)
        )
    }
    
    /**
     * Primes the persistent cache to [target] (the qwen3-model-transfer plan, M3): the same
     * sync a request would run, moved early into the caret's own debounce window. The caller
     * builds [target] with the SAME pure builders and the SAME inputs the requests use
     * (the word-end window shape, built by [de.froehlichmedia.adaptkey.prediction.Tier3NextWordPrompt]
     * in the service - since the D-654 M2 drop it no longer serves a word-end LLM request but
     * still front-loads the token shapes the composing-refine's own syncs append onto), so the
     * parity is guaranteed by construction and the next request's sync finds the cache already
     * in shape - append cost only, and a caret jump that left text behind truncates before any
     * stale continuation can be asked for.
     *
     * @return the resident token count after the sync, or null when the engine is unavailable
     *         or the sync failed (the caller logs the distinction)
     */
    fun primeSync(target: String): Int? {
        if (!engine.isAvailable) {
            return null
        }
        return engine.syncContext(target).takeIf { it >= 0 }
    }
    
    override fun close() {
        engine.close()
    }
    
    companion object {
        
        /** The vendored llama.cpp snapshot's release (the M1 pin, see app/src/main/cpp/llama.cpp/). */
        const val LLAMA_PIN = "1.1.1"
        
        /**
         * Builds the backend when a model is installed AND loads, else returns null (the
         * keyboard stays on the inert no-op backend). The single-slot model file carries the
         * GGUF bytes under its current [Tier3ModelFiles.MODEL_FILE] name until M4 renames it.
         *
         * @param context any valid context
         * @param decoding the decoding parameters
         * @return the backend, or null when no model is present or the load failed
         */
        fun createIfAvailable(context: Context, decoding: Tier3Decoding = Tier3Decoding.DEFAULT): LlamaTier3Provider? {
            if (!Tier3ModelStorage.isModelInstalled(context)) {
                return null
            }
            val modelPath = File(Tier3ModelStorage.modelDir(context), Tier3ModelFiles.MODEL_FILE).absolutePath
            val engine = LlamaNwpEngine.create()
            if (!engine.loadModel(modelPath)) {
                engine.close()
                return null
            }
            return LlamaTier3Provider(engine, decoding)
        }
    }
}
