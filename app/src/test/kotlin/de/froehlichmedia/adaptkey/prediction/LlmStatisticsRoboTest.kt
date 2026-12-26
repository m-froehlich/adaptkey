// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import android.content.Context
import de.froehlichmedia.adaptkey.prediction.LlmStatistics.Count
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LlmStatisticsRoboTest {
    
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    private var day = 1000L
    private val statistics = LlmStatistics(prefs) { day }
    
    @Test
    fun `counts add up over seven days, older ones are deleted`() {
        assertNull(statistics.lastDays())
        statistics.add(Count.CHIPS to 5L, Count.LLM_CHIPS to 1L)
        statistics.add(Count.CHIPS to 3L)
        day = 1006L
        statistics.add(Count.CHIPS to 2L)
        val both = statistics.lastDays()!!
        assertEquals(listOf(2L, 10L, 1L), listOf(both.days.toLong(), both[Count.CHIPS], both[Count.LLM_CHIPS]))
        day = 1007L
        assertEquals(2L, statistics.lastDays()!![Count.CHIPS])
        statistics.add(Count.CHIPS to 1L)
        assertEquals(setOf("day.1006", "day.1007"), prefs.all.keys)
        day = 1020L
        assertNull(statistics.lastDays())
    }
    
    @Test
    fun `days stored before a counter existed count as zero`() {
        prefs.edit().putString("day.1000", "1,2,3,4,5,6,7").apply()
        statistics.add(Count.CORRECTIONS to 2L)
        assertEquals(listOf(3L, 2L, 0L), listOf(Count.CHIPS, Count.CORRECTIONS, Count.PREVENTED_CORRECTIONS).map { statistics.lastDays()!![it] })
    }
    
    @Test
    fun `the battery estimate is a mean over the days with typing`() {
        statistics.add(Count.MODEL_MS to 1_800_000L)
        day = 1003L
        statistics.add(Count.MODEL_MS to 1_800_000L)
        // One hour of computing at 1900 mA on two days.
        assertEquals(950.0, statistics.lastDays()!!.milliampereHoursPerDay, 0.001)
    }
}
