// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import de.froehlichmedia.adaptkey.prediction.Tier3Decoding
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordAnswer
import de.froehlichmedia.adaptkey.prediction.Tier3NextWordRequest
import de.froehlichmedia.adaptkey.prediction.Tier3Request
import de.froehlichmedia.adaptkey.prediction.Tier3Result
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors

/**
 * JVM tests for the [LlamaTier3Provider] contracts (the qwen3-model-transfer plan, M2): the
 * provider drives a REAL [LlamaNwpEngine] over a scripted fake native, so the pins cover the
 * exact seam behaviour - the context window lands verbatim in `syncContext`, the RAW
 * continuation flows through the existing model-agnostic parsers (word candidates carry no
 * punctuation, the refine completes the token), a failed sync yields the empty answers without
 * ever touching the rollout, and the family task stays inert (the plan's §3.8 V1 call). No
 * shared library is loaded here.
 */
class LlamaTier3ProviderTest {
    
    /** Scriptable stand-in for the native bridge (same shape as LlamaNwpEngineTest's fake). */
    private class FakeNative : LlamaNwpEngine.Native {
        
        val calls = mutableListOf<String>()
        var loadResult = true
        var syncResult = 0
        var nextWordsResult = ""
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean {
            calls.add("loadModel:$path:$nCtx:$nThreads")
            return loadResult
        }
        
        override fun syncContext(text: String): Int {
            calls.add("syncContext:$text")
            return syncResult
        }
        
        override fun predictNextWords(prefix: String, topK: Int): String {
            calls.add("predictNextWords:$prefix:$topK")
            return nextWordsResult
        }
        
        override fun getVocabDebug(): Array<String> {
            calls.add("getVocabDebug")
            return arrayOf()
        }
        
        override fun close() {
            calls.add("close")
        }
    }
    
