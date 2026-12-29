// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.PatternSeed
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Robolectric test (JVM, real view and touch events) for D-702: the sticky zone of Backspace and what the touch model
 * learns from redirected and corrected taps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StickyBackspaceRoboTest {

    private lateinit var view: AdaptKeyboardView
    private lateinit var model: OffsetModel
    private val typed = ArrayList<String>()

    @Before
    fun setUp() {
        view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
        view.apostropheKeyMode = ApostropheKeyMode.ALL
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, 1080, view.measuredHeight)
        model = OffsetModel()
        model.restore(PatternSeed.seed(TypingPattern.LEFT_INDEX_FINGER, view.seedGeometry(), view.charKeyGeometry()))
        view.typingPattern = TypingPattern.LEFT_INDEX_FINGER
        view.offsetModel = model
        view.onKeyListener = AdaptKeyboardView.OnKeyListener { key, _, _, _, _ -> typed.add(key.id) }
    }

    /**
     * Taps a key.
     *
     * @param id the id of the key
     * @param depth how far down the key, from 0 (top edge) to 1 (bottom edge)
     * @param pauseMs the time since the previous tap
     */
    private fun tap(id: String, depth: Float = 0.5f, pauseMs: Long = 200L) {
        val key = view.seedGeometry().first { it.id == id }
        val y = key.centerY + key.halfHeight * (2f * depth - 1f)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(pauseMs))
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, key.centerX, y, 0)
            view.onTouchEvent(event)
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun count(id: String): Long = model.statFor(id)!!.count

    @Test
    fun `the reported sequence types the l instead of deleting once more`() {
        tap("c:'")
        tap("DELETE")
        tap("c:l", depth = 0.56f)

        assertEquals(listOf("c:'", "DELETE", "c:l"), typed)
    }

    @Test
    fun `a tap low on l stays a Backspace within a fast series`() {
        repeat(5) { tap("DELETE") }
        tap("c:l", depth = 0.7f)
        tap("DELETE")

        assertEquals(List(7) { "DELETE" }, typed)
    }

    @Test
    fun `typing on after a fast series gets through without a pause`() {
        repeat(7) { tap("DELETE") }
        typed.clear()
        repeat(3) { tap("c:l", depth = 0.8f) }

        assertEquals(listOf("DELETE", "DELETE", "c:l"), typed)
    }

    @Test
    fun `Enter is guarded right after the first Backspace, but only once`() {
        tap("DELETE")
        tap("ENTER", depth = 0.1f)
        tap("ENTER", depth = 0.1f)

        assertEquals(listOf("DELETE", "DELETE", "ENTER"), typed)
    }

    @Test
    fun `the switch turns the zone off`() {
        view.backspaceStickyEnabled = false
        repeat(5) { tap("DELETE") }
        tap("c:l", depth = 0.7f)

        assertEquals("c:l", typed.last())
    }

    @Test
    fun `a redirected tap is not learned`() {
        repeat(5) { tap("DELETE") }
        val deletes = count("DELETE")
        val ls = count("c:l")
        tap("c:l", depth = 0.7f)

        assertEquals("DELETE", typed.last())
        assertEquals(deletes, count("DELETE"))
        assertEquals(ls, count("c:l"))
    }

    @Test
    fun `a mistap corrected at once is unlearned, the correcting tap stays`() {
        val apostrophes = count("c:'")
        val ls = count("c:l")
        tap("c:'", depth = 0.9f)
        assertEquals(apostrophes + 1, count("c:'"))
        tap("DELETE")
        tap("c:l")

        assertEquals(apostrophes, count("c:'"))
        assertEquals(ls + 1, count("c:l"))
    }

    @Test
    fun `replacing a character by a distant one unlearns nothing`() {
        val apostrophes = count("c:'")
        tap("c:'")
        tap("DELETE")
        tap("c:a")

        assertEquals(apostrophes + 1, count("c:'"))
    }

    @Test
    fun `nothing is unlearned for a tap that was never learned`() {
        val apostrophes = count("c:'")
        view.touchLearningEnabled = false
        tap("c:'")
        tap("DELETE")
        tap("c:l")

        assertEquals(apostrophes, count("c:'"))
    }
}
