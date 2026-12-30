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
import de.froehlichmedia.adaptkey.credential.CredentialStore
import de.froehlichmedia.adaptkey.credential.LoginFieldKind
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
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

/**
 * D-700: an e-mail address typed in a field that is not declared as one, in the real service.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmailAddressRoboTest {
    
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
    private lateinit var store: InMemoryDictionaryStore
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        store = InMemoryDictionaryStore()
        listOf("hello", "write", "me", "froehlich", "max", "week").forEach { store.putWord(WordEntry(it, 1000L)) }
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
    
    private fun press(code: KeyCode, char: Char? = null) {
        call("handleKey", Key(char?.toString() ?: "", code, char), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
    }
    
    private fun type(text: String) {
        for (char in text) {
            if (char == ' ') press(KeyCode.SPACE) else press(KeyCode.CHAR, char)
            echo()
        }
    }
    
    /** Enters an empty field. */
    private fun enter(inputType: Int, imeOptions: Int = 0) {
        val info = EditorInfo()
        info.packageName = "test.app"
        info.inputType = inputType
        info.imeOptions = imeOptions
        service.onStartInput(info, false)
        call("armShiftForNextWord", connection)
        debounce()
    }
    
    private fun chips(): List<SuggestionController.DisplayItem> =
        (field("lastPushedSuggestionItems") as List<*>?).orEmpty().map { it as SuggestionController.DisplayItem }
    
    private fun addresses(): List<String> = chips().filter { it.kind == SuggestionController.Kind.CREDENTIAL }.map { it.word }
    
    private fun assertNothingLearned(vararg words: String) {
        (field("dictionaryWriter")!!).let { writer -> writer.javaClass.getMethod("awaitIdle").invoke(writer) }
        for (word in words) {
            assertEquals(word, 0, PendingLearnStore.count(service, word))
            assertEquals(word, null, store.learnedFrequencyOf(word))
        }
        assertEquals(emptyList<WordEntry>(), store.learnedWords())
    }
    
    @Test
    fun `an address in a text is neither changed nor learned`() {
        enter(MULTI_LINE)
        type("write me froelich@weeek.max ")
        assertEquals("Write me froelich@weeek.max ", text())
        assertEquals(0, PendingLearnStore.count(service, "froelich"))
        assertEquals(0, PendingLearnStore.count(service, "weeek"))
        assertEquals(null, field("previousWord"))
        assertFalse(view.shifted)
    }
    
    @Test
    fun `the same word without an address is still corrected`() {
        enter(MULTI_LINE)
        type("write me froelich ")
        assertEquals("Write me froehlich ", text())
    }
    
    @Test
    fun `the local part of a single-line field is restored with its learning`() {
        enter(SINGLE_LINE)
        type("eva.mustermann")
        assertEquals("Eva. Mustermann", text())
        type("@web.de")
        assertEquals("eva.mustermann@web.de", text())
        assertNothingLearned("eva", "mustermann", "web", "de")
    }
    
    @Test
    fun `an autocorrection in the local part is taken back`() {
        enter(SINGLE_LINE)
        type("froelich.m")
        assertEquals("Froehlich. M", text())
        type("@web.de")
        assertEquals("froelich.m@web.de", text())
        assertNothingLearned("froehlich", "froelich", "m")
    }
    
    @Test
    fun `hyphens and digits in the local part are restored`() {
        enter(SINGLE_LINE)
        type("max-peter.2@")
        assertEquals("max-peter.2@", text())
        assertNothingLearned("max", "peter", "max-peter")
    }
    
    @Test
    fun `a capital typed on purpose stays`() {
        enter(SINGLE_LINE)
        type("max")
        press(KeyCode.CHAR, '-')
        echo()
        debounce()
        if (view.shifted) press(KeyCode.SHIFT)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        press(KeyCode.SHIFT)
        type("m@")
        assertEquals("max-M@", text())
    }
    
    @Test
    fun `a typed space keeps the text in front`() {
        enter(SINGLE_LINE)
        type("hello max@")
        assertEquals("Hello max@", text())
    }
    
    @Test
    fun `a multi-line field is not repaired`() {
        enter(MULTI_LINE)
        type("hello.max@web.de")
        assertEquals("Hello. Max@web.de", text())
    }
    
    @Test
    fun `what ends an address works as usual`() {
        enter(MULTI_LINE)
        type("me@max.de,me@week.de. hello")
        assertEquals("Me@max.de, me@week.de. Hello", text())
    }
    
    @Test
    fun `an address at the end of a sentence with a double space`() {
        enter(MULTI_LINE)
        type("me@max.de  hello")
        assertEquals("Me@max.de. Hello", text())
    }
    
    @Test
    fun `a closing bracket stays at the address`() {
        enter(MULTI_LINE)
        type("(me@max.de)")
        assertEquals("(me@max.de)", text().lowercase())
    }
    
    @Test
    fun `a mention is ordinary text`() {
        enter(MULTI_LINE)
        type("hello @froelich ")
        assertEquals("Hello @froehlich ", text())
    }
    
    @Test
    fun `without its @ the word is ordinary text again`() {
        enter(MULTI_LINE)
        type("write froelich@")
        press(KeyCode.DELETE)
        echo()
        type(" ")
        assertEquals("Write froehlich ", text())
    }
    
    @Test
    fun `an @ from a long press starts an address too`() {
        enter(SINGLE_LINE)
        type("froelich")
        call("commitLongPressSymbol", connection, "@", KeyCode.CHAR)
        echo()
        assertEquals("froelich@", text())
    }
    
    @Test
    fun `a caret moved back into the domain still knows the address`() {
        enter(MULTI_LINE)
        type("write me@week.de ")
        connection.setSelection(13, 13)
        echo()
        debounce()
        press(KeyCode.CHAR, 'k')
        echo()
        type("-")
        assertEquals("Write me@weekk-.de ", text())
    }
    
    @Test
    fun `saved addresses are offered and replace what was typed`() {
        CredentialStore.learn(service, "max@rare.org", LoginFieldKind.EMAIL)
        repeat(3) { CredentialStore.learn(service, "eva@gmail.com", LoginFieldKind.EMAIL) }
        enter(MULTI_LINE)
        type("write (max@")
        assertEquals(listOf("max@rare.org", "max@gmail.com"), addresses())
        debounce()
        assertEquals(listOf("max@rare.org", "max@gmail.com"), addresses())
        type("r")
        assertEquals(listOf("max@rare.org"), addresses())
        call("onSuggestionClicked", chips().single())
        assertEquals("Write (max@rare.org", text())
        assertEquals(2L, CredentialStore.all(service).single { it.value == "max@rare.org" }.frequency)
    }
    
    @Test
    fun `a freely typed address is not saved`() {
        enter(SINGLE_LINE)
        type("max@web.de ")
        assertTrue(CredentialStore.isEmpty(service))
    }
    
    @Test
    fun `an incognito field offers nothing`() {
        CredentialStore.learn(service, "max@rare.org", LoginFieldKind.EMAIL)
        enter(MULTI_LINE, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        type("max@r")
        assertEquals(emptyList<String>(), addresses())
    }
    
    @Test
    fun `glide typing pauses inside an address`() {
        enter(MULTI_LINE)
        assertTrue(view.glideFieldAllowed)
        type("max@web")
        assertFalse(view.glideFieldAllowed)
        type(" ")
        assertTrue(view.glideFieldAllowed)
    }
    
    private companion object {
        
        private const val SINGLE_LINE = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        private const val MULTI_LINE = SINGLE_LINE or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }
}
