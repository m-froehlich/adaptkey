// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.Selection
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.SurroundingText
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.glide.GlidePoint
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.ExecutorService

/**
 * D-699: Shift for a selection is derived as if the selected text were gone, in the real service. The main looper's clock only
 * moves when a test says so, so "faster than the debounce" is exact and not a matter of timing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SelectionShiftRoboTest {
    
    /** Tells its text with positions, as a real text field does. */
    private class Editor : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        
        override fun getSurroundingText(before: Int, after: Int, flags: Int): SurroundingText {
            val start = Selection.getSelectionStart(editable)
            val end = Selection.getSelectionEnd(editable)
            val from = (start - before).coerceAtLeast(0)
            return SurroundingText(editable!!.substring(from, (end + after).coerceAtMost(editable!!.length)), start - from, end - from, from)
        }
        
        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText = ExtractedText().apply {
            text = editable.toString()
            selectionStart = Selection.getSelectionStart(editable)
            selectionEnd = Selection.getSelectionEnd(editable)
        }
    }
    
    private lateinit var service: AdaptKeyService
    private lateinit var view: AdaptKeyboardView
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        val store = InMemoryDictionaryStore()
        listOf("hell", "hello").forEach { store.putWord(WordEntry(it, 1000L)) }
        inject(AdaptKeyService::class.java, "languageProfiles", emptyMap<Any, Any>())
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        call("installStores", mapOf(Language.ENGLISH to store))
        val root = service.onCreateInputView()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        view = field("keyboardView") as AdaptKeyboardView
        connection = Editor()
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        // The test clock starts near zero, where the very first Shift press would pass for the second one of a double tap.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(owner: Class<*>, name: String, value: Any) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any?) {
        AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    private fun text(): String = connection.editable.toString()
    
    private fun debounce() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150))
    
    /** Reports the current selection back, as the editor does. */
    private fun echo() {
        val start = Selection.getSelectionStart(connection.editable)
        val end = Selection.getSelectionEnd(connection.editable)
        val composingStart = BaseInputConnection.getComposingSpanStart(connection.editable!!)
        val composingEnd = BaseInputConnection.getComposingSpanEnd(connection.editable!!)
        service.onUpdateSelection(0, 0, start, end, composingStart, composingEnd)
    }
    
    private fun select(start: Int, end: Int) {
        connection.setSelection(start, end)
        echo()
    }
    
    /** Fills the field with [marked], the selection being the part between the two bars, and leaves Shift at [staleShift]. */
    private fun given(marked: String, staleShift: Boolean) {
        val start = marked.indexOf('|')
        val end = marked.lastIndexOf('|') - 1
        connection.commitText(marked.replace("|", ""), 1)
        view.shifted = staleShift
        select(start, end)
    }
    
    private fun press(code: KeyCode, char: Char? = null) {
        call("handleKey", Key(char?.toString() ?: "", code, char), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
    }
    
    private fun type(text: String) {
        for (char in text) {
            press(KeyCode.CHAR, char)
            echo()
        }
    }
    
    @Test
    fun `a selection at the start of the text arms Shift`() {
        given("|Haus| am See", staleShift = false)
        debounce()
        assertTrue(view.shifted)
        type("boot")
        assertEquals("Boot am See", text())
    }
    
    @Test
    fun `a selection at the start of a later sentence arms Shift`() {
        given("Ende. |Haus| am See", staleShift = false)
        debounce()
        assertTrue(view.shifted)
    }
    
    @Test
    fun `a selection in the middle of a sentence disarms Shift, whatever the selected word looks like`() {
        given("Das |Haus| am See", staleShift = true)
        debounce()
        assertFalse(view.shifted)
        type("boot")
        assertEquals("Das boot am See", text())
    }
    
    @Test
    fun `a letter faster than the debounce gets the same answer`() {
        given("Das |Haus| am See", staleShift = true)
        type("b")
        assertEquals("Das b am See", text())
    }
    
    @Test
    fun `dragging the start of the selection derives Shift again`() {
        given("Das |Haus| am See", staleShift = false)
        debounce()
        assertFalse(view.shifted)
        select(0, 8)
        debounce()
        assertTrue(view.shifted)
    }
    
    @Test
    fun `Shift leaves the selected text alone and wins over the derivation`() {
        given("Das |haus| am See", staleShift = false)
        debounce()
        press(KeyCode.SHIFT)
        assertEquals("Das haus am See", text())
        assertTrue(view.shifted)
        // Dragging the other end keeps the position the press was made for.
        select(4, 11)
        debounce()
        assertTrue(view.shifted)
        type("b")
        assertEquals("Das B See", text())
    }
    
    @Test
    fun `Shift pressed before the derivation ran wins too`() {
        given("Das |haus| am See", staleShift = false)
        press(KeyCode.SHIFT)
        type("b")
        assertEquals("Das B am See", text())
    }
    
    @Test
    fun `text directly behind a full stop is replaced without a capital and without a space`() {
        given("example.|de| ist", staleShift = true)
        debounce()
        assertFalse(view.shifted)
        type("com")
        assertEquals("example.com ist", text())
    }
    
    @Test
    fun `text behind an abbreviation is replaced without a space`() {
        given("wie z.|B| hier", staleShift = false)
        type("x")
        assertEquals("wie z.x hier", text())
    }
    
    @Test
    fun `selecting the word being typed derives Shift, and so does dragging on from there`() {
        type("das haus")
        select(4, 8)
        debounce()
        assertFalse(view.shifted)
        select(0, 8)
        debounce()
        assertTrue(view.shifted)
    }
    
    @Test
    fun `a caret that moved into a word right before the selection does not take that word`() {
        connection.commitText("Hausboot", 1)
        select(4, 4)
        select(4, 8)
        debounce()
        assertEquals("", field("composing").toString())
        type("t")
        assertEquals("Haust", text())
    }
    
    @Test
    fun `a letter from a long press replaces only the selection`() {
        given("Das |Haus|boot", staleShift = true)
        call("appendLongPressLetter", connection as InputConnection, "ä")
        assertEquals("Das äboot", text())
    }
    
    @Test
    fun `a glide stroke replaces only the selected part of a word`() {
        given("Das |Haus|boot", staleShift = true)
        val centers = "helo".map { view.glideKeyGeometry().centerOf(it)!! }
        val stroke = centers.zipWithNext().flatMap { (a, b) ->
            (0..10).map { GlidePoint(a.x + (b.x - a.x) * it / 10, a.y + (b.y - a.y) * it / 10) }
        }
        view.onGlideListener!!.onGlideStrokeStarted()
        view.onGlideListener!!.onGlideReleased(stroke, "helo")
        (field("glideExecutor") as ExecutorService).submit {}.get()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Das helloboot", text())
    }
}
