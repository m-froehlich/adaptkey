// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import de.froehlichmedia.adaptkey.keyboard.KeyboardForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, no emulator) reproducing the exact CalibrationActivity -> TouchModelActivity
 * sequence reported as broken: switching the typing pattern must fully replace previously *learned* data
 * (real accumulated taps, not just a previous seed), not merely lay a new seed on top of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OffsetStoreRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    private val key = OffsetModel.Candidate("c:a", centerX = 50f, centerY = 50f, halfWidth = 20f, halfHeight = 20f)
    
    @Test
    fun `switching pattern fully replaces previously learned data`() {
        val learned = OffsetModel()
        repeat(500) { learned.record(key, x = 70f, y = 65f) }
        OffsetStore.save(context, learned)
        OffsetStore.saveDetectedPattern(context, TypingPattern.LEFT_INDEX_FINGER)
        
        // CalibrationActivity.persistPattern()'s exact sequence for a newly chosen pattern.
        OffsetStore.save(context, OffsetModel())
        OffsetStore.saveDetectedPattern(context, TypingPattern.TWO_THUMBS)
        
        assertEquals(TypingPattern.TWO_THUMBS, OffsetStore.loadDetectedPattern(context))
        assertEquals("the old 500-sample learned data must be gone", 0L, OffsetStore.load(context).totalSamples)
    }
    
    @Test
    fun `what was learned survives per keyboard form`() {
        val model = OffsetModel()
        model.record(key, x = 60f, y = 45f)
        model.activate(KeyboardForm.NARROW, TypingPattern.UNKNOWN, listOf(key))
        repeat(2) { model.record(key, x = 40f, y = 55f) }
        
        OffsetStore.save(context, model)
        
        assertEquals(model.snapshot(), OffsetStore.load(context).snapshot())
    }
    
    @Test
    fun `what was learned upright stays, what was learned in landscape goes (D-716)`() {
        OffsetStore.prefs(context).edit().putString("offsets", """{"PORTRAIT":{"c:a":[7,0.25,-0.5]},"LANDSCAPE":{"c:b":[9,0.1,0.1]}}""").commit()
        
        val model = OffsetStore.load(context)
        assertEquals(mapOf("c:a" to OffsetModel.Stat(7L, 0.25, -0.5)), model.snapshot()[KeyboardForm.FULL_WIDTH])
        assertEquals(7L, model.totalSamples)
        OffsetStore.save(context, model)
        assertEquals(model.snapshot(), OffsetStore.load(context).snapshot())
    }
    
    @Test
    fun `data of the old format is ignored and removed, the pattern stays (D-712)`() {
        OffsetStore.saveDetectedPattern(context, TypingPattern.LEFT_INDEX_FINGER)
        OffsetStore.prefs(context).edit().putString("stats", """{"c:a":[500,-9.5,1.0,900.0,800.0,0,0,480.0]}""").commit()
        
        val model = OffsetStore.load(context)
        assertEquals(0L, model.totalSamples)
        OffsetStore.save(context, model)
        
        assertFalse(OffsetStore.prefs(context).contains("stats"))
        assertEquals(TypingPattern.LEFT_INDEX_FINGER, OffsetStore.loadDetectedPattern(context))
    }
}
