// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-694: when the model is in memory, and when a phone counts as too slow. */
class LlmSessionTest {
    
    private class FakeNative : LlamaNwpEngine.Native {
        
        var loads = 0
        var closes = 0
        var late = false
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean {
            loads++
            return true
        }
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
            return if (late) floatArrayOf(LlamaNwpEngine.STATUS_ABORTED) else floatArrayOf(LlamaNwpEngine.STATUS_OK, -1f)
        }
        
        override fun cancelScoring(request: Int) = Unit
        
        override fun getCpuVariant(): String = "armv8.6_1"
        
        override fun close() {
            closes++
        }
    }
    
    private val native = FakeNative()
    private val engine = LlamaNwpEngine.create(native)
    private var model: String? = "/data/model.gguf"
    private var time = 0L
    private val session = LlmSession(engine, { model }, { time })
    private val forms = listOf("Kind")
    
    @AfterEach
    fun closeEngine() {
        engine.close()
    }
    
    @Test
    fun `asking never loads the model, warming up loads it once`() {
        assertEquals(FormScores.Unavailable, session.score("mit dem", forms))
        assertEquals(0, native.loads)
        assertTrue(session.warmUp())
        assertTrue(session.warmUp())
        assertEquals(1, native.loads)
        assertEquals(FormScores.Scored(listOf(-1f)), session.score("mit dem", forms))
    }
    
    @Test
    fun `without an installed model nothing is loaded`() {
        model = null
        assertFalse(session.warmUp())
        assertEquals(0, native.loads)
        model = "/data/model.gguf"
        assertTrue(session.warmUp())
    }
    
    @Test
    fun `the model leaves the memory after a pause and comes back with the next typing`() {
        session.warmUp()
        time = LlmSession.IDLE_MS - 1
        assertFalse(session.releaseIfIdle())
        session.score("mit dem", forms)
        time += LlmSession.IDLE_MS - 1
        assertFalse(session.releaseIfIdle())
        time++
        assertTrue(session.releaseIfIdle())
        assertEquals(1, native.closes)
        assertTrue(session.warmUp())
        assertEquals(2, native.loads)
    }
    
    @Test
    fun `release frees the model at once`() {
        session.warmUp()
        session.release()
        assertEquals(1, native.closes)
        assertEquals(FormScores.Unavailable, session.score("mit dem", forms))
    }
    
    @Test
    fun `a phone that is late again and again gets no further questions`() {
        session.warmUp()
        native.late = true
        // The first answer after loading does not count.
        repeat(LlmSession.LATE_LIMIT) { assertEquals(FormScores.Late, session.score("mit dem", forms)) }
        assertFalse(session.isPaused)
        assertEquals(FormScores.Late, session.score("mit dem", forms))
        assertTrue(session.isPaused)
        assertEquals(1, native.closes)
        assertEquals(FormScores.Unavailable, session.score("mit dem", forms))
        assertFalse(session.warmUp())
        assertEquals(1, native.loads)
    }
    
    @Test
    fun `optional questions that are late again and again stop alone`() {
        session.warmUp()
        session.score("mit dem", forms)
        native.late = true
        repeat(LlmSession.LATE_LIMIT) { assertEquals(FormScores.Late, session.score("s kniha", forms, isOptional = true)) }
        native.late = false
        assertEquals(FormScores.Unavailable, session.score("s kniha", forms, isOptional = true))
        assertFalse(session.isPaused)
        assertEquals(FormScores.Scored(listOf(-1f)), session.score("mit dem", forms))
    }
    
    @Test
    fun `an answer in time resets the count`() {
        session.warmUp()
        repeat(3) {
            native.late = true
            repeat(LlmSession.LATE_LIMIT - 1) { session.score("mit dem", forms) }
            native.late = false
            session.score("mit dem", forms)
        }
        assertFalse(session.isPaused)
    }
}
