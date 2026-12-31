// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.glide.GlidePoint
import de.froehlichmedia.adaptkey.glide.GlideRecognizer
import de.froehlichmedia.adaptkey.glide.GlideTrace
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** D-716: taps, touch zones and strokes on a wide keyboard, with one pixel per dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-mdpi")
class WideKeyboardRoboTest {
    
    private val typed = ArrayList<String>()
    private val model = OffsetModel()
    
    private fun layOut(view: AdaptKeyboardView, width: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, width, view.measuredHeight)
    }
    
    private fun keyboard(width: Int, pattern: TypingPattern, mode: SplitMode? = SplitMode.AUTOMATIC): AdaptKeyboardView {
        val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
        view.splitMode = mode
        view.typingPattern = pattern
        view.offsetModel = model
        view.onKeyListener = AdaptKeyboardView.OnKeyListener { key, _, _, _, _ -> typed.add(key.id) }
        layOut(view, width)
        return view
    }
    
    /** What is typed by a tap. */
    private fun tap(view: AdaptKeyboardView, x: Float, y: Float): List<String> {
        typed.clear()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, x, y, 0)
            view.onTouchEvent(event)
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idle()
        return typed.toList()
    }
    
    private fun letter(view: AdaptKeyboardView, c: Char) = view.charKeyGeometry().first { it.id == "c:$c" }
    
    @Test
    fun `a tap in a dead strip or beside the keyboard types nothing`() {
        val split = keyboard(800, TypingPattern.TWO_THUMBS)
        val t = letter(split, 't')
        val field = KeyboardArrangement.of(800f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC).block!!
        assertEquals(listOf("c:t"), tap(split, t.centerX + t.halfWidth + 3f, t.centerY))
        assertEquals(emptyList<String>(), tap(split, (t.centerX + t.halfWidth + field.left + 5f) / 2, t.centerY))
        assertEquals(listOf("c:1@block"), tap(split, field.left + 7f, t.centerY))
        val h = letter(split, 'h')
        assertEquals("the room left of h", emptyList<String>(), tap(split, h.centerX - 2 * h.halfWidth, h.centerY))
        
        val narrow = keyboard(1280, TypingPattern.LEFT_INDEX_FINGER)
        assertEquals(emptyList<String>(), tap(narrow, 1100f, 100f))
        assertEquals(listOf("c:p"), tap(narrow, letter(narrow, 'p').centerX, letter(narrow, 'p').centerY))
    }
    
    @Test
    fun `both space bars type a space and learn nothing wrong`() {
        val view = keyboard(800, TypingPattern.TWO_THUMBS)
        val y = letter(view, '.').centerY
        assertEquals(listOf("SPACE"), tap(view, letter(view, ',').let { it.centerX + it.halfWidth + 40f }, y))
        assertEquals(listOf("SPACE@right"), tap(view, letter(view, '.').let { it.centerX - it.halfWidth - 40f }, y))
    }
    
    @Test
    fun `block keys and letters keep their taps apart in the touch model`() {
        val view = keyboard(800, TypingPattern.TWO_THUMBS)
        val block = KeyboardArrangement.of(800f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC).block!!
        val period = letter(view, '.')
        assertEquals(listOf("c:."), tap(view, period.centerX, period.centerY))
        assertEquals(listOf("c:.@block"), tap(view, block.left + 30f, period.centerY))
        assertEquals(1L, model.snapshot().getValue(KeyboardForm.SPLIT).getValue("c:.").count)
        assertEquals(1L, model.snapshot().getValue(KeyboardForm.SPLIT).getValue("c:.@block").count)
        assertTrue(model.snapshot().getValue(KeyboardForm.FULL_WIDTH).isEmpty())
    }
    
    @Test
    fun `a digit beside Backspace is not taken for a further Backspace`() {
        val view = keyboard(800, TypingPattern.LEFT_INDEX_FINGER)
        val delete = view.deleteKeyGeometry()!!
        repeat(5) { tap(view, delete.centerX, delete.centerY) }
        val block = KeyboardArrangement.of(800f, TypingPattern.LEFT_INDEX_FINGER, SplitMode.AUTOMATIC).block!!
        typed.clear()
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            view.onTouchEvent(MotionEvent.obtain(now, now, action, block.left + 8f, delete.centerY, 0))
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("c:7@block"), typed)
    }
    
    @Test
    fun `the letters have the same touch zones on either side, with the block left out`() {
        val ids = "qtpahmy".map { "c:$it" }
        keyboard(1280, TypingPattern.RIGHT_INDEX_FINGER)
        val atTheRight = ids.map { model.seedFor(it)!! }
        assertNull(model.seedFor("c:5@block"))
        // The same letters without a block and without room beside them.
        val alone = keyboard(600, TypingPattern.RIGHT_INDEX_FINGER, mode = null)
        alone.showNumberRow = false
        layOut(alone, 600)
        for ((id, seed) in ids.zip(atTheRight)) {
            val expected = model.seedFor(id)!!
            assertEquals(id, expected.meanDx, seed.meanDx, 0.01)
            assertEquals(id, expected.stdDevX, seed.stdDevX, 0.01)
        }
    }
    
    @Test
    fun `the form follows typing style, setting and width`() {
        val view = keyboard(800, TypingPattern.TWO_THUMBS)
        assertEquals(KeyboardForm.SPLIT, model.form)
        view.typingPattern = TypingPattern.LEFT_INDEX_FINGER
        assertEquals(KeyboardForm.NARROW, model.form)
        view.splitMode = SplitMode.ALWAYS
        assertEquals(KeyboardForm.SPLIT, model.form)
        layOut(view, 400)
        assertEquals(KeyboardForm.FULL_WIDTH, model.form)
        assertTrue("the number row is back", view.charKeyGeometry().any { it.id == "c:1" })
        view.switchPage(InputSurface.SYMBOLS)
        assertNull(model.form)
    }
    
    @Test
    fun `the keys of a phone are the same as without the wide forms`() {
        val with = keyboard(411, TypingPattern.TWO_THUMBS).seedGeometry()
        assertEquals(keyboard(411, TypingPattern.TWO_THUMBS, mode = null).seedGeometry(), with)
    }
    
    @Test
    fun `the symbol pages keep to the middle of a wide screen`() {
        val view = keyboard(1280, TypingPattern.TWO_THUMBS)
        view.switchPage(InputSurface.SYMBOLS)
        layOut(view, 1280)
        val keys = view.charKeyGeometry()
        assertEquals(245f + 5f, keys.minOf { it.centerX - it.halfWidth }, 0.1f)
        assertEquals(emptyList<String>(), tap(view, 100f, 100f))
        assertEquals(1, tap(view, 640f, 100f).size)
    }
    
    @Test
    fun `a stroke across the number field still finds its word`() {
        val store = InMemoryDictionaryStore()
        listOf("hallo", "danke", "schule", "wasser", "haus", "arbeit", "halle", "hase", "dank", "warte", "schuh", "tag", "zeit").forEach { store.putWord(WordEntry(it, 3000L)) }
        for (width in listOf(600, 800, 1280)) {
            val geometry = keyboard(width, TypingPattern.LEFT_INDEX_FINGER, SplitMode.ALWAYS).glideKeyGeometry()
            val recognizer = GlideRecognizer(store, geometry, Umlaut)
            for (word in listOf("hallo", "danke", "schule", "haus", "arbeit", "zeit")) {
                val centers = word.map { geometry.centerOf(it)!! }
                val points = centers.zipWithNext().flatMap { (a, b) ->
                    (0..20).map { GlidePoint(a.x + (b.x - a.x) * it / 20 + (it % 3 - 1) * 4, a.y + (b.y - a.y) * it / 20 + (it % 5 - 2) * 2) }
                }
                val found = recognizer.candidates(assertNotNullTrace(points), maxCount = 5)
                assertEquals("$width: ${found.map { it.word }}", word, found.firstOrNull()?.word)
            }
        }
    }
    
    private fun assertNotNullTrace(points: List<GlidePoint>): GlideTrace {
        val trace = GlideTrace.resample(points)
        assertNotNull(trace)
        return trace!!
    }
}
