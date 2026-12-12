// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * JVM tests for the tier-3 KV-cache prime's scheduling policy (the qwen3-model-transfer plan,
 * M3): the prime IS native inference, so it answers to the request dispatch's own gate set plus
 * the D-650 absolute - every gate alone suppresses the schedule, the clean state arms it.
 */
class Tier3CacheSyncPolicyTest {
    
    @Test
    fun `the clean state schedules the prime`() {
        assertTrue(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = true,
                isPasswordField = false,
                generationSuspended = false,
                llmDisabled = false,
                powerSaveMode = false
            )
        )
    }
    
    @Test
    fun `no provider means nothing to prime`() {
        assertFalse(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = false,
                isPasswordField = false,
                generationSuspended = false,
                llmDisabled = false,
                powerSaveMode = false
            )
        )
    }
    
    @Test
    fun `D-650 a password field never primes - nothing from it is ever processed`() {
        assertFalse(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = true,
                isPasswordField = true,
                generationSuspended = false,
                llmDisabled = false,
                powerSaveMode = false
            )
        )
    }
    
    @Test
    fun `a suspended crash guard parks the prime too`() {
        assertFalse(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = true,
                isPasswordField = false,
                generationSuspended = true,
                llmDisabled = false,
                powerSaveMode = false
            )
        )
    }
    
    @Test
    fun `C-06 DISABLED makes the prime pure waste`() {
        assertFalse(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = true,
                isPasswordField = false,
                generationSuspended = false,
                llmDisabled = true,
                powerSaveMode = false
            )
        )
    }
    
    @Test
    fun `the battery-saver pause gates the prime like the dispatches`() {
        assertFalse(
            Tier3CacheSyncPolicy.shouldSchedule(
                hasProvider = true,
                isPasswordField = false,
                generationSuspended = false,
                llmDisabled = false,
                powerSaveMode = true
            )
        )
    }
    
    @Test
    fun `the debounce is the plan's 180 ms`() {
        assertEquals(180L, Tier3CacheSyncPolicy.DEBOUNCE_MS)
    }
}
