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
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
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
import de.froehlichmedia.adaptkey.snippet.SnippetStore
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
import java.time.Duration
import java.util.concurrent.ExecutorService

/** D-677: text snippets in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnippetServiceRoboTest {
    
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
        FeatureTipStore.markShown(service, FeatureTipId.SNIPPETS)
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
    
    private fun enter(inputType: Int = TEXT, imeOptions: Int = 0) {
        connection.editable!!.clear()
        val info = EditorInfo()
        info.packageName = "test.app"
        info.inputType = inputType
        info.imeOptions = imeOptions
        service.onStartInput(info, false)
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
    
    private fun snippetChip() = chips().singleOrNull { it.kind == SuggestionController.Kind.SNIPPET }
    
    private fun tapSnippet() {
        call("onSuggestionClicked", snippetChip()!!)
        val caret = Selection.getSelectionEnd(connection.editable)
        service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    private fun text() = connection.editable.toString()
    
    private fun awaitWrites() = field("dictionaryWriter")!!.let { it.javaClass.getMethod("awaitIdle").invoke(it) }
    
    private fun backspace(times: Int) {
        repeat(times) {
            call("handleKey", Key("", KeyCode.DELETE), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
            val caret = Selection.getSelectionEnd(connection.editable)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    private fun put(shortcut: String, expansion: String) = SnippetStore.put(service, shortcut, expansion, 1L)
    
    @Test
    fun `the chip is there for exactly the shortcut`() {
        put("adr", "Main Street 1\nSpringfield")
        type("ich ad")
        assertNull(snippetChip())
        type("r")
        assertEquals(SuggestionController.Kind.SNIPPET, chips().first().kind)
        assertEquals("✎ Main Street 1…", chips().first().text)
        call("showSuggestions")
        assertNotNull(snippetChip())
        type("e")
        assertNull(snippetChip())
        backspace(1)
        assertNotNull(snippetChip())
        type(" ")
        assertNull(snippetChip())
    }
    
    @Test
    fun `the chip ignores case, needs a word of its own and knows underscores`() {
        put("adr", "Main Street 1")
        put("my_adr", "Side Street 2")
        type("ADR")
        assertNotNull(snippetChip())
        type(" 5adr")
        assertNull(snippetChip())
        type(" my")
        call("commitLongPressSymbol", connection, "_", KeyCode.CHAR)
        type("adr")
        assertEquals("✎ Side Street 2", snippetChip()?.text)
    }
    
    @Test
    fun `a tap inserts the text unchanged, and Backspace takes it back`() {
        put("adr", "main STREET 1\nspringfield")
        type("ich wohne adr")
        tapSnippet()
        assertEquals("ich wohne main STREET 1\nspringfield", text())
        // Two quick presses, as for an autocorrection (D-348).
        backspace(2)
        assertEquals("ich wohne adr", text())
        // Waits for the background search.
        type("")
        assertNotNull(snippetChip())
        awaitWrites()
        assertEquals(0, PendingLearnStore.count(service, "adr"))
    }
    
    @Test
    fun `nothing is learned across a snippet`() {
        put("adr", "Main Street")
        type("ich adr")
        tapSnippet()
        type(" und ")
        awaitWrites()
        assertEquals("ich Main Street und ", text())
        assertEquals(0L, german.learnedBigramFrequency("ich", "und"))
        assertEquals(0L, german.learnedBigramFrequency("adr", "und"))
        assertEquals(0, PendingLearnStore.count(service, "street"))
    }
    
    @Test
    fun `the last word of the text is neither corrected nor learned by what follows`() {
        // Typed by hand, "dwr" becomes "der".
        put("adr", "ich dwr")
        type("adr")
        tapSnippet()
        assertEquals("", field("composing").toString())
        type(" ")
        assertEquals("ich dwr ", text())
        backspace(1)
        type(". ")
        awaitWrites()
        assertEquals("ich dwr. ", text())
        assertEquals(0, PendingLearnStore.count(service, "dwr"))
    }
    
    @Test
    fun `a letter right behind the text continues its last word`() {
        put("adr", "ich wohn")
        type("adr")
        tapSnippet()
        type("e")
        assertEquals("ich wohne", text())
        assertEquals("wohne", field("composing").toString())
    }
    
    @Test
    fun `a single Backspace deletes one character only`() {
        put("adr", "ich wohne")
        type("adr")
        tapSnippet()
        backspace(1)
        assertEquals("ich wohn", text())
        // Too late for the second press of a pair.
        backspace(1)
        assertEquals("ich woh", text())
    }
    
    @Test
    fun `a shortcut is neither corrected nor learned`() {
        // One slip away from "der", which wins without the snippet.
        type("ich dwr ")
        assertEquals("ich der ", text())
        put("dwr", "text")
        type("dwr")
        assertTrue("${chips()}", chips().none { it.kind == SuggestionController.Kind.VERBATIM })
        type(" hier ")
        awaitWrites()
        assertEquals("ich der dwr hier ", text())
        assertEquals(0, PendingLearnStore.count(service, "dwr"))
        assertEquals(0L, german.learnedBigramFrequency("der", "hier"))
    }
    
    @Test
    fun `a shortcut ends an open hyphen chain`() {
        put("adr", "text")
        type("trogata-adr hier ")
        awaitWrites()
        assertEquals("trogata-adr hier ", text().lowercase())
        assertEquals(0L, german.learnedBigramFrequency("trogata", "hier"))
        assertTrue(german.learnedHyphenCompoundsByPrefix("trogata", 5).isEmpty())
    }
    
    @Test
    fun `fields that show nothing personal show no snippet`() {
        put("adr", "Main Street")
        val fields = listOf(
            (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) to 0,
            (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI) to 0,
            (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS) to 0,
            TEXT to EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        )
        for ((inputType, imeOptions) in fields) {
            enter(inputType, imeOptions)
            type("adr")
            assertNull("$inputType $imeOptions", snippetChip())
        }
        enter()
        type("adr")
        assertNotNull(snippetChip())
    }
    
    @Test
    fun `the first tap brings the tip, not the chip itself`() {
        FeatureTipStore.resetAll(service)
        put("adr", "Main Street")
        type("adr")
        assertNotNull(snippetChip())
        tapSnippet()
        assertEquals(SuggestionController.Kind.FEATURE_TIP, chips().single().kind)
        assertTrue(FeatureTipStore.isShown(service, FeatureTipId.SNIPPETS))
    }
    
    private companion object {
        
        const val TEXT = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    }
}
