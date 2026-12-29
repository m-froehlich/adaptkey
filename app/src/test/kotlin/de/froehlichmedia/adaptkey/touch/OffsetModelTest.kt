// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the personal offset model (T-03).
 */
class OffsetModelTest {
    
    private fun candidate(id: String, centerX: Float, centerY: Float): OffsetModel.Candidate {
        return OffsetModel.Candidate(id, centerX, centerY, halfWidth = 50f, halfHeight = 50f)
    }
    
    @Test
    fun `D-649 the first sample no longer sets the mean exactly - the seed anchor dilutes it`() {
        // The old W=0 flash (weight/weightSum == 1 for a key's very first sample) is gone: D-649's
        // anchor mass inflates every step's denominator, so even the first tap moves the mean by only
        // w/(w + SEED_ANCHOR_MASS) of its deviation. Single-sample EXACTNESS elsewhere in this file is
        // now built via restore() (cappedMeanOffset, spreadFor, the cap-resolve tests) instead of record().
        val model = OffsetModel()
        model.record("c:k", centerX = 10f, centerY = 10f, x = 12f, y = 14f)

        val stat = model.statFor("c:k")
        assertEquals(1L, stat?.count)
        val meanDx = stat?.meanDx ?: Double.NaN
        val meanDy = stat?.meanDy ?: Double.NaN
        // Diluted hard toward the neutral (unseeded) prior - the deviation (2, 4) survives only as a
        // small fraction of itself, and the seed-near tap's own return spring pulls it further toward 0.
        assertTrue(meanDx > 0.0 && meanDx < 0.2, "the first sample must be diluted, not landed: $meanDx")
        assertTrue(meanDy > 0.0 && meanDy < 0.4, "the first sample must be diluted, not landed: $meanDy")
    }
    
    @Test
    fun `D-159 a wildly off second sample is downweighted - the mean moves less than a naive average would`() {
        val model = OffsetModel()
        model.record("c:k", centerX = 10f, centerY = 10f, x = 12f, y = 14f) // dx=2, anchor-diluted
        model.record("c:k", centerX = 10f, centerY = 10f, x = 500f, y = 10f) // dx=490, a wild outlier

        val meanDx = model.statFor("c:k")?.meanDx ?: Double.NaN
        val naiveAverage = (2.0 + 490.0) / 2.0
        assertTrue(meanDx < naiveAverage, "the outlier must be discounted, not averaged in at full weight: $meanDx")
        // D-649: the anchor keeps the whole learning channel slow - the mean still moves somewhat
        // towards the new sample, just a fraction of what the unanchored model moved.
        assertTrue(meanDx > 1.0, "the mean must still move somewhat towards the new sample, just less: $meanDx")
    }
    
    @Test
    fun `D-649 a sustained identical run still lands the mean at the deviation - the anchor only dilutes`() {
        // D-159's own property is untouched: every sample after the first matches the already-
        // established direction (never floored against itself), so the run converges. D-649's anchor
        // makes it an ASYMPTOTE now (n/(n+SEED_ANCHOR_MASS) -> 1) instead of a landing: a long enough
        // run still gets arbitrarily close to the deviation it repeats.
        val model = OffsetModel()
        repeat(400) { model.record("c:k", centerX = 0f, centerY = 0f, x = 30f, y = 0f) }

        val meanDx = model.statFor("c:k")?.meanDx ?: Double.NaN
        assertTrue(meanDx > 25.0, "a long enough identical run must still land near the deviation: $meanDx")
    }
    
    @Test
    fun `D-159 a sustained run of similarly off-centre samples still pulls the mean there over time`() {
        val model = OffsetModel()
        model.record("c:k", centerX = 0f, centerY = 0f, x = 5f, y = 0f) // establishes a small initial mean
        repeat(600) { model.record("c:k", centerX = 0f, centerY = 0f, x = 200f, y = 0f) }

        // Even heavily discounted (the MIN_SAMPLE_WEIGHT floor) and anchor-diluted (D-649), a long
        // enough consistent run must still dominate a single earlier one - persistent drift is still
        // learnable, just more gradually than before the anchor existed.
        val meanDx = model.statFor("c:k")?.meanDx ?: Double.NaN
        assertTrue(meanDx > 100.0, "a long enough consistent run must still move the mean close to it: $meanDx")
    }
    
    @Test
    fun `unrecord reverses a single record call back to an untrained key`() {
        val model = OffsetModel()
        val weight = model.record("c:k", centerX = 10f, centerY = 10f, x = 12f, y = 14f)
        model.unrecord("c:k", centerX = 10f, centerY = 10f, x = 12f, y = 14f, weight = weight)
        
        assertNull(model.statFor("c:k"))
    }
    
    @Test
    fun `D-474 unrecord of a never-recorded tap leaves the statistics untouched`() {
        val model = OffsetModel()
        model.record("c:k", 10f, 10f, 12f, 14f)
        model.record("c:k", 10f, 10f, 16f, 18f)
        val before = model.statFor("c:k")!!
        
        model.unrecord("c:k", 10f, 10f, 9f, 20f, weight = OffsetModel.NOT_RECORDED_WEIGHT)
        
        assertEquals(before, model.statFor("c:k"))
    }
    
    @Test
    fun `D-474 unrecord of a never-recorded tap does not drop a key holding a single real sample`() {
        val model = OffsetModel()
        model.record("c:k", 10f, 10f, 12f, 14f)
        val before = model.statFor("c:k")!!
        
        model.unrecord("c:k", 10f, 10f, 12f, 14f, weight = OffsetModel.NOT_RECORDED_WEIGHT)
        
        assertEquals(before, model.statFor("c:k"))
    }
    