    private fun engine(native: FakeNative): LlamaNwpEngine {
        return LlamaNwpEngine(native, Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "test-llm").apply { isDaemon = true }
        })
    }
    
    private fun provider(native: FakeNative): LlamaTier3Provider {
        val engine = engine(native)
        engine.loadModel("/data/model.gguf")
        return LlamaTier3Provider(engine, Tier3Decoding.DEFAULT)
    }
    
    @Test
    fun `predictNextWord syncs the sentence window and parses the raw continuation`() {
        val native = FakeNative().apply {
            syncResult = 9
            nextWordsResult = "Tors. Das Haus"
        }
        provider(native).use { provider ->
            val request = Tier3NextWordRequest("Der Anstrich eines grünen ", "grünen")
            val answer = provider.predictNextWord(request, Tier3Decoding.NEXT_WORD)
            // The context window travels verbatim MINUS the trailing space (device finding 2:
            // the llama tokenizer's word-boundary distribution lives on the Ġ pieces - a fed
            // trailing space consumes the boundary and collapses the continuation into web text).
            assertEquals("syncContext:Der Anstrich eines grünen", native.calls[1])
            // The rollout is a pure continuation: empty prefix, one word per wanted candidate.
            assertEquals("predictNextWords::10", native.calls[2])
            // The existing parser's contract: the raw words WITHOUT their punctuation, the
            // context word excluded ("Tors." arrives as the word "Tors").
            assertEquals("Tors", answer.candidates[0].word)
            assertEquals("Das", answer.candidates[1].word)
            assertEquals("Haus", answer.candidates[2].word)
            assertEquals(3, answer.candidates.size)
            assertEquals("Tors. Das Haus", answer.raw)
        }
    }
    
    @Test
    fun `a failed next-word sync yields the empty answer without a rollout`() {
        val native = FakeNative().apply { syncResult = -1 }
        provider(native).use { provider ->
            val request = Tier3NextWordRequest("Der Anstrich eines grünen ", "grünen")
            assertEquals(Tier3NextWordAnswer.EMPTY, provider.predictNextWord(request, Tier3Decoding.NEXT_WORD))
            // The sync itself happened; the ROLLOUT is what never fires.
            assertEquals(2, native.calls.size)
            assertTrue(native.calls[1].startsWith("syncContext:"))
        }
    }
    
    @Test
    fun `predict syncs the context including the token and completes it`() {
        val native = FakeNative().apply {
            syncResult = 7
            // The raw continuation carries the token's missing suffix ("en" completes "grün").
            nextWordsResult = "en Toren"
        }
        provider(native).use { provider ->
            val request = Tier3Request("grün", "eines", "Der Anstrich eines grün")
            val result: Tier3Result = provider.predict(request)
            assertEquals("syncContext:Der Anstrich eines grün", native.calls[1])
            // The refine wants exactly ONE word: the completion (Befund 8, completion-only).
            assertEquals("predictNextWords::1", native.calls[2])
            assertEquals("grünen", result.suggestions[0].word)
            assertEquals(1, result.suggestions.size)
        }
    }
    
    @Test
    fun `a failed refine sync yields the empty result without a rollout`() {
        val native = FakeNative().apply { syncResult = -1 }
        provider(native).use { provider ->
            val request = Tier3Request("grün", "eines", "Der Anstrich eines grün")
            assertEquals(Tier3Result.EMPTY, provider.predict(request))
            assertEquals(2, native.calls.size)
            assertTrue(native.calls[1].startsWith("syncContext:"))
        }
    }
    
    @Test
    fun `predictFamily stays inert - the plan section 3-8 V1 call`() {
        val native = FakeNative()
        provider(native).use { provider ->
            val result = provider.predictFamily(de.froehlichmedia.adaptkey.prediction.Tier3FamilyRequest("Hund"))
            assertEquals(de.froehlichmedia.adaptkey.prediction.Tier3FamilyResult.EMPTY, result)
            // No native call of any kind beyond the load - the interface default answers.
            assertEquals(1, native.calls.size)
        }
    }
    
    @Test
    fun `isAvailable mirrors the engine and close closes it`() {
        val native = FakeNative()
        val engine = engine(native)
        val provider = LlamaTier3Provider(engine, Tier3Decoding.DEFAULT)
        assertFalse(provider.isAvailable)
        engine.loadModel("/data/model.gguf")
        assertTrue(provider.isAvailable)
        provider.close()
        assertFalse(provider.isAvailable)
        assertEquals(1, (native.calls.count { it == "close" }))
    }
    
    @Test
    fun `architectureInfo names the runtime pin`() {
        val native = FakeNative()
        provider(native).use { provider ->
            assertEquals("llama.cpp/v1.1.1 n_ctx=512", provider.architectureInfo)
        }
    }
    
    @Test
    fun `the long-context window is the sentence-aligned cap the prompt builds`() {
        val native = FakeNative().apply {
            syncResult = 48
            nextWordsResult = "Worte"
        }
        provider(native).use { provider ->
            // No sentence boundary inside the window (the filler has no periods), so the cap
            // is the plain trailing 256-char window ending exactly at the word-end lookback.
            val filler = "Wort ".repeat(60)
            val long = filler + "Der Anstrich eines grünen "
            val request = Tier3NextWordRequest(long, "grünen")
            provider.predictNextWord(request, Tier3Decoding.NEXT_WORD)
            val synced = native.calls[1].removePrefix("syncContext:")
            assertTrue(synced.length <= 256)
            assertTrue(long.endsWith(synced + " "))
            assertTrue(synced.endsWith("Der Anstrich eines grünen"))
        }
    }
    
    @Test
    fun `primeSync delegates the built target verbatim and reports the resident count`() {
        val native = FakeNative().apply { syncResult = 42 }
        provider(native).use { provider ->
            assertEquals(42, provider.primeSync("Der Anstrich eines grünen "))
            assertEquals("syncContext:Der Anstrich eines grünen ", native.calls[1])
        }
    }
    
    @Test
    fun `primeSync reports null on a failed sync without a verdict change`() {
        val native = FakeNative().apply { syncResult = -1 }
        provider(native).use { provider ->
            assertEquals(null, provider.primeSync("whatever"))
            assertTrue(provider.isAvailable)
        }
    }
    
    @Test
    fun `primeSync reports null while the engine is unavailable`() {
        val native = FakeNative()
        val engine = engine(native)
        val provider = LlamaTier3Provider(engine, Tier3Decoding.DEFAULT)
        assertEquals(null, provider.primeSync("Der Anstrich "))
        assertEquals(0, native.calls.size)
    }
    
    @Test
    fun `the trailing space is trimmed - the llama tokenizer's word-boundary dynamics`() {
        val native = FakeNative().apply { syncResult = 8; nextWordsResult = " Reißverschlusses ist ein Zeichen" }
        provider(native).use { provider ->
            // With the trailing space: trimmed before the sync (device finding 2).
            val request = Tier3NextWordRequest("Der Anstrich eines grünen ", "grünen")
            provider.predictNextWord(request, Tier3Decoding.NEXT_WORD)
            assertEquals("syncContext:Der Anstrich eines grünen", native.calls[1])
            // Already trimmed: idempotent, passes through unchanged.
            val request2 = Tier3NextWordRequest("Der Anstrich eines grünen", "grünen")
            provider.predictNextWord(request2, Tier3Decoding.NEXT_WORD)
            assertEquals("syncContext:Der Anstrich eines grünen", native.calls[3])
        }
    }
}
