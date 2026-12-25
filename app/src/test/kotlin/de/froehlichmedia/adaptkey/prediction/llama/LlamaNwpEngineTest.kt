// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors

/**
 * JVM tests for the [LlamaNwpEngine] wrapper contracts (the qwen3-model-transfer
 * plan, M1: "JVM-Tests für die Kotlin-Wrapper-Verträge (Fake-JNI)"). The fake native
 * stands in for `adaptkey_llm` - no shared library is ever loaded here.
 */
class LlamaNwpEngineTest {
    
    /** Scriptable stand-in for the native bridge; records every call. */
    private class FakeNative : LlamaNwpEngine.Native {
        
        val calls = mutableListOf<String>()
        val threadIds = LinkedHashSet<Long>()
        val threadIsDaemon = mutableListOf<Boolean>()
        
        var loadResult = true
        var syncResult = 0
        var nextWordsResult = "Worte"
        var top1Result = -1f
        var vocab: Array<String> = arrayOf()
        var throwOnLoad = false
        var scoreResult = floatArrayOf(LlamaNwpEngine.STATUS_OK, -1f, -2f)
        var onScore: () -> Unit = {}
        val cancelled = mutableListOf<Int>()
        var closeCount = 0
        
        private fun record(name: String) {
            calls.add(name)
            threadIds.add(Thread.currentThread().id)
            threadIsDaemon.add(Thread.currentThread().isDaemon)
        }
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean {
            record("loadModel:$path:$nCtx:$nThreads")
            if (throwOnLoad) {
                throw IllegalStateException("native load exploded")
            }
            return loadResult
        }
        
        override fun syncContext(text: String): Int {
            record("syncContext:$text")
            return syncResult
        }
        
        override fun predictNextWords(prefix: String, topK: Int): String {
            record("predictNextWords:$prefix:$topK")
            return nextWordsResult
        }
        
        override fun getLastTop1Probability(): Float {
            record("getLastTop1Probability")
            return top1Result
        }
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
            record("scoreForms:$text:$forms:$request")
            onScore()
            return scoreResult
        }
        
        override fun cancelScoring(request: Int) {
            cancelled.add(request)
        }
        
        override fun getCpuVariant(): String = "armv8.6_1"
        
        override fun getVocabDebug(): Array<String> {
            record("getVocabDebug")
            return vocab
        }
        
