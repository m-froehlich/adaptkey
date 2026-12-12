// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import android.content.Context
import de.froehlichmedia.adaptkey.prediction.Tier3Decoding
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordAnswer
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordPrompt
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordRequest
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordResponseParser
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
 * Both production tasks run as RAW continuations over the persistent KV cache:
 * - [predictNextWord] (the word-end moment): the sentence-aligned context window
 *   ([Tier3NextWordPrompt.build]) syncs the cache (tokenize + the JNI-side 32-48-token cap +
 *   LCP truncation - consecutive keystrokes append only their new tokens), and the
 *   empty-prefix rollout continues from the context's end; the first raw continuation words
 *   are the candidates ([Tier3NextWordResponseParser], the Befund-10 contract). Device finding
 *   3 of the Qwen3 round armed the parser with the ECHO FILTER (a word of the model's own
 *   prompt window is the echo, never the prediction) and the rollout with the native
 *   CONFIDENCE GATE (a flat word-start distribution stops the rollout - no chips beat
 *   arbitrary chips); the seed's word-choice confidence travels with the answer as
 *   [Tier3NextWordAnswer.modelConfidence], the echo drops as its echoDropped count.
 * - [predict] (the composing-refine): the context window including the composing token
 *   ([Tier3Prompt.build]) syncs the cache, the rollout completes the token, and the
 *   completion-only parser ([Tier3ResponseParser], Befund 8) takes the letter head. The
 *   rollout asks for exactly ONE word - a completion is one word, and the parser never
 *   wanted the continuation's rest (finding 8 removed that spillover). The confidence gate
 *   applies here too: a flat seed yields the empty result (the window keeps its own chips).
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
        return Tier3Result(Tier3ResponseParser.parse(request.input, raw, decoding.numCandidates))
    }
    
    override fun predictNextWord(
        request: Tier3NextWordRequest,
        decoding: Tier3Decoding
    ): Tier3NextWordAnswer {
        // Device finding 2 of the Qwen3 round (the user's Gemini hint, desktop-verified): the
        // GPT-2-style BPE tokenizers (Qwen3/EuroLLM/SmolLM2/Salamandra) carry their word-boundary
        // distribution on the SPACE-PREFIXED (Ġ) pieces. A context fed WITH its trailing space
        // consumes the space as its own token, and the distribution after it collapses into
        // web-text continuations ("10x10 Zoll Quadrats...", "10-Euro-Scheins..."); the SAME model
        // file fed WITHOUT the trailing space continues with a Ġ word piece and produces
        // casus-perfect German ("eines grünen" -> " Reißverschlusses ist ein Zeichen für eine
        // gute Qualität"). The trailing space is the merged word-boundary of the tier-1 world -
        // the llama tokenizer's world puts it INTO the next token, so it must not be fed.
        val context = Tier3NextWordPrompt.build(request).trimEnd()
        if (context.isEmpty()) {
            // The document guard collapsed the window to an empty current line (the fresh-line
            // moment after a line-break commit on a multi-line note): no context exists to feed -
            // the empty answer WITHOUT touching the warm cache (the next request's LCP handles
            // the shape change; clearing here would only force a re-prefill).
            return Tier3NextWordAnswer.EMPTY
        }
        if (engine.syncContext(context) < 0) {
            return Tier3NextWordAnswer.EMPTY
        }
        val raw = engine.predictNextWords("", decoding.numCandidates)
        // Device finding 3 of the Qwen3 round: the rollout's seed word-choice confidence rides
        // the answer (the echo filter's count comes back with the parse itself) - the conf=
        // field of the service's diagnostic line is the device round's tuning instrument for
        // the native gate's floor, and the echoDropped count is its echo verification.
        val modelConfidence = engine.getLastTop1Probability()
        return Tier3NextWordResponseParser.parse(request, raw, decoding.numCandidates)
            .copy(modelConfidence = modelConfidence.toDouble())
    }
    
    /**
     * Primes the persistent cache to [target] (the qwen3-model-transfer plan, M3): the same
     * sync a request would run, moved early into the caret's own debounce window. The caller
     * builds [target] with the SAME pure builders and the SAME inputs the dispatch uses
     * (the word-end task's sentence-aligned window, or the refine task's context-plus-token
     * construction), so the parity is guaranteed by construction and the next request's sync
     * finds the cache already in shape - append cost only, and a caret jump that left text
     * behind truncates before any stale continuation can be asked for.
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
