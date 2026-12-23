// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * D-685: the slider change history's pure burst semantics (plan `slider-undo-and-snapping.md` §2) -
 * the collapse window, the fresh-entry rules, the re-show candidate and the consume/clear paths.
 * No Android in here; the times are plain epoch-millis handed in by the caller.
 */
class SettingsChangeHistoryTest {
    
    private companion object {
        const val KEY = "d32_longpress_delay_ms"
        const val OTHER_KEY = "double_tap_delay_ms"
        const val T0 = 1_000_000L
    }
    
    @Test
    fun `a single change records the previous value as the burst's start`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "480", T0)
        
        val entry = SettingsChangeHistory.entry(KEY)!!
        assertEquals("200", entry.startValue)
        assertEquals("480", entry.lastValue)
        assertEquals(T0, entry.firstChangeAt)
        assertEquals(T0, entry.lastChangeAt)
    }
    
    @Test
    fun `grabs within the window collapse - the undo targets the burst's start, never an intermediate`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "480", T0)
        SettingsChangeHistory.record(KEY, "480", "600", T0 + 5_000)
        SettingsChangeHistory.record(KEY, "600", "450", T0 + 12_000)
        
        val entry = SettingsChangeHistory.entry(KEY)!!
        assertEquals("200", entry.startValue)
        assertEquals("450", entry.lastValue)
        assertEquals(T0, entry.firstChangeAt)
        assertEquals(T0 + 12_000, entry.lastChangeAt)
    }
    
    @Test
    fun `the window boundary itself still collapses (inclusive)`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "480", T0)
        SettingsChangeHistory.record(KEY, "480", "490", T0 + SettingsChangeHistory.SLIDER_BURST_WINDOW_MS)
        
        assertEquals("200", SettingsChangeHistory.entry(KEY)!!.startValue)
    }
    
    @Test
    fun `a grab after the window opens a fresh entry starting at the then-current value`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "480", T0)
        SettingsChangeHistory.record(
            KEY,
            "480",
            "500",
            T0 + SettingsChangeHistory.SLIDER_BURST_WINDOW_MS + 1
        )
        
        val entry = SettingsChangeHistory.entry(KEY)!!
        assertEquals("480", entry.startValue)
        assertEquals("500", entry.lastValue)
    }
    
    @Test
    fun `different sliders keep independent bursts`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "300", T0)
        SettingsChangeHistory.record(OTHER_KEY, "400", "500", T0 + 1_000)
        
        assertEquals("200", SettingsChangeHistory.entry(KEY)!!.startValue)
        assertEquals("400", SettingsChangeHistory.entry(OTHER_KEY)!!.startValue)
    }
    
    @Test
    fun `a no-op change records nothing`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "200", T0)
        
        assertNull(SettingsChangeHistory.entry(KEY))
    }
    
    @Test
    fun `the re-show candidate is the newest entry, offered inside and dropped outside the window`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "300", T0)
        SettingsChangeHistory.record(OTHER_KEY, "400", "500", T0 + 10_000)
        
        assertEquals(OTHER_KEY, SettingsChangeHistory.reShowCandidate(T0 + 20_000)!!.first)
        assertEquals(
            OTHER_KEY,
            SettingsChangeHistory.reShowCandidate(T0 + 10_000 + SettingsChangeHistory.RESHOW_WINDOW_MS)!!.first
        )
        assertNull(
            SettingsChangeHistory.reShowCandidate(T0 + 10_000 + SettingsChangeHistory.RESHOW_WINDOW_MS + 1)
        )
    }
    
    @Test
    fun `consume removes the entry and clear empties everything`() {
        SettingsChangeHistory.clear()
        SettingsChangeHistory.record(KEY, "200", "300", T0)
        SettingsChangeHistory.consume(KEY)
        assertNull(SettingsChangeHistory.entry(KEY))
        
        SettingsChangeHistory.record(KEY, "200", "300", T0)
        SettingsChangeHistory.clear()
        assertNull(SettingsChangeHistory.reShowCandidate(T0 + 1))
    }
}
