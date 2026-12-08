// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Checks that [AdaptKeyboardView.showAltHints] really gates every corner glyph drawn by drawKeys
 * (right/left hints, the more-alternatives triangle, the sign-flip glyph) and leaves the keys' long-press
 * data untouched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyCornerHintsDrawRoboTest {
    
    /** Records the text of every drawText call made with one of [cornerPaints]. */
    private class CornerRecordingCanvas(private val cornerPaints: Set<Paint>) :
        Canvas(Bitmap.createBitmap(TEST_WIDTH_PX, 2000, Bitmap.Config.ARGB_8888)) {
        val corners = ArrayList<String>()
        
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            if (paint in cornerPaints) corners += text
            super.drawText(text, x, y, paint)
        }
    }
    
    private fun privateField(view: AdaptKeyboardView, name: String): Any =
        AdaptKeyboardView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(view)!!
    
    private fun newView(): AdaptKeyboardView = AdaptKeyboardView(RuntimeEnvironment.getApplication()).apply {
        // Number row off, as the digit corner hints (if enabled) then sit on the top letter row.
        showNumberRow = false
    }
    
    private fun layout(view: AdaptKeyboardView) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(TEST_WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, TEST_WIDTH_PX, view.measuredHeight)
    }
    
    /** Corner glyphs drawn across the letters surface and both symbol pages (page 1 is the calculator). */
    private fun drawnCorners(view: AdaptKeyboardView): List<String> {
        val paints = setOf(privateField(view, "hintPaint") as Paint, privateField(view, "leftHintPaint") as Paint)
        val out = ArrayList<String>()
        fun drawOnce() {
            layout(view)
            val canvas = CornerRecordingCanvas(paints)
            view.draw(canvas)
            out += canvas.corners
        }
        view.surface = InputSurface.LETTERS
        drawOnce()
        view.surface = InputSurface.SYMBOLS
        for (page in 1..2) {
            view.symbolPage = page
            drawOnce()
        }
        view.surface = InputSurface.LETTERS
        return out
    }
    
    @Suppress("UNCHECKED_CAST")
    private fun longPressData(view: AdaptKeyboardView): List<Triple<String?, String?, List<String>>> {
        layout(view)
        return (privateField(view, "keyRects") as List<Pair<Key, *>>).map { (key, _) ->
            Triple(key.hint, key.leftHint, key.alternatives)
        }
    }
    
    @Test
    fun `corner glyphs are drawn by default`() {
        val corners = drawnCorners(newView())
        assertTrue("expected corner hints on the letters surface, got $corners", corners.size > 2)
        assertTrue("expected the more-alternatives triangle, got $corners", "◢" in corners)
        assertTrue("expected the calculator sign-flip glyph, got $corners", "±" in corners)
    }
    
    @Test
    fun `showAltHints off draws no corner glyph at all`() {
        val view = newView()
        view.showAltHints = false
        assertEquals(emptyList<String>(), drawnCorners(view))
    }
    
    @Test
    fun `showAltHints leaves the long-press data untouched`() {
        val view = newView()
        val before = longPressData(view)
        view.showAltHints = false
        assertEquals(before, longPressData(view))
        assertTrue(before.any { it.third.isNotEmpty() })
    }
    
    companion object {
        private const val TEST_WIDTH_PX = 1080
    }
}
