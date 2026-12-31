// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.BlockBarView
import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-716: the rows above the keys of a wide keyboard, in the real input view of a phone held sideways, with one pixel per dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h360dp-land-mdpi")
class WideKeyboardServiceRoboTest {
    
    private lateinit var service: AdaptKeyService
    private lateinit var window: View
    private lateinit var connection: BaseInputConnection
    
    private fun open(pattern: TypingPattern) {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        inject(AdaptKeyService::class.java, "languageProfiles", emptyMap<Any, Any>())
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        inject(AdaptKeyService::class.java, "offsetModelPattern", pattern)
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore()))
        window = service.onCreateInputView()
        connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), true)
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        layOut()
    }
    
    private fun layOut() {
        window.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY))
        window.layout(0, 0, 800, 360)
    }
    
    private fun inject(owner: Class<*>, name: String, value: Any) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun view(name: String) = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service) as View
    
    private fun call(name: String, vararg args: Any) {
        AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(service, *args)
    }
    
    private val blockBar get() = view("blockBar") as BlockBarView
    
    private fun letters() = (view("keyboardView") as AdaptKeyboardView).charKeyGeometry().filter { it.id.removePrefix("c:").single().isLetter() }
    
    @Test
    fun `the suggestion bar lies above the letters, at either hand`() {
        for (pattern in listOf(TypingPattern.LEFT_INDEX_FINGER, TypingPattern.RIGHT_INDEX_FINGER)) {
            open(pattern)
            val bar = view("suggestionRow")
            assertEquals("$pattern", letters().minOf { it.centerX - it.halfWidth } - 5f, bar.left.toFloat(), 1f)
            assertEquals("$pattern", letters().maxOf { it.centerX + it.halfWidth } + 5f, bar.right.toFloat(), 1f)
            assertEquals(View.VISIBLE, blockBar.visibility)
            assertTrue("$pattern", if (pattern == TypingPattern.LEFT_INDEX_FINGER) blockBar.left >= bar.right else blockBar.right <= bar.left)
        }
    }
    
    @Test
    fun `the split keyboard has the bar across the whole width and nothing beside it`() {
        open(TypingPattern.TWO_THUMBS)
        assertEquals(0, view("suggestionRow").left)
        assertEquals(800, view("suggestionRow").right)
        assertEquals(View.GONE, blockBar.visibility)
    }
    
    @Test
    fun `the app keeps room above the keyboard and is never hidden`() {
        open(TypingPattern.TWO_THUMBS)
        assertFalse(service.onEvaluateFullscreenMode())
        assertEquals(360 - 44 - (4 * 40 + 5 + 7), view("inputRoot").top)
    }
    
    @Test
    fun `the keys beside the bar write their character`() {
        open(TypingPattern.LEFT_INDEX_FINGER)
        for (index in 0 until blockBar.childCount) {
            blockBar.getChildAt(index).performClick()
        }
        assertEquals(":-/", connection.editable.toString())
    }
    
    @Test
    fun `the keys beside the bar go while a panel covers the keyboard`() {
        open(TypingPattern.LEFT_INDEX_FINGER)
        call("setSurface", InputSurface.EMOJI, true, 1)
        layOut()
        assertEquals(View.GONE, blockBar.visibility)
        assertEquals("the panel takes the whole width", 800, (view("keyboardContainer") as ViewGroup).width)
        call("setSurface", InputSurface.LETTERS, true, 1)
        layOut()
        assertEquals(View.VISIBLE, blockBar.visibility)
    }
}
