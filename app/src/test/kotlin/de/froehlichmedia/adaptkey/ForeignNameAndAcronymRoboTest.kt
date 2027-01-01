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
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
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

/** D-722: a name from another language's dictionary keeps its capital as a next word, and "FSA" does not become "GSA". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ForeignNameAndAcronymRoboTest {
    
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
        for (word in listOf("ich", "habe", "das", "bei", "den", "stelle")) {
            german.putWord(WordEntry(word, 5000L, setOf(PartOfSpeech.OTHER)))
        }
        // The frequencies of the real dictionaries.
        german.putWord(WordEntry("GSA", 8L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        english.putWord(WordEntry("GSA", 20L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN, PartOfSpeech.OTHER)))
        english.putWord(WordEntry("FSA", 36L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN, PartOfSpeech.OTHER)))
        english.putWord(WordEntry("trade", 5788L, setOf(PartOfSpeech.NOUN, PartOfSpeech.VERB)))
        english.putWord(WordEntry("Republic", 5001L, setOf(PartOfSpeech.OTHER)))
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
        val info = EditorInfo()
        info.packageName = "test.app"
        info.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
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
    
    private fun chips(): List<String> =
        (field("lastPushedSuggestionItems") as List<*>?).orEmpty().map { (it as SuggestionController.DisplayItem).word }
    
    private fun awaitWrites() = field("dictionaryWriter")!!.let { it.javaClass.getMethod("awaitIdle").invoke(it) }
    
    @Test
    fun `a name of another language is offered with its capital`() {
        type("ich habe das bei Trade Republic ")
        awaitWrites()
        assertEquals(1L, german.learnedBigramFrequency("trade", "republic"))
        type("bei Trade ")
        assertTrue("${chips()}", "Republic" in chips())
        type("re")
        assertTrue("${chips()}", "Republic" in chips())
    }
    
    private fun backspace(times: Int) {
        repeat(times) {
            call("handleKey", Key("", KeyCode.DELETE), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
            val caret = Selection.getSelectionEnd(connection.editable)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
    }
    
    @Test
    fun `D-723 - the spelling belongs to the word pair`() {
        german.putWord(WordEntry("republic", 5000L, setOf(PartOfSpeech.OTHER)))
        repeat(2) { type("ich habe das bei Trade Republic ") }
        type("ich habe das bei Trade ")
        assertEquals("${chips()}", "Republic", chips().first { it.equals("republic", ignoreCase = true) })
        type("re")
        assertTrue("${chips()}", "Republic" in chips())
        backspace(2)
        type("ich stelle den re")
        // The capital is learned for the word as well by now, but does not lead here.
        assertEquals("${chips()}", "republic", chips().first { it.equals("republic", ignoreCase = true) })
    }
    
    @Test
    fun `D-723 - a tapped chip does not confirm its own spelling`() {
        german.putWord(WordEntry("republic", 5000L, setOf(PartOfSpeech.OTHER)))
        repeat(2) { type("bei Trade republic ") }
        type("bei Trade ")
        val item = (field("lastPushedSuggestionItems") as List<*>).map { it as SuggestionController.DisplayItem }.first { it.word == "republic" }
        type("Republic ")
        repeat(3) {
            type("bei Trade ")
            call("onSuggestionClicked", item)
        }
        type("bei Trade Republic ")
        awaitWrites()
        assertEquals("Republic", german.spellingAfter(null, "trade", "republic"))
    }
    
    @Test
    fun `D-723 - a word corrected by hand counts for the word before it`() {
        german.putWord(WordEntry("republic", 5000L, setOf(PartOfSpeech.OTHER)))
        type("das bei Trade republic ")
        awaitWrites()
        assertEquals("republic", german.spellingAfter(null, "trade", "republic"))
        backspace(9)
        type("Republic ")
        awaitWrites()
        assertEquals("das bei Trade Republic ", connection.editable.toString())
        assertEquals("Republic", german.spellingAfter(null, "trade", "republic"))
    }
    
    @Test
    fun `D-723 - a casing changed by double shift holds at once`() {
        german.putWord(WordEntry("republic", 5000L, setOf(PartOfSpeech.OTHER)))
        type("das bei Trade republic ")
        backspace(1)
        call("toggleWordStartImmediate", field("keyboardView"))
        awaitWrites()
        assertEquals("das bei Trade Republic", connection.editable.toString())
        assertEquals("Republic", german.spellingAfter("bei", "trade", "republic"))
        assertEquals(0L, german.learnedBigramFrequency("republic", "republic"))
    }
    
    @Test
    fun `an acronym in capitals stays and is learned`() {
        type("ich stelle den FSA ")
        assertTrue(connection.editable.toString(), connection.editable.toString().endsWith("den FSA "))
        assertEquals(1, PendingLearnStore.count(service, "FSA"))
        type("ich stelle den FSA ")
        awaitWrites()
        assertEquals("FSA", german.learnedCasingOf("fsa"))
        type("ich stelle den fsa ")
        assertTrue(connection.editable.toString(), connection.editable.toString().endsWith("den FSA "))
    }
    
    @Test
    fun `an unknown word in lower case does not become a rare acronym`() {
        type("ich stelle den fsa ")
        assertTrue(connection.editable.toString(), connection.editable.toString().endsWith("den fsa "))
    }
}