    @Test
    fun `unrecord restores the exact prior mean and variance among several samples`() {
        val model = OffsetModel()
        // All three deviations sit well outside D-649's seed gate (0.25 x the 50px default half-size,
        // i.e. more than 12.5px from the neutral seed point), so no spring step fires during any
        // record() and the anchor-aware Welford inverse stays exactly invertible.
        model.record("c:k", 10f, 10f, 40f, 50f)
        model.record("c:k", 10f, 10f, 70f, 90f)
        val before = model.statFor("c:k")!!

        val weight3 = model.record("c:k", 10f, 10f, -5f, 110f)
        model.unrecord("c:k", 10f, 10f, -5f, 110f, weight = weight3)
        val after = model.statFor("c:k")!!

        assertEquals(before.count, after.count)
        assertEquals(before.weightSum, after.weightSum, 1e-9)
        assertEquals(before.meanDx, after.meanDx, 1e-9)
        assertEquals(before.meanDy, after.meanDy, 1e-9)
        assertEquals(before.m2Dx, after.m2Dx, 1e-9)
        assertEquals(before.m2Dy, after.m2Dy, 1e-9)
    }

    @Test
    fun `D-649 unrecord of a seed-near tap leaves the documented spring residue`() {
        // The spring step a record() applies after its Welford fold is path-dependent and deliberately
        // NOT reversed by unrecord (see applySeedSpring's doc): the statistics come back NEAR the prior
        // state - the Welford half is inverted exactly against the anchor-aware denominator - but the
        // single spring pull toward the seed stays in. Pinned so the residue is a known, bounded
        // contract rather than an accident.
        val model = OffsetModel()
        model.record("c:k", 10f, 10f, 40f, 50f) // outside the gate: no spring, pure anchor-diluted fold
        val before = model.statFor("c:k")!!

        val weight2 = model.record("c:k", 10f, 10f, 11f, 11f) // dead centre: full-centrality spring pull
        model.unrecord("c:k", 10f, 10f, 11f, 11f, weight = weight2)
        val after = model.statFor("c:k")!!

        assertEquals(before.count, after.count)
        assertEquals(before.weightSum, after.weightSum, 1e-9)
        val residue = kotlin.math.abs(after.meanDx - before.meanDx)
        assertTrue(residue > 1e-9, "the spring residue must be present, not silently undone: $residue")
        assertTrue(residue < 1.0, "the residue must stay within one spring step's size: $residue")
    }
    
    @Test
    fun `unrecord on an untrained key is a harmless no-op`() {
        val model = OffsetModel()
        model.unrecord("c:x", 0f, 0f, 1f, 1f, weight = 1.0)
        
        assertNull(model.statFor("c:x"))
    }
    
    @Test
    fun `unrecord also reverses the contact-area mean`() {
        val model = OffsetModel()
        model.record("c:k", 0f, 0f, 1f, 1f, size = 0.2f)
        // Same (dx, dy) as the first sample, so weight is exactly 1.0 (see the "repeated identical
        // deviations" test above) - kept exact deliberately, this test is about the contact-area mean.
        val weight2 = model.record("c:k", 0f, 0f, 1f, 1f, size = 0.4f)
        model.unrecord("c:k", 0f, 0f, 1f, 1f, weight = weight2, size = 0.4f)
        
        // Float->Double promotion of the size argument loses precision below 1e-6, same established
        // tolerance as the existing contact-area tests just below (see this project's own documented gotcha).
        assertEquals(0.2, model.meanContactArea("c:k") ?: Double.NaN, 1e-6)
        assertEquals(1L, model.statFor("c:k")?.count)
        assertEquals(1L, model.statFor("c:k")?.sizeCount)
    }
    
    @Test
    fun `record accumulates mean contact area only for sized taps`() {
        val model = OffsetModel()
        model.record("c:k", 0f, 0f, 1f, 1f, size = 0.2f)
        model.record("c:k", 0f, 0f, 1f, 1f, size = 0.4f)
        // A zero-size tap (device reports no contact area) must not drag the mean towards 0.
        model.record("c:k", 0f, 0f, 1f, 1f, size = 0f)
        
        assertEquals(0.3, model.meanContactArea("c:k") ?: Double.NaN, 1e-6)
        assertEquals(3L, model.statFor("c:k")?.count)
        assertEquals(2L, model.statFor("c:k")?.sizeCount)
    }
    
    @Test
    fun `meanContactArea is null without any sized tap`() {
        val model = OffsetModel()
        model.record("c:k", 0f, 0f, 1f, 1f)
        
        assertNull(model.meanContactArea("c:k"))
    }
    
    @Test
    fun `meanContactArea is null for an untrained key`() {
        assertNull(OffsetModel().meanContactArea("c:x"))
    }
    
    @Test
    fun `totalSamples counts taps across all keys`() {
        val model = OffsetModel()
        model.record("c:a", 0f, 0f, 1f, 1f)
        model.record("c:b", 0f, 0f, 1f, 1f)
        model.record("c:b", 0f, 0f, 2f, 2f)
        
        assertEquals(3L, model.totalSamples)
    }
    
    @Test
    fun `statFor returns a defensive copy`() {
        val model = OffsetModel()
        model.record("c:a", 0f, 0f, 5f, 5f)
        
        val copy = model.statFor("c:a")
        copy?.count = 999L
        
        assertEquals(1L, model.statFor("c:a")?.count)
    }
    
