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
    
    private val key = candidate("c:k", 100f, 100f)
    
    private fun candidate(id: String, centerX: Float, centerY: Float): OffsetModel.Candidate {
        return OffsetModel.Candidate(id, centerX, centerY, halfWidth = 50f, halfHeight = 50f)
    }
    
    /** A model that learned the given offsets in portrait. */
    private fun modelWith(vararg stats: Pair<String, OffsetModel.Stat>): OffsetModel {
        return OffsetModel().apply { restore(mapOf(OffsetModel.Orientation.PORTRAIT to stats.toMap())) }
    }
    
    @Test
    fun `the first tap moves the offset by a fiftieth of its distance`() {
        val model = OffsetModel()
        
        val tap = model.record(key, x = 150f, y = 75f)
        
        assertEquals(1.0 / 50, tap!!.step, 1e-12)
        val stat = model.statFor("c:k")!!
        assertEquals(1L, stat.count)
        assertEquals(1.0 / 50, stat.offsetX, 1e-9)
        assertEquals(-0.5 / 50, stat.offsetY, 1e-9)
    }
    
    @Test
    fun `the step never gets smaller than the memory allows, so old taps fade`() {
        val model = OffsetModel()
        repeat(5000) { model.record(key, x = 130f, y = 100f) }
        assertEquals(0.6, model.statFor("c:k")!!.offsetX, 1e-3)
        assertEquals(1.0 / 325, model.record(key, x = 130f, y = 100f)!!.step, 1e-12)
        
        // The user holds the phone differently now.
        repeat(1000) { model.record(key, x = 80f, y = 100f) }
        assertEquals(-0.4, model.statFor("c:k")!!.offsetX, 0.06)
    }
    
    @Test
    fun `learning starts at the seed's strike point`() {
        val left = candidate("c:l", 100f, 100f)
        val far = candidate("c:f", 900f, 100f)
        val model = OffsetModel()
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.LEFT_INDEX_FINGER, listOf(left, far))
        val seed = model.seedFor("c:f")!!
        assertTrue(seed.meanDx < 0.0)
        assertEquals(seed.meanDx to seed.meanDy, model.offsetFor("c:f", 50f, 50f))
        
        model.record(far, x = 900f, y = 100f)
        
        assertEquals(seed.meanDx / 50 * 49 / 50, model.statFor("c:f")!!.offsetX, 1e-9)
    }
    
    @Test
    fun `D-712 the size of a zone is never learned`() {
        val model = OffsetModel()
        val neighbour = candidate("c:n", 210f, 100f)
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.TWO_THUMBS, listOf(key, neighbour))
        val before = model.spreadFor("c:k", 50f, 50f)
        
        repeat(3000) { model.record(key, x = 100f + it % 3, y = 100f) }
        
        assertEquals(before, model.spreadFor("c:k", 50f, 50f))
        // The border to the never used neighbour stays in the middle.
        assertEquals("c:k", model.resolve(listOf(key, neighbour), x = 154f, y = 100f)?.id)
        assertEquals("c:n", model.resolve(listOf(key, neighbour), x = 157f, y = 100f)?.id)
    }
    
    @Test
    fun `offsets hold for every key size`() {
        val model = OffsetModel()
        repeat(1000) { model.record(key, x = 120f, y = 90f) }
        val (dx, dy) = model.offsetFor("c:k", 50f, 50f)
        
        val (scaledDx, scaledDy) = model.offsetFor("c:k", 60f, 25f)
        
        assertEquals(dx * 1.2, scaledDx, 1e-9)
        assertEquals(dy * 0.5, scaledDy, 1e-9)
    }
    
    @Test
    fun `portrait and landscape learn separately`() {
        val model = OffsetModel()
        model.record(key, x = 120f, y = 100f)
        
        model.activate(OffsetModel.Orientation.LANDSCAPE, TypingPattern.UNKNOWN, listOf(key))
        assertNull(model.statFor("c:k"))
        model.record(key, x = 80f, y = 100f)
        assertTrue(model.statFor("c:k")!!.offsetX < 0.0)
        
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.UNKNOWN, listOf(key))
        assertTrue(model.statFor("c:k")!!.offsetX > 0.0)
        assertEquals(2L, model.totalSamples)
    }
    
    @Test
    fun `a page without an orientation neither learns nor uses what was learned`() {
        val other = candidate("c:o", 200f, 100f)
        val model = modelWith("c:k" to OffsetModel.Stat(500L, 0.5, 0.0), "c:o" to OffsetModel.Stat(500L, 0.5, 0.0))
        assertEquals("c:k", model.resolve(listOf(key, other), x = 160f, y = 100f)?.id)
        
        model.activate(null, TypingPattern.LEFT_THUMB, listOf(key, other))
        
        assertEquals("c:o", model.resolve(listOf(key, other), x = 160f, y = 100f)?.id)
        assertNull(model.record(key, x = 120f, y = 100f))
        assertNull(model.seedFor("c:k"))
        assertEquals(0.0 to 0.0, model.offsetFor("c:k", 50f, 50f))
        assertEquals(1000L, model.totalSamples)
    }
    
    @Test
    fun `an unknown pattern has no seeds and an empty geometry changes nothing`() {
        val model = OffsetModel()
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.TWO_THUMBS, listOf(key))
        model.activate(null, TypingPattern.UNKNOWN, emptyList())
        assertEquals(OffsetModel.Orientation.PORTRAIT, model.orientation)
        assertEquals(0.65 * 50, model.seedFor("c:k")!!.stdDevX, 1e-9)
        
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.UNKNOWN, listOf(key))
        assertNull(model.seedFor("c:k"))
        assertEquals(0.6 * 50, model.spreadFor("c:k", 50f, 50f).first, 1e-9)
    }
    
    @Test
    fun `unrecord takes a tap back exactly`() {
        val model = OffsetModel()
        repeat(40) { model.record(key, x = 110f + it % 5, y = 95f) }
        val before = model.statFor("c:k")!!
        
        model.unrecord(model.record(key, x = 145f, y = 60f))
        
        val after = model.statFor("c:k")!!
        assertEquals(before.count, after.count)
        assertEquals(before.offsetX, after.offsetX, 1e-12)
        assertEquals(before.offsetY, after.offsetY, 1e-12)
    }
    
    @Test
    fun `unrecord comes close when more taps followed`() {
        val model = OffsetModel()
        repeat(400) { model.record(key, x = 110f, y = 100f) }
        val expected = model.statFor("c:k")!!.offsetX
        
        val mistap = model.record(key, x = 60f, y = 100f)
        repeat(5) { model.record(key, x = 110f, y = 100f) }
        model.unrecord(mistap)
        
        assertEquals(expected, model.statFor("c:k")!!.offsetX, 1e-3)
    }
    
    @Test
    fun `unrecord of the only tap leaves an untrained key`() {
        val model = OffsetModel()
        model.unrecord(model.record(key, x = 120f, y = 100f))
        
        assertNull(model.statFor("c:k"))
    }
    
    @Test
    fun `unrecord of a tap that was not learned or is long gone changes nothing`() {
        val model = OffsetModel()
        val tap = model.record(key, x = 120f, y = 100f)
        val before = model.snapshot()
        model.unrecord(null)
        assertEquals(before, model.snapshot())
        
        model.restore(emptyMap())
        model.unrecord(tap)
        assertEquals(0L, model.totalSamples)
    }
    
    @Test
    fun `unrecord finds the orientation the tap was learned in`() {
        val model = OffsetModel()
        val tap = model.record(key, x = 120f, y = 100f)
        model.activate(OffsetModel.Orientation.LANDSCAPE, TypingPattern.UNKNOWN, listOf(key))
        
        model.unrecord(tap)
        
        assertEquals(0L, model.totalSamples)
    }
    
    @Test
    fun `the offset is capped in every direction on its own`() {
        val bare = candidate("c:k", 0f, 0f)
        val capped = bare.copy(maxDownwardOffsetFactor = 0.1, maxUpwardOffsetFactor = 0.2, maxRightwardOffsetFactor = 0.3, maxLeftwardOffsetFactor = 0.4)
        
        val positive = modelWith("c:k" to OffsetModel.Stat(50L, 9.0, 9.0))
        assertOffset(25.0, 25.0, positive.cappedOffsetFor(bare))
        assertOffset(15.0, 5.0, positive.cappedOffsetFor(capped))
        
        val negative = modelWith("c:k" to OffsetModel.Stat(50L, -9.0, -9.0))
        assertOffset(-25.0, -25.0, negative.cappedOffsetFor(bare))
        assertOffset(-20.0, -10.0, negative.cappedOffsetFor(capped))
    }
    
    private fun assertOffset(dx: Double, dy: Double, actual: Pair<Double, Double>) {
        assertEquals(dx, actual.first, 1e-6)
        assertEquals(dy, actual.second, 1e-6)
    }
    
    @Test
    fun `a cap decides which key a tap goes to`() {
        val a = candidate("A", 0f, 0f)
        val b = candidate("B", 100f, 0f)
        val model = modelWith("A" to OffsetModel.Stat(50L, 1.0, 0.0))
        
        assertEquals("A", model.resolve(listOf(a, b), x = 60f, y = 0f)?.id)
        assertEquals("B", model.resolve(listOf(a.copy(maxRightwardOffsetFactor = 0.05), b), x = 60f, y = 0f)?.id)
    }
    
    @Test
    fun `resolve returns null for empty candidates`() {
        assertNull(OffsetModel().resolve(emptyList(), 0f, 0f))
    }
    
    @Test
    fun `without a pattern the first taps are resolved by the key areas`() {
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        
        assertEquals("A", OffsetModel().resolve(candidates, x = 80f, y = 50f)?.id)
        assertEquals("B", OffsetModel().resolve(candidates, x = 250f, y = 50f)?.id)
    }
    
    @Test
    fun `resolve compensates a systematic offset`() {
        val candidates = listOf(candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        val model = OffsetModel()
        repeat(100) {
            model.record(candidates[0], x = 75f, y = 50f)
            model.record(candidates[1], x = 175f, y = 50f)
        }
        
        // Geometrically inside B, but the learned offset points back to A.
        assertEquals("A", model.resolve(candidates, x = 105f, y = 50f)?.id)
        val ranked = model.rankedCandidates(candidates, x = 105f, y = 50f)
        assertEquals(listOf("A", "B"), ranked.map { it.first.id })
        assertTrue(ranked[0].second > ranked[1].second)
    }
    
    @Test
    fun `rankedCandidates orders by distance while the key areas decide - D-39`() {
        val candidates = listOf(candidate("C", 250f, 50f), candidate("A", 50f, 50f), candidate("B", 150f, 50f))
        
        assertEquals(listOf("A", "B", "C"), OffsetModel().rankedCandidates(candidates, x = 80f, y = 50f).map { it.first.id })
        assertTrue(OffsetModel().rankedCandidates(emptyList(), 0f, 0f).isEmpty())
    }
    
    @Test
    fun `restore replaces everything and copies the data`() {
        val model = OffsetModel()
        model.record(candidate("c:old", 0f, 0f), x = 1f, y = 1f)
        val source = modelWith("c:new" to OffsetModel.Stat(5L, 0.2, 0.3))
        
        model.restore(source.snapshot())
        source.record(candidate("c:new", 0f, 0f), x = 1f, y = 1f)
        
        assertNull(model.statFor("c:old"))
        assertEquals(OffsetModel.Stat(5L, 0.2, 0.3), model.statFor("c:new"))
    }
    
    @Test
    fun `D-656 a far function key keeps the taps near its edge`() {
        val m = candidate("c:m", 700f, 0f)
        val delete = candidate("DELETE", 810f, 0f)
        val home = candidate("c:y", 100f, 0f)
        val model = OffsetModel()
        model.activate(OffsetModel.Orientation.PORTRAIT, TypingPattern.LEFT_INDEX_FINGER, listOf(home, m, delete), listOf(home, m))
        
        assertEquals("DELETE", model.resolve(listOf(home, m, delete), x = 765f, y = 0f)?.id)
    }
    
    @Test
    fun `D-702 a tap in the corner of l is not taken by the apostrophe key, however the two are learned`() {
        // Geometry and tap of the reported log: the tap lies on `l`, 150 px left of the centre of the apostrophe key.
        val l = OffsetModel.Candidate("c:l", 913.40625f, 373.5625f, 46.78125f, 64.3125f, maxRightwardOffsetFactor = 0.3, maxLeftwardOffsetFactor = 0.3)
        val apostrophe = OffsetModel.Candidate("c:'", 1020.09375f, 373.5625f, 46.78125f, 64.3125f, maxLeftwardOffsetFactor = 0.3)
        val a = OffsetModel.Candidate("c:a", 59.90625f, 373.5625f, 46.78125f, 64.3125f)
        val keys = listOf(a, l, apostrophe)
        
        for (pattern in TypingPattern.entries.filter { it != TypingPattern.UNKNOWN }) {
            val model = modelWith("c:l" to OffsetModel.Stat(500L, 0.6, 0.0), "c:'" to OffsetModel.Stat(100L, -2.0, 0.0))
            model.activate(OffsetModel.Orientation.PORTRAIT, pattern, keys)
            
            assertEquals("c:l", model.resolve(keys, x = 870.4004f, y = 424.5996f)?.id, pattern.name)
            assertEquals("c:'", model.resolve(keys, x = 1020f, y = 373f)?.id, pattern.name)
        }
    }
}
