// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.InputType
import android.text.Selection
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.SurroundingText
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.OffsetModel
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

/** D-731: fields that take the text as typed get no space and no capital of their own, in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VerbatimFieldRoboTest {
    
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
    
    private val german = InMemoryDictionaryStore()
    private val english = InMemoryDictionaryStore()
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        for (word in listOf("ich", "wohne", "hier", "der", "und", "adresse", "trogata")) {
            german.putWord(WordEntry(word, 5000L, setOf(PartOfSpeech.OTHER)))
        }
        // Their tips would take over the bar.
        FeatureTipStore.markShown(service, FeatureTipId.RECLAIM_CASE)
        inject(AdaptKeyService::class.java, "languageProfiles", LanguageProfileLoader.loadProfiles(service))
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        // Without it nothing is corrected from where the taps landed.
        inject(AdaptKeyService::class.java, "offsetModel", OffsetModel())
        ActiveLanguageStore.save(service, Language.GERMAN, explicit = false)
        call("installStores", mapOf(Language.ENGLISH to english, Language.GERMAN to german))
        val root = service.onCreateInputView()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        connection = Editor()
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        enter()
    }
    
    private fun enter(inputType: Int = TEXT, app: String = "test.app", id: Int = 0, restarting: Boolean = false) {
        if (!restarting) {
            connection.editable!!.clear()
        }
        val info = EditorInfo()
        info.packageName = app
        info.fieldId = id
        info.inputType = inputType
        service.onStartInput(info, restarting)
        if (!restarting) {
            // What the start of the input view does.
            call("armShiftForNextWord", connection)
            call("showFieldModeButtons")
        }
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(owner: Class<*>, name: String, value: Any) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any?): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    /** Types [text], hitting every key a little right of its centre, so that the key to the right is the second choice. */
    private fun type(text: String) {
        val keys = (field("keyboardView") as AdaptKeyboardView).charResolveCandidates().associateBy { it.id }
        for (char in text) {
            val key = if (char == ' ') Key(" ", KeyCode.SPACE) else Key(char.toString(), KeyCode.CHAR, char)
            val geometry = keys["c:${char.lowercaseChar()}"]
            val x = geometry?.let { it.centerX + it.halfWidth * 0.5f } ?: 0f
            call("handleKey", key, x, geometry?.centerY ?: 0f, AmbiguityResult(TapAmbiguity.NONE), null)
            val caret = Selection.getSelectionEnd(connection.editable)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        }
        repeat(4) {
            for (executor in listOf("suggestExecutor", "expensiveSuggestionExecutor")) {
                (field(executor) as ExecutorService).submit {}.get()
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        }
    }
    
    private fun text() = connection.editable.toString()
    
    private fun tap(code: KeyCode) {
        call("handleKey", Key("", code), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
        val caret = Selection.getSelectionEnd(connection.editable)
        service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    private val keyboard get() = field("keyboardView") as AdaptKeyboardView
    
    private val verbatim = listOf(
        InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
    ).map { InputType.TYPE_CLASS_TEXT or it }
    
    @Test
    fun `a mark owes no space`() {
        for (inputType in verbatim) {
            enter(inputType)
            type("a,b z.b,c")
            assertEquals("$inputType", "a,b z.b,c", text())
            call("commitEmoji", "😊")
            type(",")
            call("commitEmoji", "😊")
            assertEquals("$inputType", "a,b z.b,c😊,😊", text())
        }
    }
    
    @Test
    fun `a capital in front of a hyphen brings no other one`() {
        for (inputType in verbatim) {
            enter(inputType)
            type("a X-foo-bar")
            assertEquals("$inputType", "a X-foo-bar", text())
        }
    }
    
    @Test
    fun `the login mode switched on by hand does the same`() {
        call("toggleCredentialMode")
        assertFalse(keyboard.shifted)
        type("a X-foo,bar")
        assertEquals("a X-foo,bar", text())
    }
    
    @Test
    fun `switching a mode takes an automatic capital along but not a Shift tapped by hand`() {
        assertTrue(keyboard.shifted)
        call("toggleCredentialMode")
        assertFalse(keyboard.shifted)
        call("toggleCredentialMode")
        assertTrue(keyboard.shifted)
        enter(verbatim.first())
        assertFalse(keyboard.shifted)
        tap(KeyCode.SHIFT)
        call("toggleUrlMode")
        call("toggleUrlMode")
        assertTrue(keyboard.shifted)
    }
    
    @Test
    fun `a deleted capital still comes back`() {
        enter(verbatim.first())
        type("F")
        tap(KeyCode.DELETE)
        assertTrue(keyboard.shifted)
    }
    
    @Test
    fun `a Shift tapped by hand still works behind the hyphen`() {
        enter(verbatim.first())
        type("a X-")
        tap(KeyCode.SHIFT)
        assertTrue(keyboard.shifted)
        type("foo")
        assertEquals("a X-Foo", text())
    }
    
    @Test
    fun `ordinary text keeps both`() {
        type("und,hier")
        assertEquals("Und, hier", text())
        enter()
        type("und X-foo")
        assertEquals("Und X-Foo", text())
    }
    
    private companion object {
        
        const val TEXT = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }
}
