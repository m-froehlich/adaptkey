// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins the `position_ids` semantics the device's RotaryEmbedding node reads (D-641 finding 6: the
 * q4f16 export requires an explicit `position_ids` input - its absence was the "Missing Input:
 * position_ids" OrtException that silenced every generation). Absolute positions across the whole
 * sequence, aligned with `input_ids`' own sequence length: the first step covers the full prompt,
 * a decode step names the single new token's absolute position.
 */
class OnnxCausalLmSessionTest {
    
    @Test
    fun `the first step positions the whole prompt from zero`() {
        assertArrayEquals(longArrayOf(0, 1, 2, 3, 4), OnnxCausalLmSession.positionIds(pastLength = 0, seqLen = 5))
    }
    
    @Test
    fun `a decode step positions the new token at its absolute place`() {
        // Prompt of 7 tokens; this is the second generated token (past = 7 + 1 = 8, seqLen = 1).
        assertArrayEquals(longArrayOf(8), OnnxCausalLmSession.positionIds(pastLength = 8, seqLen = 1))
    }
    
    // D-641 finding 7 pins: the argmax is dtype-aware. The device's q4f16 export outputs FLOAT32
    // logits - reading them as fp16 shorts doubled the apparent vocabulary and produced out-of-range
    // token ids (idx=89320 against a 49152 vocabulary at embed_tokens/Gather). Both dtype paths must
    // argmax the last position over the true vocabulary.
    
    @Test
    fun `float32 logits argmax reads the last position with plain floats`() {
        val buffer = java.nio.ByteBuffer.allocate(6 * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        // Two positions of three values each; the LAST position holds the max at index 1.
        buffer.putFloat(1f).putFloat(0f).putFloat(2f)
        buffer.putFloat(0f).putFloat(9.25f).putFloat(1f)
        buffer.flip()
        assertEquals(1, OnnxCausalLmSession.argmax(buffer, seqLen = 2, halfPrecision = false))
    }
    
    @Test
    fun `float16 logits argmax reads fp16 halves`() {
        val buffer = java.nio.ByteBuffer.allocate(3 * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        // fp16 bit patterns: 0x3C00 = 1.0, 0x4200 = 3.0, 0x4000 = 2.0 - the max at index 1.
        buffer.putShort(0x3C00).putShort(0x4200).putShort(0x4000)
        buffer.flip()
        assertEquals(1, OnnxCausalLmSession.argmax(buffer, seqLen = 1, halfPrecision = true))
    }
}