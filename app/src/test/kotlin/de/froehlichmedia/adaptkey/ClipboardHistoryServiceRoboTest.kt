// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Looper
import android.os.PersistableBundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.clipboard.ClipboardHistoryStore
import de.froehlichmedia.adaptkey.clipboard.ClipboardPanelView
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.KeyboardHeightPreset
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.settings.SettingsStore
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

/** D-676: what gets into the clipboard history while the keyboard runs, and the panel that shows it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
class ClipboardHistoryServiceRoboTest {
    
    private lateinit var service: AdaptKeyService
    private val clipboard get() = service.getSystemService(ClipboardManager::class.java)
    private val history get() = call("getClipboardHistory") as ClipboardHistoryStore
    private val texts get() = history.entries.map { it.text }
    private val row get() = field("extraRow") as ExtraRowView
    private val panel get() = field("clipboardPanel") as ClipboardPanelView
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        SettingsStore.prefs(service).edit().putBoolean(SettingsStore.KEY_CLIPBOARD_HISTORY, true).commit()
        inject("settings", SettingsStore.load(service))
        inject("languageProfiles", emptyMap<Any, Any>())
        inject("emojiDataset", EmojiDatasetLoader.load(service))
        inject("activeLanguage", Language.ENGLISH)
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore()))
        val root = service.onCreateInputView()
        root.measure(View.MeasureSpec.makeMeasureSpec(411, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        FeatureTipStore.markShown(service, FeatureTipId.CLIPBOARD_HISTORY)
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(name: String, value: Any?) {
        AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    /** Copies [clip] and lets the keyboard notice it, as its listener would. */
    private fun copy(clip: ClipData) {
        clipboard.setPrimaryClip(clip)
        call("refreshClipboardSnapshotAsync")
        (field("clipboardExecutor") as ExecutorService).submit { }.get(10, TimeUnit.SECONDS)
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun copy(text: String) = copy(ClipData.newPlainText("", text))
    
    private fun lines(): List<View> {
        val scroll = panel.getChildAt(1) as ViewGroup
        val list = scroll.getChildAt(0) as LinearLayout
        return (0 until list.childCount).map { list.getChildAt(it) }.filter { it is LinearLayout }
    }
    
    private fun lineTexts() = lines().map { line -> (line as ViewGroup).let { group -> (0 until group.childCount - 1).map { (group.getChildAt(it) as TextView).text.toString() } } }
    
    @Suppress("UNCHECKED_CAST")
    private fun chips() = (field("lastPushedSuggestionItems") as List<SuggestionController.DisplayItem>?).orEmpty()
    
    /** What a tap on the chip does; the tap itself needs an input connection. */
    private fun run(kind: SuggestionController.Kind) {
        assertTrue("$kind is offered", chips().any { it.kind == kind })
        call("runClipAction", kind)
    }
    
    @Test
    fun `a copied text is remembered and brings the button into the row`() {
        assertFalse(row.clipboardButtonVisible)
        copy("A")
        copy("B")
        copy("A")
        assertEquals(listOf("A", "B"), texts)
        assertTrue(row.clipboardButtonVisible)
    }
    
    @Test
    fun `sensitive clips and files stay out`() {
        val secret = ClipData.newPlainText("", "secret")
        secret.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        copy(secret)
        copy(ClipData(ClipDescription("", arrayOf("text/plain")), ClipData.Item(Uri.parse("content://files/1"))))
        assertEquals(emptyList<String>(), texts)
    }
    
    @Test
    fun `a password field keeps the clipboard unread until it is left`() {
        copy("before")
        inject("isFieldActive", true)
        inject("isPasswordField", true)
        copy("in the field")
        assertNull(call("readableClip"))
        assertNull(call("buildClipboardChips"))
        assertEquals(false, field("clipboardPeekAvailable"))
        inject("isFieldActive", false)
        copy("after")
        assertEquals(listOf("after", "before"), texts)
    }
    
    @Test
    fun `a field is active from its start to its end`() {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        service.onStartInput(info, false)
        assertEquals(true, field("isFieldActive"))
        assertEquals(true, field("isPasswordField"))
        service.onFinishInput()
        assertEquals(false, field("isFieldActive"))
    }
    
    @Test
    fun `incognito switched on by the user keeps clips out without a field too`() {
        inject("incognitoSessionOn", true)
        inject("incognitoEffective", true)
        copy("A")
        assertEquals(emptyList<String>(), texts)
        inject("incognitoSessionOn", false)
        copy("B")
        assertEquals("the flag of the field left before does not count", listOf("B"), texts)
    }
    
    @Test
    fun `the panel takes the place of the keys and its button leads back`() {
        copy("  first\n line ")
        call("toggleClipboardPanel")
        assertEquals(InputSurface.CLIPBOARD, field("surface"))
        assertEquals(View.VISIBLE, panel.visibility)
        assertEquals(View.GONE, (field("keyboardView") as View).visibility)
        assertTrue(row.isOpen)
        assertTrue(row.clipboardPanelActive)
        assertEquals(listOf(listOf("first line")), lineTexts())
        call("toggleClipboardPanel")
        assertEquals(View.GONE, panel.visibility)
        assertEquals(View.VISIBLE, (field("keyboardView") as View).visibility)
        assertFalse(row.clipboardPanelActive)
    }
    
    /** The height of the keys, or of the panel in their place, after a layout pass. */
    private fun areaHeight(): Int {
        val root = field("inputWrapper") as View
        root.measure(View.MeasureSpec.makeMeasureSpec(411, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        return (field("keyboardContainer") as View).height
    }
    
    @Test
    fun `the panels are as high as the keys with every number row and key height`() {
        copy("A")
        val keyboard = field("keyboardView") as AdaptKeyboardView
        val heights = HashSet<Int>()
        for (hasNumberRow in listOf(true, false)) {
            for (preset in KeyboardHeightPreset.entries) {
                keyboard.showNumberRow = hasNumberRow
                keyboard.heightPreset = preset
                val expected = areaHeight()
                heights.add(expected)
                call("toggleClipboardPanel")
                assertEquals("history, number row $hasNumberRow, $preset", expected, areaHeight())
                assertEquals(expected, panel.height)
                call("toggleEmojiPanelFromExtraRow")
                assertEquals("emoji, number row $hasNumberRow, $preset", expected, areaHeight())
                assertEquals(expected, (field("emojiPanel") as View).height)
                call("toggleEmojiPanelFromExtraRow")
                assertEquals("back to the keys", expected, areaHeight())
            }
        }
        assertEquals("every combination has a height of its own", 2 * KeyboardHeightPreset.entries.size, heights.size)
    }
    
    @Test
    fun `an open panel follows a change of the key height`() {
        copy("A")
        call("toggleClipboardPanel")
        val before = areaHeight()
        (field("keyboardView") as AdaptKeyboardView).showNumberRow = false
        assertTrue(areaHeight() < before)
    }
    
    @Test
    fun `the emoji panel and the history replace each other`() {
        copy("A")
        call("toggleClipboardPanel")
        call("toggleEmojiPanelFromExtraRow")
        assertEquals(View.GONE, panel.visibility)
        assertEquals(View.VISIBLE, (field("emojiPanel") as View).visibility)
        call("toggleClipboardPanel")
        assertEquals(View.VISIBLE, panel.visibility)
        assertEquals(View.GONE, (field("emojiPanel") as View).visibility)
        assertFalse(row.emojiPanelActive)
    }
    
    @Test
    fun `a long press offers to pin, to unpin and to delete`() {
        copy("A")
        copy("B")
        call("toggleClipboardPanel")
        lines()[1].performLongClick()
        assertTrue("no text of a clip where taps are logged", chips().all { it.word.isEmpty() })
        run(SuggestionController.Kind.CLIP_PIN)
        assertEquals(listOf(listOf("📌", "A"), listOf("B")), lineTexts())
        assertFalse(chips().any { it.kind == SuggestionController.Kind.CLIP_DELETE })
        lines()[0].performLongClick()
        run(SuggestionController.Kind.CLIP_UNPIN)
        assertFalse(history.entries.any { it.isPinned })
        lines()[0].performLongClick()
        run(SuggestionController.Kind.CLIP_DELETE)
        assertEquals(listOf("B"), texts)
    }
    
    @Test
    fun `clearing asks first and leaves the pinned texts`() {
        copy("A")
        copy("B")
        history.pin("A")
        call("toggleClipboardPanel")
        val clear = (panel.getChildAt(0) as ViewGroup).getChildAt(1)
        clear.performClick()
        assertEquals(listOf("A", "B"), texts)
        run(SuggestionController.Kind.CLIP_CLEAR)
        assertEquals(listOf("A"), texts)
        assertEquals(View.INVISIBLE, clear.visibility)
    }
    
    @Test
    fun `closing the panel withdraws the actions`() {
        copy("A")
        call("toggleClipboardPanel")
        lines()[0].performLongClick()
        call("toggleClipboardPanel")
        assertNull(field("pendingClipAction"))
        assertTrue(chips().isEmpty())
    }
    
    @Test
    fun `the button stays while the emptied panel is open and goes with it`() {
        copy("A")
        call("toggleClipboardPanel")
        lines()[0].performLongClick()
        run(SuggestionController.Kind.CLIP_DELETE)
        assertTrue(row.clipboardButtonVisible)
        call("toggleClipboardPanel")
        assertFalse(row.clipboardButtonVisible)
    }
    
    @Test
    fun `switching the history off closes the panel and forgets everything`() {
        copy("A")
        call("toggleClipboardPanel")
        SettingsStore.prefs(service).edit().putBoolean(SettingsStore.KEY_CLIPBOARD_HISTORY, false).commit()
        inject("settings", SettingsStore.load(service))
        call("applySettings")
        assertEquals(InputSurface.LETTERS, field("surface"))
        assertEquals(emptyList<String>(), texts)
        assertFalse(row.clipboardButtonVisible)
        copy("B")
        assertEquals(emptyList<String>(), texts)
    }
    
    private class Editor : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        
        var pastes = 0
        
        override fun performContextMenuAction(id: Int): Boolean {
            if (id == android.R.id.paste) {
                pastes++
            }
            return true
        }
    }
    
    private fun openEditor(): Editor {
        val editor = Editor()
        InputMethodService::class.java.getDeclaredField("mStartedInputConnection").apply { isAccessible = true }.set(service, editor)
        return editor
    }
    
    @Test
    fun `the current clip goes through the app's own paste, an older one is written`() {
        val editor = openEditor()
        copy("older\nlines")
        copy("current")
        call("toggleClipboardPanel")
        lines()[0].performClick()
        assertEquals(1, editor.pastes)
        assertEquals("", editor.editable.toString())
        assertEquals("a paste leads back to the keys", InputSurface.LETTERS, field("surface"))
        call("toggleClipboardPanel")
        lines()[1].performClick()
        assertEquals(1, editor.pastes)
        assertEquals("older\nlines", editor.editable.toString())
        assertEquals("a paste does not change the order", listOf("current", "older\nlines"), texts)
    }
    
    @Test
    fun `in a password field the history writes without reading the clipboard`() {
        val editor = openEditor()
        copy("A")
        inject("isFieldActive", true)
        inject("isPasswordField", true)
        call("toggleClipboardPanel")
        lines()[0].performClick()
        assertEquals(0, editor.pastes)
        assertEquals("A", editor.editable.toString())
    }
    
    @Test
    fun `the tip shows at the first opening and gives way to the actions`() {
        FeatureTipStore.resetAll(service)
        copy("A")
        call("toggleClipboardPanel")
        assertEquals(listOf(SuggestionController.Kind.FEATURE_TIP), chips().map { it.kind })
        lines()[0].performLongClick()
        assertEquals(listOf(SuggestionController.Kind.CLIP_PIN, SuggestionController.Kind.CLIP_DELETE), chips().map { it.kind })
    }
}
