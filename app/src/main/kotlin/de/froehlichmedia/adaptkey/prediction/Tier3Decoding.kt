// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * Pure, validated decoding parameters for a tier-3 generation (§9).
 *
 * These bound how much work the mini-LLM does per activation: a keyboard only needs a few tokens of
 * continuation, so the defaults are deliberately tiny (latency + battery). Kept Android-free so the
 * limits and their validation are unit-testable; the ONNX backend reads them when it runs a generation.
 *
 * @property maxNewTokens the maximum number of tokens to generate per activation (1..64)
 * @property numCandidates the maximum number of candidate words to surface (1..[MAX_CANDIDATES])
 */
data class Tier3Decoding(
    val maxNewTokens: Int = 8,
    val numCandidates: Int = 3
) {
    
    init {
        require(maxNewTokens in 1..MAX_NEW_TOKENS) { "maxNewTokens out of range: $maxNewTokens" }
        require(numCandidates in 1..MAX_CANDIDATES) { "numCandidates out of range: $numCandidates" }
    }
    
    companion object {
        
        /** Hard upper bound on generated tokens (a keyboard never needs more than a short continuation). */
        const val MAX_NEW_TOKENS = 64
        
        /** Hard upper bound on surfaced candidates. */
        const val MAX_CANDIDATES = 10
        
        /** The default decoding parameters (the composing-refine task). */
        val DEFAULT = Tier3Decoding()
        
        /**
         * D-641 M1: the next-word task's own budget - the ROLLOUT decode budget (the worst-case
         * cap) and the ALTERNATIVES count (the Qwen3 device round 7 latency call): the
         * alternatives rollout spends one start decode per candidate, so the count IS the
         * variable latency - 10 candidates measured 643-883 ms per answer; 4 lands the chips in
         * the ~400-550 ms band (the fast-typist visibility trade the user settled after the
         * round-6 verdict "I doubt it is fast enough"; the two-digit floor stays the seed
         * decode, and the tier-1 window fills the rest of the bar).
         */
        val NEXT_WORD = Tier3Decoding(maxNewTokens = 12, numCandidates = 4)
    }
}