        override fun close() {
            record("close")
            closeCount++
        }
    }
    
    private fun engine(native: FakeNative): LlamaNwpEngine {
        return LlamaNwpEngine(native, Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "test-llm").apply { isDaemon = true }
        })
    }
    
    @Test
    fun `starts unavailable and stays unavailable before a load`() {
        val native = FakeNative()
        engine(native).use { engine ->
            assertFalse(engine.isAvailable)
            assertEquals(emptyList<String>(), native.calls)
        }
    }
    
    @Test
    fun `a successful load makes the engine available`() {
        val native = FakeNative()
        engine(native).use { engine ->
            assertTrue(engine.loadModel("/data/model.gguf"))
            assertTrue(engine.isAvailable)
            assertEquals(listOf("loadModel:/data/model.gguf:512:4"), native.calls)
        }
    }
    
    @Test
    fun `a failed load keeps the engine unavailable and short-circuits the queries`() {
        val native = FakeNative().apply { loadResult = false }
        engine(native).use { engine ->
            assertFalse(engine.loadModel("/data/model.gguf"))
            assertFalse(engine.isAvailable)
            // The short-circuit never touches the native side again.
            assertEquals(-1, engine.syncContext("Der Anstrich "))
            assertEquals("", engine.predictNextWords("", 3))
            assertEquals(-1f, engine.getLastTop1Probability())
            assertEquals(0, engine.getVocabDebug().size)
            assertEquals(1, native.calls.size)
        }
    }
    
    @Test
    fun `a throwing load reads as a failed load`() {
        val native = FakeNative().apply { throwOnLoad = true }
        engine(native).use { engine ->
            assertFalse(engine.loadModel("/data/model.gguf"))
            assertFalse(engine.isAvailable)
        }
    }
    
    @Test
    fun `syncContext delegates verbatim and propagates the token count`() {
        val native = FakeNative().apply { syncResult = 42 }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals(42, engine.syncContext("Der Anstrich eines grünen "))
            assertEquals("syncContext:Der Anstrich eines grünen ", native.calls[1])
        }
    }
    
    @Test
    fun `a failed sync does not change availability`() {
        val native = FakeNative().apply { syncResult = -1 }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals(-1, engine.syncContext("whatever"))
            assertTrue(engine.isAvailable)
        }
    }
    
    @Test
    fun `predictNextWords delegates prefix and topK and returns the raw text`() {
        val native = FakeNative().apply { nextWordsResult = "Tors. Das" }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals("Tors. Das", engine.predictNextWords("", 3))
            assertEquals("predictNextWords::3", native.calls[1])
            assertEquals("Tors. Das", engine.predictNextWords("er", 5))
            assertEquals("predictNextWords:er:5", native.calls[2])
        }
    }
    
    @Test
    fun `an empty continuation reads as an empty answer`() {
        val native = FakeNative().apply { nextWordsResult = "" }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals("", engine.predictNextWords("", 3))
        }
    }
    
    @Test
    fun `getLastTop1Probability delegates while available and short-circuits before a load`() {
        val native = FakeNative().apply { top1Result = 0.42f }
        engine(native).use { engine ->
            // Before a load: unavailable, the native side is never touched.
            assertEquals(-1f, engine.getLastTop1Probability())
            engine.loadModel("/data/model.gguf")
            assertEquals(0.42f, engine.getLastTop1Probability())
            assertEquals("getLastTop1Probability", native.calls[1])
        }
    }
    
    @Test
    fun `getLastTop1Probability rides predictNextWords - the confidence belongs to that call`() {
        // The real bridge writes the value during the rollout; the wrapper reads it right
        // after, on the same serialized executor. The fake just scripts the pairing.
        val native = FakeNative().apply { nextWordsResult = "Tors. Das"; top1Result = 0.63f }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals("Tors. Das", engine.predictNextWords("", 3))
            assertEquals(0.63f, engine.getLastTop1Probability())
        }
    }
    
    @Test
    fun `getVocabDebug delegates while available`() {
        val native = FakeNative().apply { vocab = arrayOf("<|endoftext|>", "Ġder") }
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals(2, engine.getVocabDebug().size)
            assertEquals("<|endoftext|>", engine.getVocabDebug()[0])
        }
    }
    
    @Test
    fun `close frees the native and clears availability`() {
        val native = FakeNative()
        val engine = engine(native)
        engine.loadModel("/data/model.gguf")
        engine.close()
        assertFalse(engine.isAvailable)
        assertEquals(1, native.closeCount)
        // Idempotent: a second close is a no-op.
        engine.close()
        assertEquals(1, native.closeCount)
    }
    
    @Test
    fun `calls after close short-circuit without touching the native`() {
        val native = FakeNative()
        val engine = engine(native)
        engine.loadModel("/data/model.gguf")
        engine.close()
        val afterClose = native.calls.size
        assertEquals(-1, engine.syncContext("text"))
        assertEquals("", engine.predictNextWords("", 3))
        assertEquals(-1f, engine.getLastTop1Probability())
        assertEquals(0, engine.getVocabDebug().size)
        assertEquals(false, engine.loadModel("/data/model.gguf"))
        assertEquals(afterClose, native.calls.size)
    }
    
    @Test
    fun `a re-load closes the previous model first - the single slot`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.loadModel("/data/first.gguf")
            engine.loadModel("/data/second.gguf")
            assertEquals(
                listOf("loadModel:/data/first.gguf:512:4", "close", "loadModel:/data/second.gguf:512:4"),
                native.calls
            )
        }
    }
    
    @Test
    fun `all native calls serialize onto one daemon thread`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            engine.syncContext("Der ")
            engine.predictNextWords("", 3)
            engine.getVocabDebug()
            engine.close()
            // Everything rode the ONE single executor thread, and it is a daemon.
            assertEquals(1, native.threadIds.size)
            assertTrue(native.threadIsDaemon.all { it })
        }
    }
    
    @Test
    fun `scoreForms returns one score per form`() {
        val native = FakeNative()
        engine(native).use { engine ->
            assertEquals(FormScores.Unavailable, engine.scoreForms("mit dem", listOf("Kind", "Kindes")))
            engine.loadModel("/data/model.gguf")
            assertEquals(FormScores.Scored(listOf(-1f, -2f)), engine.scoreForms("mit dem", listOf("Kind", "Kindes")))
            assertEquals("scoreForms:mit dem:[Kind, Kindes]:1", native.calls.last())
        }
    }
    
    @Test
    fun `scoreForms tells late, failed and malformed answers apart`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            native.scoreResult = floatArrayOf(LlamaNwpEngine.STATUS_ABORTED)
            assertEquals(FormScores.Late, engine.scoreForms("mit dem", listOf("Kind")))
            native.scoreResult = floatArrayOf(2f)
            assertEquals(FormScores.Failed, engine.scoreForms("mit dem", listOf("Kind")))
            native.scoreResult = floatArrayOf(LlamaNwpEngine.STATUS_OK, -1f)
            assertEquals(FormScores.Failed, engine.scoreForms("mit dem", listOf("Kind", "Kindes")))
            native.onScore = { throw IllegalStateException("native scoring exploded") }
            assertEquals(FormScores.Failed, engine.scoreForms("mit dem", listOf("Kind")))
        }
    }
    
    @Test
    fun `scoreForms never asks the native side without time left`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            assertEquals(FormScores.Late, engine.scoreForms("mit dem", listOf("Kind"), 0))
            assertEquals(1, native.calls.size)
        }
    }
    
    @Test
    fun `cancelScoring withdraws the running comparison but not the next one`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.loadModel("/data/model.gguf")
            native.scoreResult = floatArrayOf(LlamaNwpEngine.STATUS_ABORTED)
            native.onScore = { engine.cancelScoring() }
            assertEquals(FormScores.Cancelled, engine.scoreForms("mit", listOf("Kind")))
            assertEquals(listOf(1), native.cancelled)
            native.scoreResult = floatArrayOf(LlamaNwpEngine.STATUS_OK, -1f)
            native.onScore = {}
            assertEquals(FormScores.Scored(listOf(-1f)), engine.scoreForms("mit dem", listOf("Kind")))
        }
    }
    
    @Test
    fun `cpuVariant is known even without a model, but not after close`() {
        val engine = engine(FakeNative())
        assertEquals("armv8.6_1", engine.cpuVariant())
        engine.close()
        assertEquals("", engine.cpuVariant())
    }
    
    @Test
    fun `unload frees the model and a later load brings it back`() {
        val native = FakeNative()
        engine(native).use { engine ->
            engine.unload()
            assertEquals(0, native.closeCount)
            engine.loadModel("/data/model.gguf")
            engine.unload()
            assertFalse(engine.isAvailable)
            assertEquals(1, native.closeCount)
            assertEquals(FormScores.Unavailable, engine.scoreForms("mit dem", listOf("Kind")))
            assertTrue(engine.loadModel("/data/model.gguf"))
        }
        assertEquals(2, native.closeCount)
    }
    
    @Test
    fun `the default executor thread is a daemon`() {
        val native = FakeNative()
        val engine = LlamaNwpEngine.create(native)
        try {
            engine.loadModel("/data/model.gguf")
            assertTrue(native.threadIsDaemon[0])
        } finally {
            engine.close()
        }
    }
}
