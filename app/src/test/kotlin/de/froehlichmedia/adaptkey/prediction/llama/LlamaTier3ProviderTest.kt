// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import de.froehlichmedia.adaptkey.prediction.Tier3Decoding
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
 * continuation flows through the existing model-agnostic parser (the refine completes the
 * token), a failed sync yields the empty result without ever touching the rollout, and the
 * family task stays inert (the plan's §3.8 V1 call). The D-654 M2 word-end drop removed the
 * next-word task (and with it the provider-level next-word pins); the window/guard contracts
 * it carried stay pinned at the pure level in [Tier3NextWordPromptTest]. No shared library is
 * loaded here.
 */
class LlamaTier3ProviderTest {
    
    /** Scriptable stand-in for the native bridge (same shape as LlamaNwpEngineTest's fake). */
    private class FakeNative : LlamaNwpEngine.Native {
        
        val calls = mutableListOf<String>()
        var loadResult = true
        var syncResult = 0
        var nextWordsResult = ""
        var top1Result = -1f
        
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
        
        override fun getLastTop1Probability(): Float {
            calls.add("getLastTop1Probability")
            return top1Result
        }
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray = floatArrayOf()
        
        override fun cancelScoring(request: Int) = Unit
        
        override fun getCpuVariant(): String = "armv8.6_1"
        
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
}
