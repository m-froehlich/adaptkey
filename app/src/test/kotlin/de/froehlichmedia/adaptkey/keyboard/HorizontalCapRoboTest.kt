// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.view.View
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, real view inflation) for [AdaptKeyboardView]'s horizontal caps - the resolve-time factor functions
 * are private, but [AdaptKeyboardView.glideKeyGeometry] applies the very same per-direction bounds
 * ([AdaptKeyboardView.rightwardOffsetFactorFor] / [AdaptKeyboardView.leftwardOffsetFactorFor] via
 * [OffsetModel.cappedOffsetFor]) to its personal strike points, so the caps are pinned here through
 * that public seam: a letter's learned sideways drift clamps at the isotropic 0.5 (D-712), and `m`'s
 * own D-233 pair stays tighter at 0.25.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HorizontalCapRoboTest {

    private fun newView(): AdaptKeyboardView = AdaptKeyboardView(RuntimeEnvironment.getApplication())

    /**
     * Measures with a real width and lays out, so [AdaptKeyboardView.layoutKeys] fills the key rects
     * the factor functions' live-geometry neighbour check reads - exactly like a real keyboard
     * presentation would (the NumberRowRevealRoboTest precedent).
     */
    private fun layout(view: AdaptKeyboardView) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(TEST_WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, TEST_WIDTH_PX, view.measuredHeight)
    }

    private fun halfWidthOf(view: AdaptKeyboardView, idSuffix: String): Double =
        view.charKeyGeometry().first { it.id.endsWith(idSuffix) }.halfWidth.toDouble()

    @Test
    fun `D-712 an interior letter's learned sideways drift clamps at the isotropic cap`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('g')!!
        val halfWidth = halfWidthOf(view, ":g")

        val model = OffsetModel()
        model.restore(mapOf(KeyboardForm.FULL_WIDTH to mapOf("c:g" to OffsetModel.Stat(50L, offsetX = 2.0, offsetY = 0.0))))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('g')!!
        assertEquals(geometric.x + ISOTROPIC_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `D-233 m's own tighter pair still wins over the isotropic cap`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('m')!!
        val halfWidth = halfWidthOf(view, ":m")

        val model = OffsetModel()
        model.restore(mapOf(KeyboardForm.FULL_WIDTH to mapOf("c:m" to OffsetModel.Stat(50L, offsetX = 2.0, offsetY = 0.0))))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('m')!!
        assertEquals(geometric.x + D233_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `a row-end key without a left neighbour has the isotropic cap leftward`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('q')!!
        val halfWidth = halfWidthOf(view, ":q")

        val model = OffsetModel()
        model.restore(mapOf(KeyboardForm.FULL_WIDTH to mapOf("c:q" to OffsetModel.Stat(50L, offsetX = -2.0, offsetY = 0.0))))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('q')!!
        assertEquals(geometric.x - ISOTROPIC_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `D-039-followup re-scoring a tap uses the caps of the original resolution`() {
        val view = newView()
        layout(view)
        val model = OffsetModel()
        view.typingPattern = TypingPattern.LEFT_INDEX_FINGER
        view.offsetModel = model
        val low = OffsetModel.Stat(50L, offsetX = 0.0, offsetY = 0.5)
        model.restore(mapOf(KeyboardForm.FULL_WIDTH to mapOf("c:e" to low, "c:d" to low)))
        val e = view.charKeyGeometry().first { it.id == "c:e" }
        val d = view.charKeyGeometry().first { it.id == "c:d" }
        // Both keys are hit low, so the e/d border lies 0.3 half-heights below the middle with the caps toward a
        // neighbouring row and 0.5 without; the tap goes in between.
        val y = (e.centerY + d.centerY) / 2f + 0.4f * e.halfHeight

        // Reported as "ich" -> "och": without the caps the same tap goes to another key than the one typed.
        assertEquals("c:e", model.rankedCandidates(view.charKeyGeometry(), e.centerX, y).first().first.id)
        assertEquals("c:d", model.rankedCandidates(view.charResolveCandidates(), e.centerX, y).first().first.id)
    }

    companion object {
        private const val TEST_WIDTH_PX = 1080
        private const val D233_FACTOR = 0.25
        private const val ISOTROPIC_FACTOR = 0.5
    }
}
