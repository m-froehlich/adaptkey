// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.view.View
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.PatternSeed
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, real view inflation) for [AdaptKeyboardView]'s D-649 horizontal cap
 * generalization - the resolve-time factor functions are private, but
 * [AdaptKeyboardView.glideKeyGeometry] applies the very same per-direction bounds
 * ([AdaptKeyboardView.rightwardOffsetFactorFor] / [AdaptKeyboardView.leftwardOffsetFactorFor] via
 * [OffsetModel.cappedMeanOffset]) to its personal strike points, so the caps are pinned here through
 * that public seam: an interior letter's learned sideways drift clamps at the generic 0.3 (D-649's
 * mirror of D-397's vertical generic cap), `m`'s own D-233 pair stays tighter at 0.25, and a row-end
 * key without a neighbour keeps the isotropic 0.5 on the neighbourless side.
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
    fun `D-649 an interior letter's learned sideways drift clamps at the generic horizontal cap`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('g')!!
        val halfWidth = halfWidthOf(view, ":g")

        val model = OffsetModel()
        model.restore(mapOf("c:g" to OffsetModel.Stat(count = 50L, weightSum = 50.0, meanDx = 100.0)))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('g')!!
        assertEquals(geometric.x + GENERIC_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `D-233 m's own tighter pair still wins over the generic horizontal cap`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('m')!!
        val halfWidth = halfWidthOf(view, ":m")

        val model = OffsetModel()
        model.restore(mapOf("c:m" to OffsetModel.Stat(count = 50L, weightSum = 50.0, meanDx = 100.0)))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('m')!!
        assertEquals(geometric.x + D233_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `D-649 a row-end key without a left neighbour keeps the isotropic cap leftward`() {
        val view = newView()
        layout(view)
        val geometric = view.glideKeyGeometry().centerOf('q')!!
        val halfWidth = halfWidthOf(view, ":q")

        val model = OffsetModel()
        model.restore(mapOf("c:q" to OffsetModel.Stat(count = 50L, weightSum = 50.0, meanDx = -100.0)))
        view.offsetModel = model

        val adjusted = view.glideKeyGeometry().centerOf('q')!!
        assertEquals(geometric.x - ISOTROPIC_FACTOR * halfWidth, adjusted.x, 1e-6)
    }

    @Test
    fun `D-039-followup re-scoring an i tap near o keeps i, as the original resolution did`() {
        val view = newView()
        layout(view)
        val model = OffsetModel()
        model.restore(PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, view.seedGeometry(), view.charKeyGeometry()))
        view.typingPattern = TypingPattern.LEFT_INDEX_FINGER
        view.offsetModel = model
        val i = view.charKeyGeometry().first { it.id == "c:i" }
        val o = view.charKeyGeometry().first { it.id == "c:o" }
        // Both keys' seeds sit past either cap leftward, so the i/o border lies 0.3 half-widths left of the middle
        // with the caps and 0.5 without; the tap goes in between (on the reporting device: x=841, logged x=840.2).
        val x = (i.centerX + o.centerX) / 2f - 0.4f * i.halfWidth
        val y = i.centerY

        // Without the caps the same tap goes to "o" - the reported "ich" -> "och".
        assertEquals("c:o", model.rankedCandidates(view.charKeyGeometry(), x, y).first().first.id)
        assertEquals("c:i", model.rankedCandidates(view.charResolveCandidates(), x, y).first().first.id)
    }

    companion object {
        private const val TEST_WIDTH_PX = 1080
        private const val GENERIC_FACTOR = 0.3
        private const val D233_FACTOR = 0.25
        private const val ISOTROPIC_FACTOR = 0.5
    }
}
