// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import org.junit.jupiter.api.Assertions.assertArrayEquals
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
}