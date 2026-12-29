// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.sqrt

/**
 * Unit tests for the pure D-68 pattern-based touch-zone seeding.
 */
class PatternSeedTest {
    
    // A tiny 3-key row spanning the full keyboard width: left, centre, right.
    private fun row(): List<OffsetModel.Candidate> {
        return listOf(
            OffsetModel.Candidate("c:l", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f),
            OffsetModel.Candidate("c:m", centerX = 60f, centerY = 0f, halfWidth = 20f, halfHeight = 20f),
            OffsetModel.Candidate("c:r", centerX = 100f, centerY = 0f, halfWidth = 20f, halfHeight = 20f)
        )
    }
    
    private fun stdDevX(stat: OffsetModel.Stat?): Double {
        return sqrt(stat!!.m2Dx / (stat.count - 1))
    }
    
    @Test
    fun `unknown pattern seeds nothing`() {
        assertTrue(PatternSeed.seed(TypingPattern.UNKNOWN, row()).isEmpty())
    }
    
    @Test
    fun `empty geometry seeds nothing`() {
        assertTrue(PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, emptyList()).isEmpty())
    }
    
    @Test
    fun `left index finger is tight near home and widens toward the far side`() {
        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        
        val near = stdDevX(seed["c:l"])
        val far = stdDevX(seed["c:r"])
        assertTrue(far > near, "the far key ($far) must be wider than the home key ($near)")
    }
    
    @Test
    fun `right index finger mirrors the left`() {
        val left = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        val right = PatternSeed.seed(TypingPattern.RIGHT_INDEX_FINGER, row())
        
        assertEquals(stdDevX(left["c:l"]), stdDevX(right["c:r"]), 1e-9)
        assertEquals(stdDevX(left["c:r"]), stdDevX(right["c:l"]), 1e-9)
    }
    
    @Test
    fun `a thumb is less precise than an index finger even at home`() {
        val index = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        val thumb = PatternSeed.seed(TypingPattern.LEFT_THUMB, row())
        
        assertTrue(stdDevX(thumb["c:l"]) > stdDevX(index["c:l"]))
    }
    
    @Test
    fun `D-235 a deliberately widened key gets the same absolute spread as an ordinary key, not a proportionally larger one`() {
        // Most keys share the same half-width; a deliberately widened key (e.g. L-02's period key) exists
        // specifically to reduce mistaps - scaling its seeded tolerance by its own (larger) half-width would
        // hand it an even bigger absolute zone for free, cancelling out the reason it was widened. Using
        // TWO_THUMBS (flat, no reach dependency) isolates the width effect cleanly.
        val ordinary = OffsetModel.Candidate("c:a", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f)
        val widened = OffsetModel.Candidate("c:period", centerX = 60f, centerY = 0f, halfWidth = 28f, halfHeight = 20f)
        val other = OffsetModel.Candidate("c:c", centerX = 100f, centerY = 0f, halfWidth = 20f, halfHeight = 20f)
        
        val seed = PatternSeed.seed(TypingPattern.TWO_THUMBS, listOf(ordinary, widened, other))
        
        assertEquals(stdDevX(seed["c:a"]), stdDevX(seed["c:period"]), 1e-9)
    }
    
    @Test
    fun `a thumb struggles more with the top row than the bottom row`() {
        val topRow = listOf(OffsetModel.Candidate("c:t", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f))
        val bottomRow = listOf(OffsetModel.Candidate("c:b", centerX = 20f, centerY = 100f, halfWidth = 20f, halfHeight = 20f))
        val geometry = topRow + bottomRow
        
        val seed = PatternSeed.seed(TypingPattern.LEFT_THUMB, geometry)
        
        val topStd = sqrt(seed["c:t"]!!.m2Dy / (seed["c:t"]!!.count - 1))
        val bottomStd = sqrt(seed["c:b"]!!.m2Dy / (seed["c:b"]!!.count - 1))
        assertTrue(topStd > bottomStd, "the top-row key ($topStd) must be wider than the bottom-row key ($bottomStd)")
    }
    
    @Test
    fun `an index finger's vertical spread does not depend on the row`() {
        val topRow = listOf(OffsetModel.Candidate("c:t", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f))
        val bottomRow = listOf(OffsetModel.Candidate("c:b", centerX = 20f, centerY = 100f, halfWidth = 20f, halfHeight = 20f))
        val geometry = topRow + bottomRow
        
        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, geometry)
        
        assertEquals(seed["c:t"]!!.m2Dy, seed["c:b"]!!.m2Dy, 1e-9)
    }
    
    @Test
    fun `two thumbs has no positional skew`() {
        val seed = PatternSeed.seed(TypingPattern.TWO_THUMBS, row())
        
        val near = stdDevX(seed["c:l"])
        val far = stdDevX(seed["c:r"])
        val middle = stdDevX(seed["c:m"])
        assertEquals(near, far, 1e-9)
        assertEquals(near, middle, 1e-9)
    }
    
    @Test
    fun `two thumbs has no directional bias either`() {
        for (stat in PatternSeed.seed(TypingPattern.TWO_THUMBS, row()).values) {
            assertEquals(0.0, stat.meanDx, 1e-9)
            assertEquals(0.0, stat.meanDy, 1e-9)
        }
    }
    
    @Test
    fun `D-71 a left index finger's expected strike point is undershot towards home the farther it reaches`() {
        // homeX lands exactly on "c:l" (keyboardWidth 120 * INDEX_HOME_FRACTION 1/6 = 20), so it gets no
        // directional bias at all; "c:m" and "c:r" are both to the right of home and must shift back left
        // (negative meanDx) towards it, more so the farther they are.
        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        
        assertEquals(0.0, seed["c:l"]!!.meanDx, 1e-9)
        assertTrue(seed["c:m"]!!.meanDx < 0.0, "\"c:m\" must be shifted towards home (negative)")
        assertTrue(seed["c:r"]!!.meanDx < 0.0, "\"c:r\" must be shifted towards home (negative)")
        assertTrue(
            seed["c:r"]!!.meanDx < seed["c:m"]!!.meanDx,
            "the farther key (\"c:r\") must be shifted more than the nearer one (\"c:m\")"
        )
    }
    
    @Test
    fun `D-71 the right index finger's directional bias mirrors the left`() {
        val left = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        val right = PatternSeed.seed(TypingPattern.RIGHT_INDEX_FINGER, row())
        
        // Home mirrors from "c:l" to "c:r"; the far key's shift keeps the same magnitude but flips sign,
        // since it now points back towards the opposite (right-hand) home side.
        assertEquals(0.0, right["c:r"]!!.meanDx, 1e-9)
        assertEquals(-left["c:l"]!!.meanDx, right["c:r"]!!.meanDx, 1e-9)
        assertEquals(-left["c:r"]!!.meanDx, right["c:l"]!!.meanDx, 1e-9)
    }
    
    @Test
    fun `D-71 a thumb reaching for the top row is also undershot downward, towards the home row`() {
        val topRow = listOf(OffsetModel.Candidate("c:t", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f))
        val bottomRow = listOf(OffsetModel.Candidate("c:b", centerX = 20f, centerY = 100f, halfWidth = 20f, halfHeight = 20f))
        val geometry = topRow + bottomRow
        
        val seed = PatternSeed.seed(TypingPattern.LEFT_THUMB, geometry)
        
        assertTrue(seed["c:t"]!!.meanDy > 0.0, "the top-row key must be shifted downward (positive), towards the home row")
        assertEquals(0.0, seed["c:b"]!!.meanDy, 1e-9)
    }
    
    @Test
    fun `D-71 an index finger gets no vertical directional bias`() {
        val topRow = listOf(OffsetModel.Candidate("c:t", centerX = 20f, centerY = 0f, halfWidth = 20f, halfHeight = 20f))
        val bottomRow = listOf(OffsetModel.Candidate("c:b", centerX = 20f, centerY = 100f, halfWidth = 20f, halfHeight = 20f))
        val geometry = topRow + bottomRow
        
        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, geometry)
        
        assertEquals(0.0, seed["c:t"]!!.meanDy, 1e-9)
        assertEquals(0.0, seed["c:b"]!!.meanDy, 1e-9)
    }
    
    @Test
    fun `the seed count exceeds the model's warmup threshold`() {
        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, row())
        
        assertTrue(seed.values.first().count > OffsetModel.DEFAULT_WARMUP_SAMPLES)
    }

    // D-656: the letters surface's Backspace and Enter join the seeded set; the reference statistics
    // (keyboard width, row span, median half-width) stay computed over the CHAR subset, so the
    // extension is provably inert for every existing key.
    private fun charRowPlusActionKeys(): Pair<List<OffsetModel.Candidate>, List<OffsetModel.Candidate>> {
        val shift = OffsetModel.Candidate("SHIFT", centerX = 0f, centerY = 0f, halfWidth = 22f, halfHeight = 20f)
        val delete = OffsetModel.Candidate("DELETE", centerX = 100f, centerY = 0f, halfWidth = 30f, halfHeight = 20f)
        val symbol = OffsetModel.Candidate("SYMBOL", centerX = 0f, centerY = 100f, halfWidth = 26f, halfHeight = 20f)
        val emoji = OffsetModel.Candidate("EMOJI", centerX = 30f, centerY = 100f, halfWidth = 20f, halfHeight = 20f)
        val enter = OffsetModel.Candidate("ENTER", centerX = 100f, centerY = 100f, halfWidth = 26f, halfHeight = 20f)
        val extended = row() + listOf(shift, delete, symbol, emoji, enter)
        return extended to row()
    }

    @Test
    fun `D-656 extending the seeded set with the action keys keeps every char key's seed byte-identical`() {
        val (extended, reference) = charRowPlusActionKeys()

        val charSeed = PatternSeed.seed(TypingPattern.RIGHT_THUMB, reference)
        val extendedSeed = PatternSeed.seed(TypingPattern.RIGHT_THUMB, extended, reference)

        for ((id, stat) in charSeed) {
            assertEquals(stat, extendedSeed[id], "the seed of \"$id\" must not move when the action keys join")
        }
    }

    @Test
    fun `D-656 the function keys are seeded like any other key of their row`() {
        val (extended, reference) = charRowPlusActionKeys()

        val seed = PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, extended, reference)

        // Present and seed-sized (SEED_COUNT 25, clearing the warmup threshold on their own).
        for (id in listOf("SHIFT", "DELETE", "SYMBOL", "EMOJI", "ENTER")) {
            assertEquals(25L, seed[id]?.count, "the function key \"$id\" must carry a seed")
        }
        // The row-end action keys are far-reach keys for a left-hand pattern: the reach model widens
        // them exactly like the far letter key and biases their strike point back towards home.
        assertTrue(
            stdDevX(seed["DELETE"]) > stdDevX(seed["c:l"]),
            "the far action key (${stdDevX(seed["DELETE"])}) must widen with reach like the far letter (${stdDevX(seed["c:l"])})"
        )
        assertTrue(seed["DELETE"]!!.meanDx < 0.0, "the far action key's strike point must undershoot towards home")
        assertTrue(seed["ENTER"]!!.meanDx < 0.0, "Enter's far strike point must undershoot towards home too")
        // Two thumbs stays flat and unbiased on the function keys, same as on the letters.
        val thumbs = PatternSeed.seed(TypingPattern.TWO_THUMBS, extended, reference)
        assertEquals(0.0, thumbs["DELETE"]!!.meanDx, 1e-9)
        assertEquals(0.0, thumbs["ENTER"]!!.meanDy, 1e-9)
        assertEquals(0.0, thumbs["SYMBOL"]!!.meanDx, 1e-9)
    }

    @Test
    fun `D-656 an empty reference geometry seeds nothing even with a non-empty extended geometry`() {
        val (extended, _) = charRowPlusActionKeys()

        assertTrue(PatternSeed.seed(TypingPattern.TWO_THUMBS, extended, emptyList()).isEmpty())
    }

    @Test
    fun `D-702 the apostrophe key is narrow and not shifted, whatever the pattern`() {
        val apostrophe = OffsetModel.Candidate("c:'", centerX = 140f, centerY = 0f, halfWidth = 20f, halfHeight = 20f)

        for (pattern in TypingPattern.entries.filter { it != TypingPattern.UNKNOWN }) {
            val seed = PatternSeed.seed(pattern, row() + apostrophe)["c:'"]
            assertEquals(0.35 * 20, stdDevX(seed), 1e-9, pattern.name)
            assertEquals(0.0, seed!!.meanDx, 1e-9, pattern.name)
            assertEquals(0.0, seed.meanDy, 1e-9, pattern.name)
        }
    }
}
