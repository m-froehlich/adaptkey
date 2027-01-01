// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.InputType
import android.text.Selection
import android.text.Spanned
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.SurroundingText
import de.froehlichmedia.adaptkey.codemode.CodeModeAppStore
import de.froehlichmedia.adaptkey.codemode.CodeModeSign
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowMenuView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.suggestion.FieldModeButton
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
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

/** D-729: the code mode in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CodeModeServiceRoboTest {
    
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
        FeatureTipStore.markShown(service, FeatureTipId.CODE_MODE)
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
    
    private fun chips(): List<SuggestionController.DisplayItem> =
        (field("lastPushedSuggestionItems") as List<*>?).orEmpty().map { it as SuggestionController.DisplayItem }
    
    private fun text() = connection.editable.toString()
    
    private fun awaitWrites() = field("dictionaryWriter")!!.let { it.javaClass.getMethod("awaitIdle").invoke(it) }
    
    private fun tap(code: KeyCode) {
        call("handleKey", Key("", code), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
        val caret = Selection.getSelectionEnd(connection.editable)
        service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    private fun moveCaret(position: Int) {
        connection.setSelection(position, position)
        service.onUpdateSelection(0, 0, position, position, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    private val isOn get() = call("isCodeMode") as Boolean
    private val composing get() = field("composing").toString()
    private val keyboard get() = field("keyboardView") as AdaptKeyboardView
    private val row get() = field("extraRow") as ExtraRowView
    private val button get() = field("codeModeButton") as FieldModeButton
    private val apps get() = CodeModeAppStore.of(service)
    
    /** Switches with the real line of the mode button's menu. */
    private fun choose(label: Int) {
        val lines = menuLines()
        lines.single { it.contentDescription == service.getString(label) }.performClick()
    }
    
    private fun menuLines(): List<View> {
        call("openModeMenu")
        val card = (field("extraRowMenu") as ExtraRowMenuView).getChildAt(0) as ViewGroup
        return (0 until card.childCount).map { card.getChildAt(it) }
    }
    
    /** The labels of the menu, with a check mark behind those that are on. */
    private fun menu(): List<String> {
        return menuLines().map { line -> "${line.contentDescription}${if ((line as ViewGroup).childCount > 2) "✓" else ""}" }
    }
    
    private fun switchOn() = choose(R.string.d729_code_mode).also { assertTrue(isOn) }
    
    @Test
    fun `without the mode the text is corrected, as a control`() {
        type("ich dwr und  ")
        assertEquals("Ich der und.", text())
    }
    
    @Test
    fun `everything stays as it is typed`() {
        switchOn()
        assertFalse(keyboard.shifted)
        type("ich dwr  und. hier,dwr x-Foo-bar \"a.\"b c ")
        assertEquals("ich dwr  und. hier,dwr x-Foo-bar \"a.\"b c ", text())
        assertTrue("${chips()}", chips().isEmpty())
    }
    
    @Test
    fun `an abbreviation and an emoji bring no space either`() {
        switchOn()
        type("z.b")
        call("finalizeAndCommit", connection, ",", null)
        call("commitEmoji", "😊")
        assertEquals("z.b,😊", text())
    }
    
    @Test
    fun `nothing is learned`() {
        type("ich ")
        switchOn()
        type("wohne hier trogata trogata trogata trogatx trogatx ")
        awaitWrites()
        assertEquals(0L, german.learnedBigramFrequency("ich", "wohne"))
        assertEquals(0L, german.learnedBigramFrequency("wohne", "hier"))
        assertEquals(0, PendingLearnStore.count(service, "trogatx"))
    }
    
    @Test
    fun `a Shift tapped by hand works, and no capital comes back by itself`() {
        switchOn()
        tap(KeyCode.SHIFT)
        assertTrue(keyboard.shifted)
        type("a")
        assertEquals("A", text())
        tap(KeyCode.DELETE)
        assertEquals("", text())
        assertFalse(keyboard.shifted)
        type("ab.")
        tap(KeyCode.ENTER)
        assertFalse(keyboard.shifted)
    }
    
    @Test
    fun `glide typing and proofreading are off as long as the mode is on`() {
        assertTrue(keyboard.glideFieldAllowed)
        switchOn()
        assertFalse(keyboard.glideFieldAllowed)
        assertFalse(row.proofreadButtonVisible)
        button.performClick()
        assertFalse(isOn)
        assertTrue(keyboard.glideFieldAllowed)
        assertTrue(row.proofreadButtonVisible)
    }
    
    @Test
    fun `a word the caret moves into is not taken up`() {
        type("ich wohne ")
        switchOn()
        moveCaret(6)
        assertEquals("", composing)
        button.performClick()
        moveCaret(7)
        assertEquals("wohne", composing)
    }
    
    @Test
    fun `switching on in the middle of a word leaves it uncorrected`() {
        type("ich dwr")
        switchOn()
        assertEquals("", composing)
        type(" ")
        assertEquals("Ich dwr ", text())
    }
    
    @Test
    fun `switching off in the middle of a word leaves it uncorrected, and the next word is corrected`() {
        switchOn()
        type("ich dwr")
        button.performClick()
        assertEquals("", composing)
        moveCaret(text().length)
        assertEquals("the word is not taken up again", "", composing)
        type(" ")
        assertEquals("ich dwr ", text())
        type("dwr ")
        awaitWrites()
        assertEquals("ich dwr der ", text())
        assertEquals(0, PendingLearnStore.count(service, "dwr"))
    }
    
    @Test
    fun `switching with the caret inside a word keeps both parts`() {
        type("ich wohne")
        moveCaret(6)
        switchOn()
        assertEquals("Ich wohne", text())
        assertEquals(6, Selection.getSelectionEnd(connection.editable))
        type("x-")
        assertEquals("Ich wox-hne", text())
    }
    
    @Test
    fun `a correction from before the switch is not undone afterwards`() {
        type("dwr ")
        assertEquals("Der ", text())
        switchOn()
        tap(KeyCode.DELETE)
        tap(KeyCode.DELETE)
        assertEquals("De", text())
    }
    
    @Test
    fun `the mode ends with the field and survives a restart of the same field`() {
        enter(id = 7)
        switchOn()
        enter(id = 7, restarting = true)
        assertTrue(isOn)
        enter(id = 7)
        assertTrue("reported again by the app", isOn)
        enter(id = 8)
        assertFalse(isOn)
        enter(id = 0)
        switchOn()
        enter(id = 0)
        assertFalse("fields without an id cannot be told apart", isOn)
        assertEquals(View.GONE, button.visibility)
    }
    
    @Test
    fun `a remembered app starts with the mode, another one does not`() {
        choose(R.string.d729_code_mode_app)
        assertTrue(isOn)
        assertTrue(apps.contains("test.app"))
        enter(app = "other.app")
        assertFalse(isOn)
        enter()
        assertTrue(isOn)
        type("ich dwr ")
        assertEquals("ich dwr ", text())
    }
    
    @Test
    fun `a remembered app can be left in one field and forgotten`() {
        choose(R.string.d729_code_mode_app)
        button.performClick()
        assertFalse(isOn)
        assertTrue(apps.contains("test.app"))
        enter()
        assertTrue(isOn)
        choose(R.string.d729_code_mode_app)
        assertFalse(isOn)
        assertEquals(0, apps.size)
        enter()
        assertFalse(isOn)
    }
    
    @Test
    fun `what the settings forget is off in the next field`() {
        choose(R.string.d729_code_mode_app)
        CodeModeAppStore.of(RuntimeEnvironment.getApplication()).clear()
        enter()
        assertFalse(isOn)
    }
    
    @Test
    fun `the menu shows what is on`() {
        val (incognito, code, app) = listOf(R.string.d669_extra_row_incognito, R.string.d729_code_mode, R.string.d729_code_mode_app).map(service::getString)
        assertEquals(listOf(incognito, code, app), menu())
        switchOn()
        assertEquals(listOf(incognito, "$code✓", app), menu())
        choose(R.string.d729_code_mode_app)
        assertEquals(listOf(incognito, "$code✓", "$app✓"), menu())
        button.performClick()
        assertEquals(listOf(incognito, code, "$app✓"), menu())
        choose(R.string.d669_extra_row_incognito)
        assertEquals(listOf("$incognito✓", code, "$app✓"), menu())
    }
    
    @Test
    fun `fields with a behaviour of their own leave the code mode out`() {
        apps.add("test.app")
        val incognito = service.getString(R.string.d669_extra_row_incognito)
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )) {
            enter(InputType.TYPE_CLASS_TEXT or variation)
            assertFalse("$variation", isOn)
            assertEquals("$variation", listOf(incognito), menu())
            assertEquals("$variation", View.GONE, button.visibility)
        }
    }
    
    @Test
    fun `AdaptKey's own fields are not offered to be remembered`() {
        enter(app = service.packageName)
        assertEquals(listOf(service.getString(R.string.d669_extra_row_incognito), service.getString(R.string.d729_code_mode)), menu())
        enter(TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, app = service.packageName)
        assertEquals(1, menu().size)
    }
    
    @Test
    fun `the sign is in the bar and on the mode button while the mode is on`() {
        call("showFieldModeButtons")
        assertEquals(View.GONE, button.visibility)
        assertEquals(ExtraRowView.Modes(), row.modes)
        switchOn()
        assertEquals(View.VISIBLE, button.visibility)
        assertTrue(button.active)
        assertFalse(isLocked(button.glyph))
        assertEquals(ExtraRowView.Modes(isCode = true), row.modes)
        choose(R.string.d729_code_mode_app)
        assertTrue(isLocked(button.glyph))
        assertEquals(ExtraRowView.Modes(isCode = true, isCodeForApp = true), row.modes)
        button.performClick()
        assertEquals(View.GONE, button.visibility)
        assertEquals(ExtraRowView.Modes(), row.modes)
    }
    
    private fun isLocked(sign: CharSequence) = (sign as Spanned).getSpans(0, sign.length, CodeModeSign.SignSpan::class.java).single().isLocked
    
    @Test
    fun `the first time a tip explains the way out and goes after two words`() {
        FeatureTipStore.resetAll(service)
        FeatureTipStore.markShown(service, FeatureTipId.RECLAIM_CASE)
        switchOn()
        assertEquals(SuggestionController.Kind.FEATURE_TIP, chips().single().kind)
        type("ls ")
        assertEquals(SuggestionController.Kind.FEATURE_TIP, chips().single().kind)
        type("cd ")
        assertTrue("${chips()}", chips().isEmpty())
        assertEquals("ls cd ", text())
        assertTrue(FeatureTipStore.isShown(service, FeatureTipId.CODE_MODE))
    }
    
    private companion object {
        
        const val TEXT = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }
}
