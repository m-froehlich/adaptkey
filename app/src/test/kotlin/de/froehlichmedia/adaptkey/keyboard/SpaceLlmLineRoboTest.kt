// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-694: the line in the space bar that shows a running mini-LLM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpaceLlmLineRoboTest {
    
    private val view = AdaptKeyboardView(RuntimeEnvironment.getApplication()).apply {
        spaceLabel = "Deutsch"
        measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        layout(0, 0, 1080, measuredHeight)
    }
    
    private fun lines(): Int {
        val linePaint = AdaptKeyboardView::class.java.getDeclaredField("llmLinePaint").apply { isAccessible = true }.get(view)
        var count = 0
        view.draw(object : Canvas(Bitmap.createBitmap(1080, 2000, Bitmap.Config.ARGB_8888)) {
            override fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: Paint) {
                if (paint === linePaint) {
                    count++
                }
            }
        })
        return count
    }
    
    @Test
    fun `the line is there while the model runs and gives way to the update marker`() {
        assertEquals(0, lines())
        view.llmRunning = true
        assertEquals(1, lines())
        view.spaceUpdateAvailable = true
        assertEquals(0, lines())
        view.spaceUpdateAvailable = false
        assertEquals(1, lines())
        view.llmRunning = false
        assertEquals(0, lines())
    }
}