    @Test
    fun `statFor is null for an untrained key`() {
        assertNull(OffsetModel().statFor("c:x"))
    }
    
    @Test
    fun `spreadFor reports the mean offset and standard deviation for repeated identical taps (D-24)`() {
        // Built via restore() since D-649: a recorded mean is asymptotic under the seed anchor, so the
        // precise hand-computable state is injected directly - spreadFor reads whatever is stored.
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 3L, weightSum = 3.0, meanDx = 2.0, meanDy = 4.0)))

        val spread = model.spreadFor("c:k")
        assertEquals(2.0, spread?.meanDx ?: Double.NaN, 1e-9)
        assertEquals(4.0, spread?.meanDy ?: Double.NaN, 1e-9)
        assertEquals(0.0, spread?.stdDevX ?: Double.NaN, 1e-9)
        assertEquals(0.0, spread?.stdDevY ?: Double.NaN, 1e-9)
        assertEquals(3L, spread?.count)
    }
    
    @Test
    fun `D-159 spreadFor's standard deviation uses weightSum, not the plain count, as its divisor`() {
        val model = OffsetModel()
        model.record("c:k", 10f, 10f, 12f, 14f) // dx=2, dy=4 -> mean exactly (2,4)
        model.record("c:k", 10f, 10f, 16f, 18f) // dx=6, dy=8, downweighted relative to (2,4)
        
        val stat = model.statFor("c:k")!!
        val spread = model.spreadFor("c:k")!!
        // The stored m2/weightSum are exactly what spreadFor must divide - cross-checks the formula
        // directly against the model's own already-exposed state, not a hand-derived literal.
        assertEquals(kotlin.math.sqrt(stat.m2Dx / (stat.weightSum - 1.0)), spread.stdDevX, 1e-9)
        assertEquals(kotlin.math.sqrt(stat.m2Dy / (stat.weightSum - 1.0)), spread.stdDevY, 1e-9)
        assertTrue(stat.weightSum < 2.0, "the second sample must have been downweighted below full weight")
    }
    
    @Test
    fun `spreadFor is null for an untrained key`() {
        assertNull(OffsetModel().spreadFor("c:x"))
    }
    
    @Test
    fun `cappedMeanOffset clamps to the given bounds`() {
        // D-649: built via restore - a recorded mean is asymptotic under the seed anchor, so the
        // over-cap mean is injected directly (these tests are about the clamp, not the learning).
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 10L, weightSum = 10.0, meanDx = 1000.0, meanDy = -1000.0)))

        val (dx, dy) = model.cappedMeanOffset("c:k", maxAbsX = 30.0, maxAbsY = 20.0)
        assertEquals(30.0, dx, 1e-9)
        assertEquals(-20.0, dy, 1e-9)
    }
    
    @Test
    fun `cappedMeanOffset is zero for an untrained key`() {
        val (dx, dy) = OffsetModel().cappedMeanOffset("c:k", 50.0, 50.0)
        assertEquals(0.0, dx, 1e-9)
        assertEquals(0.0, dy, 1e-9)
    }
    
    @Test
    fun `D-133 cappedMeanOffset applies a tighter downward bound when given one`() {
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 10L, weightSum = 10.0, meanDy = 1000.0)))

        val (_, dyDefault) = model.cappedMeanOffset("c:k", maxAbsX = 10.0, maxAbsY = 20.0)
        assertEquals(20.0, dyDefault, 1e-9)

        val (_, dyDown) = model.cappedMeanOffset("c:k", maxAbsX = 10.0, maxAbsY = 20.0, maxAbsYDown = 5.0)
        assertEquals(5.0, dyDown, 1e-9)
    }

    @Test
    fun `D-133 cappedMeanOffset's downward-only bound does not affect an upward deviation`() {
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 10L, weightSum = 10.0, meanDy = -1000.0)))

        val (_, dy) = model.cappedMeanOffset("c:k", maxAbsX = 10.0, maxAbsY = 20.0, maxAbsYDown = 5.0)
        assertEquals(-20.0, dy, 1e-9)
    }

    @Test
    fun `D-233 cappedMeanOffset applies a tighter rightward bound when given one`() {
        // Mirrors the D-133 downward-bound test above, rotated to the horizontal axis - e.g. `m`'s own
        // learned zone drifting right toward Backspace.
        val model = OffsetModel()
        model.restore(mapOf("c:m" to OffsetModel.Stat(count = 10L, weightSum = 10.0, meanDx = 1000.0)))

        val (dxDefault, _) = model.cappedMeanOffset("c:m", maxAbsX = 20.0, maxAbsY = 10.0)
        assertEquals(20.0, dxDefault, 1e-9)

        val (dxRight, _) = model.cappedMeanOffset("c:m", maxAbsX = 20.0, maxAbsY = 10.0, maxAbsXRight = 5.0)
        assertEquals(5.0, dxRight, 1e-9)
    }

    @Test
    fun `D-233 cappedMeanOffset's rightward-only bound does not affect a leftward deviation`() {
        val model = OffsetModel()
        model.restore(mapOf("c:m" to OffsetModel.Stat(count = 10L, weightSum = 10.0, meanDx = -1000.0)))

        val (dx, _) = model.cappedMeanOffset("c:m", maxAbsX = 20.0, maxAbsY = 10.0, maxAbsXRight = 5.0)
        assertEquals(-20.0, dx, 1e-9)
    }
    
    @Test
    fun `resolve returns null for empty candidates`() {
        assertNull(OffsetModel().resolve(emptyList(), 0f, 0f))
    }
    
    @Test
    fun `resolve uses geometric containment during warmup`() {
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        
        val chosen = OffsetModel().resolve(candidates, x = 80f, y = 50f)
        assertEquals("A", chosen?.id)
    }
    
    @Test
    fun `resolve falls back to nearest centre for a gap tap during warmup`() {
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        
        val chosen = OffsetModel().resolve(candidates, x = 250f, y = 50f)
        assertEquals("B", chosen?.id)
    }
    
    @Test
    fun `resolve compensates a systematic offset after warmup`() {
        val model = OffsetModel()
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))

        // The user systematically taps ~30px to the right of the intended key centre. D-649: the seed
        // anchor makes the mean asymptotic, so the run runs longer than it used to (30 taps reach ~45%
        // of the deviation) - the tap below sits between the two predicted points with a comfortable
        // margin, and the compensation direction is what is being tested.
        repeat(30) { model.record("A", 50f, 50f, 80f, 50f) }
        repeat(30) { model.record("B", 150f, 50f, 180f, 50f) }

        // A tap at x=105 lands geometrically inside B, but the learned offset points back to A.
        val chosen = model.resolve(candidates, x = 105f, y = 50f)
        assertEquals("A", chosen?.id)
        assertTrue(model.totalSamples >= OffsetModel.DEFAULT_WARMUP_SAMPLES)
    }
    
    @Test
    fun `D-133 a candidate's own maxDownwardOffsetFactor tightens its downward cap independently of maxOffsetFactor`() {
        val model = OffsetModel()
        // A carries a large, consistent systematic downward drift (mean dy = 100) - well past either cap
        // considered below, so both scenarios clamp; only how much differs. D-649: built via restore so
        // the end-state (mean at the drift, floor-tight spread) is exact regardless of the anchor's
        // asymptotics - these tests are about the resolve-time caps, not the learning curve.
        model.restore(mapOf("A" to OffsetModel.Stat(count = 30L, weightSum = 30.0, meanDy = 100.0)))
        val bareA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f)
        val cappedA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f, maxDownwardOffsetFactor = 0.05)
        val b = OffsetModel.Candidate("B", 0f, 200f, halfWidth = 20f, halfHeight = 20f)
        
        // Ordinary isotropic cap (0.5): A's predicted centre moves to y=10 - still close enough to beat
        // B's own (untrained, unmoved) home for a tap at y=50.
        assertEquals("A", model.resolve(listOf(bareA, b), x = 0f, y = 50f)?.id)
        // The tighter, direction-specific cap (0.05): A's predicted centre only reaches y=1, now further
        // from the tap than B's home - B must win instead.
        assertEquals("B", model.resolve(listOf(cappedA, b), x = 0f, y = 50f)?.id)
    }
    
    @Test
    fun `D-231 a candidate's own maxUpwardOffsetFactor tightens its upward cap independently of maxOffsetFactor`() {
        // Mirrors the D-133 downward-cap test above, direction reversed - e.g. Enter's own learned zone
        // drifting up toward Backspace, the row directly above it. D-649: built via restore (see above).
        val model = OffsetModel()
        model.restore(mapOf("A" to OffsetModel.Stat(count = 30L, weightSum = 30.0, meanDy = -100.0)))
        val bareA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f)
        val cappedA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f, maxUpwardOffsetFactor = 0.05)
        val b = OffsetModel.Candidate("B", 0f, -200f, halfWidth = 20f, halfHeight = 20f)
        
        // Ordinary isotropic cap (0.5): A's predicted centre moves to y=-10 - still close enough to beat
        // B's own (untrained, unmoved) home for a tap at y=-50.
        assertEquals("A", model.resolve(listOf(bareA, b), x = 0f, y = -50f)?.id)
        // The tighter, direction-specific cap (0.05): A's predicted centre only reaches y=-1, now further
        // from the tap than B's home - B must win instead.
        assertEquals("B", model.resolve(listOf(cappedA, b), x = 0f, y = -50f)?.id)
    }
    
    @Test
    fun `D-233 a candidate's own maxRightwardOffsetFactor tightens its rightward cap independently of maxOffsetFactor`() {
        // Mirrors the D-231/D-133 tests above, rotated to the horizontal axis - e.g. `m`'s own learned zone
        // drifting right toward Backspace, the key directly beside it.
        val model = OffsetModel()
        model.restore(mapOf("A" to OffsetModel.Stat(count = 30L, weightSum = 30.0, meanDx = 100.0)))
        val bareA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f)
        val cappedA = OffsetModel.Candidate("A", 0f, 0f, halfWidth = 20f, halfHeight = 20f, maxRightwardOffsetFactor = 0.05)
        val b = OffsetModel.Candidate("B", 200f, 0f, halfWidth = 20f, halfHeight = 20f)
        
        // Ordinary isotropic cap (0.5): A's predicted centre moves to x=10 - still close enough to beat
        // B's own (untrained, unmoved) home for a tap at x=50.
        assertEquals("A", model.resolve(listOf(bareA, b), x = 50f, y = 0f)?.id)
        // The tighter, direction-specific cap (0.05): A's predicted centre only reaches x=1, now further
        // from the tap than B's home - B must win instead.
        assertEquals("B", model.resolve(listOf(cappedA, b), x = 50f, y = 0f)?.id)
    }
    
    
    @Test
    fun `rankedCandidates orders by distance during warmup - D-39`() {
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f), candidate("C", 250f, 50f))
        
        val ranked = OffsetModel().rankedCandidates(candidates, x = 80f, y = 50f)
        
        assertEquals(listOf("A", "B", "C"), ranked.map { it.first.id })
    }
    
    @Test
    fun `rankedCandidates orders by learned likelihood after warmup - D-39`() {
        val model = OffsetModel()
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        // The user systematically taps ~30px to the right of the intended key centre (same setup as the
        // "resolve compensates a systematic offset" test above - D-649's anchor means a longer run).
        repeat(30) { model.record("A", 50f, 50f, 80f, 50f) }
        repeat(30) { model.record("B", 150f, 50f, 180f, 50f) }
        
        // A tap at x=105 lands geometrically inside B, but the runner-up under the learned model is still A.
        val ranked = model.rankedCandidates(candidates, x = 105f, y = 50f)
        
        assertEquals(listOf("A", "B"), ranked.map { it.first.id })
        // Scores are comparable and best-first.
        assertTrue(ranked[0].second >= ranked[1].second)
    }
    
    @Test
    fun `rankedCandidates handles an empty candidate list - D-39`() {
        assertTrue(OffsetModel().rankedCandidates(emptyList(), 0f, 0f).isEmpty())
    }
    
    @Test
    fun `snapshot and restore round-trip the statistics`() {
        val source = OffsetModel()
        source.record("c:a", 0f, 0f, 3f, 4f, size = 0.25f)
        source.record("c:a", 0f, 0f, 5f, 6f, size = 0.35f)
        source.record("c:b", 0f, 0f, 1f, 1f)
        
        val target = OffsetModel()
        target.restore(source.snapshot())
        
        val a = target.statFor("c:a")
        assertEquals(2L, a?.count)
        assertEquals(source.statFor("c:a")?.meanDx ?: Double.NaN, a?.meanDx ?: Double.NaN, 1e-9)
        assertEquals(source.statFor("c:a")?.meanDy ?: Double.NaN, a?.meanDy ?: Double.NaN, 1e-9)
        assertEquals(0.3, target.meanContactArea("c:a") ?: Double.NaN, 1e-6)
        assertEquals(3L, target.totalSamples)
    }
    
    @Test
    fun `restore replaces previous contents`() {
        val model = OffsetModel()
        model.record("c:old", 0f, 0f, 1f, 1f)
        
        model.restore(mapOf("c:new" to OffsetModel.Stat(count = 5L, meanDx = 2.0, meanDy = 3.0)))
        
        assertNull(model.statFor("c:old"))
        assertEquals(5L, model.statFor("c:new")?.count)
    }
    
    @Test
    fun `merge copies keys absent from the target`() {
        val target = OffsetModel()
        target.record("c:a", 0f, 0f, 2f, 3f)
        val source = OffsetModel()
        // D-649: built via restore - the asserted mean must be exact, and a recorded mean is
        // asymptotic under the seed anchor.
        source.restore(mapOf("c:b" to OffsetModel.Stat(count = 1L, weightSum = 1.0, meanDx = 4.0, meanDy = 5.0)))

        target.merge(source)

        assertEquals(1L, target.statFor("c:a")?.count)
        assertEquals(4.0, target.statFor("c:b")?.meanDx ?: Double.NaN, 1e-9)
        assertEquals(5.0, target.statFor("c:b")?.meanDy ?: Double.NaN, 1e-9)
    }
    
    // D-159: the previous "merge of split halves matches a single combined model" test is gone, not
    // merely updated - that equivalence (recording a stream sequentially == splitting it and merging the
    // halves), exact under the old plain Welford update, no longer holds *at all* once per-sample
    // weighting depends on each side's own independent running state: each branch's own first sample is
    // bootstrapped against a fresh zero mean, so splitting a stream changes how many "first samples"
    // occur, even when every tap shares an identical deviation. This is an inherent, expected consequence
    // of introducing robust per-sample downweighting (a well-known property of recursive robust
    // estimators in general), not a bug - see spec.md §98 for the full writeup. combine() still performs
    // a correct weighted parallel combination of two already-computed Stat objects, verified directly
    // below.
    @Test
    fun `D-159 merge weighs each side by its own effective weightSum, not the plain unweighted mean`() {
        // Two independently-recorded single-sample stats with deliberately different weightSums (a's own
        // tap exactly matches its fresh zero mean, weight 1.0; b's tap does not, weight below 1.0) - a
        // naive unweighted average of the two means would differ measurably from the correct
        // weightSum-weighted one, so this genuinely exercises combine()'s own formula.
        val a = OffsetModel()
        a.record("c:k", 0f, 0f, 0f, 0f)
        val aStat = a.statFor("c:k")!!
        val b = OffsetModel()
        b.record("c:k", 0f, 0f, 10f, 0f)
        val bStat = b.statFor("c:k")!!
        assertTrue(bStat.weightSum < 1.0, "b's own tap must have been downweighted below full weight")
        
        a.merge(b)
        val merged = a.statFor("c:k")!!
        
        val expectedWeightSum = aStat.weightSum + bStat.weightSum
        val expectedMeanDx = (aStat.meanDx * aStat.weightSum + bStat.meanDx * bStat.weightSum) / expectedWeightSum
        assertEquals(expectedWeightSum, merged.weightSum, 1e-9)
        assertEquals(expectedMeanDx, merged.meanDx, 1e-9)
        assertEquals(aStat.count + bStat.count, merged.count)
    }
    
    @Test
    fun `merge combines contact area as a sample-count-weighted mean`() {
        val target = OffsetModel()
        target.record("c:k", 0f, 0f, 0f, 0f, size = 0.2f)
        val source = OffsetModel()
        source.record("c:k", 0f, 0f, 0f, 0f, size = 0.4f)
        source.record("c:k", 0f, 0f, 0f, 0f, size = 0.6f)
        
        target.merge(source)
        
        // (0.2*1 + 0.5*2) / 3 = 0.4
        assertEquals(0.4, target.meanContactArea("c:k") ?: Double.NaN, 1e-6)
        assertEquals(3L, target.statFor("c:k")?.sizeCount)
    }
    
    @Test
    fun `merge leaves the source model unchanged`() {
        val target = OffsetModel()
        target.record("c:k", 0f, 0f, 2f, 2f)
        val source = OffsetModel()
        // D-649: built via restore so the asserted mean is exact regardless of the anchor.
        source.restore(mapOf("c:k" to OffsetModel.Stat(count = 1L, weightSum = 1.0, meanDx = 4.0, meanDy = 4.0)))

        target.merge(source)

        assertEquals(1L, source.statFor("c:k")?.count)
        assertEquals(4.0, source.statFor("c:k")?.meanDx ?: Double.NaN, 1e-9)
    }

    @Test
    fun `D-649 a seed-near tap pulls the learned offset back toward the seed - the gate is the boundary`() {
        // A frayed zone (mean parked at +30, floor-tight spread - exactly the frans end-state) heals
        // through the spring when the user strikes the key at its neutral position, while a tap just
        // outside the gate gets the ordinary fold only. Same starting state both sides; the fold's own
        // contribution differs only through each tap's Huber weight, never enough to explain the gap.
        val fransed = mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = 30.0))

        val healed = OffsetModel()
        healed.restore(fransed)
        healed.record("c:k", centerX = 0f, centerY = 0f, x = 0f, y = 0f) // nd = 0: full-centrality spring
        val healedMean = healed.statFor("c:k")?.meanDx ?: Double.NaN

        val outside = OffsetModel()
        outside.restore(fransed)
        outside.record("c:k", centerX = 0f, centerY = 0f, x = 13f, y = 0f) // nd = 0.26: beyond the gate
        val outsideMean = outside.statFor("c:k")?.meanDx ?: Double.NaN

        assertTrue(healedMean < 28.5, "the seed-near tap must pull the frayed mean back: $healedMean")
        assertTrue(outsideMean > 29.5, "the beyond-gate tap must leave the frayed mean alone: $outsideMean")
    }

    @Test
    fun `D-649 the spring pulls toward the seed's own bias, not the raw centre`() {
        // A one-sided pattern's seeded strike point sits OFF the geometric centre (D-71's undershoot) -
        // that point is the neutral position the spring restores, so a calibrated thumb bias is never
        // wiped toward 0 by central-looking taps.
        val fransed = mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = -30.0))

        val seeded = OffsetModel()
        seeded.restore(fransed)
        seeded.installSeeds(mapOf("c:k" to OffsetModel.Seed(meanDx = 10.0, meanDy = 0.0, stdDevX = 5.0, stdDevY = 5.0)))
        seeded.record("c:k", centerX = 0f, centerY = 0f, x = 10f, y = 0f) // dead on the seed strike point
        val seededMean = seeded.statFor("c:k")?.meanDx ?: Double.NaN

        val unseeded = OffsetModel()
        unseeded.restore(fransed)
        unseeded.record("c:k", centerX = 0f, centerY = 0f, x = 10f, y = 0f) // same tap, neutral prior = 0
        val unseededMean = unseeded.statFor("c:k")?.meanDx ?: Double.NaN

        assertTrue(seededMean > -28.0, "the seeded spring must pull up toward its own bias (+10): $seededMean")
        // The unseeded tap sits only 0.2 half-sizes from the neutral seed point, so its gate centrality
        // is just 0.2 - a slight pull down toward the centre, versus the seeded model's full-strength
        // pull UP toward its own bias. The direction contrast is the pin.
        assertTrue(unseededMean < -29.0, "the unseeded spring must pull down toward the centre: $unseededMean")
        assertTrue(seededMean > unseededMean, "the seeded prior must win over the neutral centre: $seededMean vs $unseededMean")
    }

    @Test
    fun `D-649 the spread spring shrinks a variance excess toward the seed spread - and never widens`() {
        val targetVar = 25.0 // the seed's own spread (stdDev 5)
        // Excess case: a frayed zone's inflated ellipse (variance 5000) tightens back alongside its centre.
        val excess = OffsetModel()
        excess.restore(mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = 30.0, m2Dx = 5000.0 * 199, m2Dy = 0.0)))
        excess.installSeeds(mapOf("c:k" to OffsetModel.Seed(meanDx = 0.0, meanDy = 0.0, stdDevX = 5.0, stdDevY = 5.0)))
        val varBefore = 5000.0
        excess.record("c:k", centerX = 0f, centerY = 0f, x = 0f, y = 0f)
        val varAfter = (excess.statFor("c:k")?.m2Dx ?: Double.NaN) / ((excess.statFor("c:k")?.weightSum ?: 1.0) - 1.0)
        assertTrue(varAfter < varBefore * 0.97, "a variance excess must shrink toward the seed spread: $varAfter")
        assertTrue(varAfter > targetVar * 0.9, "one tap closes a fraction of the gap, not all of it: $varAfter")

        // Below-target case: a zone struck tighter than the seed expects is never widened back out.
        val tight = OffsetModel()
        tight.restore(mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = 30.0, m2Dx = 20.0 * 199, m2Dy = 0.0)))
        tight.installSeeds(mapOf("c:k" to OffsetModel.Seed(meanDx = 0.0, meanDy = 0.0, stdDevX = 5.0, stdDevY = 5.0)))
        tight.record("c:k", centerX = 0f, centerY = 0f, x = 0f, y = 0f)
        val tightVar = (tight.statFor("c:k")?.m2Dx ?: Double.NaN) / ((tight.statFor("c:k")?.weightSum ?: 1.0) - 1.0)
        assertTrue(tightVar < targetVar, "a tighter-than-seed zone must not be widened: $tightVar")
    }

    @Test
    fun `D-649 installSeeds derives the anchors from the pattern and clears them for UNKNOWN`() {
        val model = OffsetModel()
        val geometry = listOf(
            OffsetModel.Candidate("k1", centerX = 100f, centerY = 50f, halfWidth = 20f, halfHeight = 10f),
            OffsetModel.Candidate("k2", centerX = 300f, centerY = 50f, halfWidth = 20f, halfHeight = 10f),
            OffsetModel.Candidate("k3", centerX = 500f, centerY = 50f, halfWidth = 20f, halfHeight = 10f)
        )

        model.installSeeds(TypingPattern.TWO_THUMBS, geometry)
        val seed = model.seedFor("k1")
        // Two-thumbs: no positional skew, flat spread against the median reference half-width (D-235's
        // shape: 0.65 x 20 horizontal, 0.55 x each key's own half-height vertical).
        assertEquals(0.0, seed?.meanDx ?: Double.NaN, 1e-9)
        assertEquals(0.0, seed?.meanDy ?: Double.NaN, 1e-9)
        assertEquals(0.65 * 20.0, seed?.stdDevX ?: Double.NaN, 1e-9)
        assertEquals(0.55 * 10.0, seed?.stdDevY ?: Double.NaN, 1e-9)

        // UNKNOWN seeds nothing: the anchors clear wholesale - the neutral prior (centre + geometric
        // fallback spread) then applies without an installed entry.
        model.installSeeds(TypingPattern.UNKNOWN, geometry)
        assertNull(model.seedFor("k1"))
        assertNull(model.seedFor("k3"))

        // An empty geometry (view not laid out yet) is a no-op, never a wipe.
        model.installSeeds(TypingPattern.TWO_THUMBS, geometry)
        model.installSeeds(TypingPattern.TWO_THUMBS, emptyList())
        assertEquals(0.65 * 20.0, model.seedFor("k1")?.stdDevX ?: Double.NaN, 1e-9)
    }

    @Test
    fun `D-656 the learned variance is ceiling-clamped against the installed seed's own spread`() {
        // A frayed zone's inflated ellipse (variance 100000, the "absorbing neighbour" end state) can
        // no longer buy territory: the variance logLikelihood scores with (and T-06 draws, via
        // effectiveVariances) is clamped to VARIANCE_CEILING_FACTOR x the seed's prior.
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, m2Dx = 100000.0 * 199, m2Dy = 0.0)))
        model.installSeeds(mapOf("c:k" to OffsetModel.Seed(meanDx = 0.0, meanDy = 0.0, stdDevX = 20.0, stdDevY = 20.0)))

        val (varX, varY) = model.effectiveVariances("c:k", halfWidth = 50f, halfHeight = 50f)

        // Seed prior 400 (= 20^2), ceiling 2x. (The geometric floor base would be 0.1 x 900 = 90 -
        // comfortably below the ceiling here, so the clamp is the seed's, not the floor's.)
        assertEquals(2.0 * 400.0, varX, 1e-9)
        // An m2 of exactly 0 stays at the floor - the floor semantics are untouched.
        assertEquals(0.1 * 900.0, varY, 1e-9)
    }

    @Test
    fun `D-656 the unseeded ceiling uses the geometric fallback as its prior`() {
        val model = OffsetModel()
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, m2Dx = 100000.0 * 199, m2Dy = 100000.0 * 199)))

        val (varX, _) = model.effectiveVariances("c:k", halfWidth = 50f, halfHeight = 50f)

        // No seed installed: the prior is the geometric default (0.6 x 50)^2 = 900, ceiling 2x.
        assertEquals(2.0 * 900.0, varX, 1e-9)
    }

    @Test
    fun `D-656 the variance floor is unchanged`() {
        val model = OffsetModel()
        // A zone struck far tighter than anything plausible (sample variance 10) still reads at the
        // pre-D-656 floor (0.1 x the geometric default), never lower.
        model.restore(mapOf("c:k" to OffsetModel.Stat(count = 200L, weightSum = 200.0, m2Dx = 10.0 * 199, m2Dy = 10.0 * 199)))

        val (varX, varY) = model.effectiveVariances("c:k", halfWidth = 50f, halfHeight = 50f)

        assertEquals(0.1 * 900.0, varX, 1e-9)
        assertEquals(0.1 * 900.0, varY, 1e-9)
    }

    @Test
    fun `D-656 fillMissingSeedStats seeds only the keys the model does not know`() {
        val model = OffsetModel()
        // A frayed, learned Backspace - exactly the pre-D-656 end state the fill must never overwrite.
        val learned = OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = 30.0)
        model.restore(mapOf("DELETE" to learned))
        val geometry = listOf(candidate("DELETE", 0f, 0f), candidate("ENTER", 100f, 0f))

        model.fillMissingSeedStats(TypingPattern.TWO_THUMBS, geometry)

        assertEquals(learned, model.statFor("DELETE"))
        assertEquals(25L, model.statFor("ENTER")?.count)
    }

    @Test
    fun `D-656 fillMissingSeedStats is idempotent and a no-op for UNKNOWN`() {
        val model = OffsetModel()
        val geometry = listOf(candidate("DELETE", 0f, 0f), candidate("ENTER", 100f, 0f))
        model.fillMissingSeedStats(TypingPattern.TWO_THUMBS, geometry)
        val seeded = model.statFor("ENTER")!!

        // A second run over the same geometry changes nothing (and does not grow the counts).
        model.fillMissingSeedStats(TypingPattern.TWO_THUMBS, geometry)
        assertEquals(seeded, model.statFor("ENTER"))

        // UNKNOWN fills nothing - an uncalibrated install keeps the purely geometric behaviour.
        val unknown = OffsetModel()
        unknown.fillMissingSeedStats(TypingPattern.UNKNOWN, geometry)
        assertNull(unknown.statFor("DELETE"))
        assertNull(unknown.statFor("ENTER"))
    }

    @Test
    fun `D-656 a seeded action key wins the edge taps its unseeded self lost to the wide neighbour`() {
        // The reported fresh-install asymmetry, pinned at resolve level - modelled as it actually
        // occurs: the neighbour m carries its full-reach pattern seed (sigma 50 = 1.67 half-widths,
        // the far-edge shape a one-sided pattern gets), while DELETE - pre-D-656 - has no stats at
        // all and scores with the bare default Gaussian (sigma 18 = 0.6 x its half-width, no bias).
        // In the inter-key region the wide seeded neighbour wins those taps; with DELETE's own seed
        // installed (the exact M3 fill product: stats + anchor, same pattern spread) the same taps
        // resolve to the key they were aimed at.
        val m = OffsetModel.Candidate("c:m", centerX = 50f, centerY = 0f, halfWidth = 30f, halfHeight = 20f)
        val delete = OffsetModel.Candidate("DELETE", centerX = 120f, centerY = 0f, halfWidth = 30f, halfHeight = 20f)
        val farReach = mapOf(
            "c:m" to OffsetModel.Stat(count = 200L, weightSum = 200.0, meanDx = -10.0, m2Dx = 2500.0 * 199, m2Dy = 100.0 * 199)
        )

        // Pre-D-656 fresh install: m seeded, DELETE unseeded. The mid-gap tap (x=85) goes to m -
        // the narrow default Gaussian of the action key cannot contest the wide seeded neighbour.
        val unseeded = OffsetModel()
        unseeded.restore(farReach)
        unseeded.installSeeds(mapOf("c:m" to OffsetModel.Seed(meanDx = -10.0, meanDy = 0.0, stdDevX = 50.0, stdDevY = 10.0)))
        assertEquals("c:m", unseeded.resolve(listOf(m, delete), x = 85f, y = 0f)?.id)

        // Post-D-656: DELETE carries the M3 fill's own product (seed stats + anchor, same pattern
        // spread as its neighbour) and reclaims the gap region plus its own keycap edge.
        val seeded = OffsetModel()
        seeded.restore(farReach + mapOf(
            "DELETE" to OffsetModel.Stat(count = 25L, weightSum = 25.0, m2Dx = 2500.0 * 24, m2Dy = 100.0 * 24)
        ))
        seeded.installSeeds(mapOf(
            "c:m" to OffsetModel.Seed(meanDx = -10.0, meanDy = 0.0, stdDevX = 50.0, stdDevY = 10.0),
            "DELETE" to OffsetModel.Seed(meanDx = 0.0, meanDy = 0.0, stdDevX = 50.0, stdDevY = 10.0)
        ))
        assertEquals("DELETE", seeded.resolve(listOf(m, delete), x = 85f, y = 0f)?.id)
        assertEquals("DELETE", seeded.resolve(listOf(m, delete), x = 90f, y = 0f)?.id)
    }

    @Test
    fun `D-702 a tap in the corner of l is not taken by the apostrophe key, however the two are learned`() {
        // Geometry and tap of the reported log: the tap lies on `l`, 150 px left of the centre of the apostrophe key.
        val l = OffsetModel.Candidate("c:l", 913.40625f, 373.5625f, 46.78125f, 64.3125f, maxRightwardOffsetFactor = 0.3, maxLeftwardOffsetFactor = 0.3)
        val apostrophe = OffsetModel.Candidate("c:'", 1020.09375f, 373.5625f, 46.78125f, 64.3125f, maxLeftwardOffsetFactor = 0.3)
        val a = OffsetModel.Candidate("c:a", 59.90625f, 373.5625f, 46.78125f, 64.3125f)
        val keys = listOf(a, l, apostrophe)

        for (pattern in TypingPattern.entries.filter { it != TypingPattern.UNKNOWN }) {
            val model = OffsetModel()
            model.restore(
                mapOf(
                    // As narrow as a key can get, struck left of its centre as in the reported log.
                    "c:l" to OffsetModel.Stat(count = 500L, meanDx = -30.0),
                    // Far wider and further to the left than the caps allow.
                    "c:'" to OffsetModel.Stat(count = 100L, meanDx = -100.0, m2Dx = 100.0 * 100.0 * 99, m2Dy = 60.0 * 60.0 * 99)
                )
            )
            model.installSeeds(pattern, keys)

            assertEquals("c:l", model.resolve(keys, x = 870.4004f, y = 424.5996f)?.id, pattern.name)
            assertEquals("c:'", model.resolve(keys, x = 1020f, y = 373f)?.id, pattern.name)
        }
    }
}
