// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.view.View
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-712 (Touch Learning Core): the learned touch zones in the diagnostic log. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TouchModelLogRoboTest {

    private val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())

    @Before
    fun setUp() {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, 1080, view.measuredHeight)
        view.typingPattern = TypingPattern.LEFT_INDEX_FINGER
        view.offsetModel = OffsetModel().apply {
            restore(mapOf(OffsetModel.Orientation.PORTRAIT to mapOf("c:g" to OffsetModel.Stat(50L, offsetX = -0.8, offsetY = 0.1))))
        }
        DiagnosticLog.enabled = true
    }

    @After
    fun tearDown() {
        DiagnosticLog.enabled = false
    }

    private fun lines(): List<String> = DiagnosticLog.snapshot().map { it.message }.filter { "touchModel: " in it }

    @Test
    fun `switching the overlay on logs the offset before and after the cap`() {
        view.showTouchModel = true

        val line = lines().single { "key=c:g " in it }
        assertTrue(line, "taps=50 raw=-0.800/0.100 used=-0.300/0.100 " in line)
        assertTrue(line, "seed=none" !in line)
        assertTrue("a key that learned nothing stands on its seed", lines().any { "key=c:h taps=0 " in it })
        assertTrue(lines().first().contains("pattern=LEFT_INDEX_FINGER surface=LETTERS orientation=PORTRAIT"))
    }

    @Test
    fun `the model is logged once per switching on and not while the log is off`() {
        view.showTouchModel = true
        val count = lines().size
        view.showTouchModel = true
        view.showTouchModel = false
        assertEquals(count, lines().size)

        DiagnosticLog.enabled = false
        view.showTouchModel = true
        assertTrue(lines().isEmpty())
    }
}
