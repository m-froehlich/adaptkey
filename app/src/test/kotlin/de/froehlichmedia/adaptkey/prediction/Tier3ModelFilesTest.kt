// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Unit tests for the tier-3 model-file presence detection.
 */
class Tier3ModelFilesTest {
    
    @Test
    fun `a non-directory is incomplete`(@TempDir dir: File) {
        assertFalse(Tier3ModelFiles.isComplete(File(dir, "does-not-exist")))
    }
    
    @Test
    fun `an empty directory is incomplete`(@TempDir dir: File) {
        assertFalse(Tier3ModelFiles.isComplete(dir))
    }
    
    @Test
    fun `a directory holding the model graph is complete`(@TempDir dir: File) {
        File(dir, Tier3ModelFiles.MODEL_FILE).writeText("x")
        assertTrue(Tier3ModelFiles.isComplete(dir))
    }
    
    @Test
    fun `the GGUF magic decides the import - qwen3-model-transfer M4`() {
        assertTrue(Tier3ModelFiles.isGguf("GGUF".toByteArray()))
        assertTrue(Tier3ModelFiles.isGguf("GGUFxxxx".toByteArray().copyOf(4)))
        assertFalse(Tier3ModelFiles.isGguf("PK\u0003\u0004".toByteArray()))  // a zip, not a GGUF
        assertFalse(Tier3ModelFiles.isGguf("ONNX".toByteArray()))
        assertFalse(Tier3ModelFiles.isGguf("GG".toByteArray()))  // truncated header
        assertFalse(Tier3ModelFiles.isGguf(ByteArray(0)))
    }
    
    @Test
    fun `the size sanity floor rejects garbage and passes every real model`() {
        assertFalse(Tier3ModelFiles.passesSizeSanity(0))
        assertFalse(Tier3ModelFiles.passesSizeSanity(1024L))  // a text file renamed
        assertFalse(Tier3ModelFiles.passesSizeSanity(Tier3ModelFiles.SIZE_SANITY_FLOOR_BYTES - 1))
        assertTrue(Tier3ModelFiles.passesSizeSanity(Tier3ModelFiles.SIZE_SANITY_FLOOR_BYTES))
        // The pinned expectation (and the sibling quants' range) all sit far above the floor.
        assertTrue(Tier3ModelFiles.passesSizeSanity(Tier3ModelFiles.EXPECTED_Q4_K_M_BYTES))
    }
    
    @Test
    fun `the pinned expectation is the plan's exact byte count`() {
        assertEquals(396704960L, Tier3ModelFiles.EXPECTED_Q4_K_M_BYTES)
    }
    
    @Test
    fun `the legacy ONNX slot file is detectable beside an absent GGUF`(@TempDir dir: File) {
        assertFalse(Tier3ModelFiles.isLegacyModelPresent(dir))
        File(dir, Tier3ModelFiles.LEGACY_MODEL_FILE).writeText("x")
        assertFalse(Tier3ModelFiles.isComplete(dir))
        assertTrue(Tier3ModelFiles.isLegacyModelPresent(dir))
    }
}
