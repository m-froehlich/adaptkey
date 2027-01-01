// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.Selection
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.llama.LlamaNwpEngine
import de.froehlichmedia.adaptkey.prediction.llama.LlmSession
import de.froehlichmedia.adaptkey.prediction.llama.SentenceVariant
import de.froehlichmedia.adaptkey.proofread.ProofreadPanelView
import de.froehlichmedia.adaptkey.proofread.ProofreadReview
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
import java.io.File
import java.time.Duration
import java.util.concurrent.ExecutorService

/** D-673: the way from the button through the panel into the field, in the real service with a made-up model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProofreadServiceRoboTest {
    
    private class FakeNative : LlamaNwpEngine.Native {
        
        val sentences = ArrayList<String>()
        var preferred = setOf("dass", "Kindern")
        var closed = 0
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean = true
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray = floatArrayOf(LlamaNwpEngine.STATUS_ABORTED)
        
        override fun scoreSentence(before: String, sentence: String, variants: List<SentenceVariant>, budgetMs: Int, request: Int): FloatArray {
            sentences.add(sentence)
            return floatArrayOf(LlamaNwpEngine.STATUS_OK) + variants.map { if (it.word in preferred) 9f else -9f }
        }
        
        override fun cancelScoring(request: Int) = Unit
        
        override fun getCpuVariant(): String = "test"
        
        override fun close() {
            closed++
        }
    }
    
    private class Editor : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        
        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText = ExtractedText().apply {
            text = editable.toString()
            selectionStart = Selection.getSelectionStart(editable)
            selectionEnd = Selection.getSelectionEnd(editable)
        }
    }
    
    private val native = FakeNative()
    private val text = "Ich hoffe, das du kommst. Wir gehen mit den Kinder und dem Wrnde."
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        val store = InMemoryDictionaryStore()
        store.importForms(listOf("../dictionaries/de/forms.tsv", "dictionaries/de/forms.tsv").map(::File).first { it.isFile }.reader())
        store.putWord(WordEntry("mit", 1000L))
        inject(AdaptKeyService::class.java, "languageProfiles", emptyMap<Any, Any>())
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        inject(AdaptKeyService::class.java, "llmSession", LlmSession(LlamaNwpEngine.create(native), { "/model.gguf" }, { 0L }))
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to store))
        val root = service.onCreateInputView()
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        connection = Editor()
        connection.commitText(text, 1)
        connection.setSelection(3, 3)
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        inject(AdaptKeyService::class.java, "llmModelStamp", 1L)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(owner: Class<*>, name: String, value: Any?) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    private val panel get() = field("proofreadPanel") as ProofreadPanelView
    private val actions get() = checkNotNull(panel.listener)
    private val keyboard get() = field("keyboardContainer") as View
    private val content get() = connection.editable.toString()
    
    private fun settle() {
        repeat(3) {
            (field("llmExecutor") as ExecutorService).submit {}.get()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
    
    private fun proofread() {
        call("startProofreading")
        settle()
    }
    
    private fun type(typed: String) = typed.forEach { call("handleRetypingKey", Key(it.toString(), KeyCode.CHAR, it)) }
    
    @Suppress("UNCHECKED_CAST")
    private fun bar() = field("lastPushedSuggestionItems") as List<SuggestionController.DisplayItem>
    
    @Test
    fun `the button is there only where the text can be proofread`() {
        val row = field("extraRow") as ExtraRowView
        call("showProofreadButton")
        assertTrue(row.proofreadButtonVisible)
        inject(AdaptKeyService::class.java, "isPasswordField", true)
        call("showProofreadButton")
        assertFalse(row.proofreadButtonVisible)
        inject(AdaptKeyService::class.java, "isPasswordField", false)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.ENGLISH)
        call("showProofreadButton")
        assertTrue(row.proofreadButtonVisible)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.SWAHILI)
        call("showProofreadButton")
        assertFalse("not measured", row.proofreadButtonVisible)
    }
    
    @Test
    fun `the diagnostic log tells about every sentence at the end`() {
        DiagnosticLog.enabled = true
        try {
            proofread()
            val lines = DiagnosticLog.snapshot().map { it.message }.filter { "proofread: @" in it }
            assertEquals(2, lines.size)
            assertTrue(lines[0], "+das>dass SLIP 9.0/2.5" in lines[0])
            assertTrue(lines[1], "+Kinder>Kindern FORM 9.0/4.0" in lines[1])
        } finally {
            DiagnosticLog.enabled = false
        }
    }
    
    @Test
    fun `nothing gets into the field before the user applies it`() {
        proofread()
        assertEquals(listOf(
            "Ich hoffe, das du kommst.", "Ich hoffe, dass du kommst.",
            "Wir gehen mit den Kinder und dem Wrnde.", "Wir gehen mit den Kindern und dem Wrnde."
        ), native.sentences)
        assertEquals(View.VISIBLE, panel.visibility)
        assertEquals(View.GONE, keyboard.visibility)
        assertEquals("the memory of the model goes back", 1, native.closed)
        assertEquals(text, content)
        actions.onApply()
        settle()
        assertEquals("Ich hoffe, dass du kommst. Wir gehen mit den Kindern und dem Wrnde.", content)
        assertEquals(3, Selection.getSelectionStart(connection.editable))
        assertEquals(View.GONE, panel.visibility)
        assertEquals(View.VISIBLE, keyboard.visibility)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        call("onSuggestionClicked", bar().single { it.kind == SuggestionController.Kind.PROOFREAD_UNDO })
        assertEquals(text, content)
    }
    
    @Test
    fun `a rejected correction and a closed panel leave the field alone`() {
        proofread()
        actions.onChoose(ProofreadReview.Choice.ORIGINAL)
        actions.onApply()
        assertEquals("Ich hoffe, das du kommst. Wir gehen mit den Kindern und dem Wrnde.", content)
        proofread()
        actions.onClose()
        assertEquals("Ich hoffe, das du kommst. Wir gehen mit den Kindern und dem Wrnde.", content)
        assertNull(field("proofreading"))
    }
    
    @Test
    fun `one word can be typed anew`() {
        proofread()
        actions.onFocus(text.indexOf("Wrnde") + 2)
        actions.onEdit()
        assertEquals(View.VISIBLE, keyboard.visibility)
        assertEquals("the field keeps its text while the word is typed", text, content)
        // The first letter replaces the selected word; it starts with a capital like the word before.
        type("wendx")
        call("handleRetypingKey", Key("", KeyCode.DELETE))
        type("e")
        call("handleRetypingKey", Key("", KeyCode.ENTER))
        assertEquals(View.GONE, keyboard.visibility)
        actions.onApply()
        assertEquals("Ich hoffe, dass du kommst. Wir gehen mit den Kindern und dem Wende.", content)
    }
    
    @Test
    fun `back leaves the word, then the panel`() {
        proofread()
        actions.onEdit()
        type("xyz")
        val back = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
        assertTrue(service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)))
        assertTrue(service.onKeyUp(KeyEvent.KEYCODE_BACK, back))
        assertEquals(View.VISIBLE, panel.visibility)
        assertEquals(View.GONE, keyboard.visibility)
        assertTrue(service.onKeyUp(KeyEvent.KEYCODE_BACK, back))
        assertEquals(View.GONE, panel.visibility)
        assertEquals(text, content)
    }
    
    @Test
    fun `a field that has changed meanwhile is not touched`() {
        proofread()
        connection.setSelection(0, 0)
        connection.commitText("Hallo! ", 1)
        actions.onApply()
        assertEquals("Hallo! $text", content)
    }
    
    @Test
    fun `a word taken up again at the caret does not get in the way`() {
        proofread()
        val at = text.indexOf("Kinder")
        connection.setSelection(at + 6, at + 6)
        connection.setComposingRegion(at, at + 6)
        (field("composing") as StringBuilder).append("Kinder")
        actions.onApply()
        assertEquals("Ich hoffe, dass du kommst. Wir gehen mit den Kindern und dem Wrnde.", content)
        assertEquals("", field("composing").toString())
        assertEquals(content.indexOf("Kindern") + 7, Selection.getSelectionStart(connection.editable))
        assertEquals(-1, BaseInputConnection.getComposingSpanStart(connection.editable!!))
    }
    
    @Test
    fun `cancelling keeps what was found so far`() {
        call("startProofreading")
        actions.onCancelRun()
        settle()
        assertEquals(View.VISIBLE, panel.visibility)
        actions.onApply()
        assertEquals(text, content)
    }
    
    private val store get() = field("dictionaryStore") as DictionaryStore
    
    private fun count(previous: String, word: String) = store.learnedBigramFrequency(previous, word)
    
    /** Learns the second sentence as if it had been typed. */
    private fun typeSecondSentence() {
        inject(AdaptKeyService::class.java, "previousWord", null)
        inject(AdaptKeyService::class.java, "previousPreviousWord", null)
        inject(AdaptKeyService::class.java, "dictionaryStore", (field("stores") as Map<*, *>)[Language.GERMAN])
        listOf("Kinder", "Kindern", "und", "den").forEach { store.putWord(WordEntry(it, 1000L)) }
        listOf("Wir", "gehen", "mit", "den", "Kinder", "und", "dem", "Wrnde").forEach { call("learnWord", it, SpellingEvidence.TYPED) }
    }
    
    @Test
    fun `an applied correction replaces what was learned, and the undo brings it back`() {
        typeSecondSentence()
        repeat(2) { store.learnContext("Kinder", "den", "mit") }
        assertEquals(listOf(3L, 0L, 1L), listOf(count("den", "Kinder"), count("den", "Kindern"), count("Kinder", "und")))
        proofread()
        assertEquals("nothing is learned before the text is applied", 3L, count("den", "Kinder"))
        actions.onApply()
        assertEquals("only this one time is taken back", listOf(2L, 1L), listOf(count("den", "Kinder"), count("den", "Kindern")))
        assertEquals(listOf(0L, 1L), listOf(count("Kinder", "und"), count("Kindern", "und")))
        assertEquals("the words of the model do not count as typed", null, store.learnedCasingOf("Kindern"))
        assertEquals("pasted", 0L, count("hoffe", "dass"))
        call("undoProofreading")
        assertEquals(text, content)
        assertEquals(listOf(3L, 0L, 1L, 0L), listOf(count("den", "Kinder"), count("den", "Kindern"), count("Kinder", "und"), count("Kindern", "und")))
    }
    
    @Test
    fun `a word typed in the panel counts like any other typed word`() {
        typeSecondSentence()
        assertEquals(1, PendingLearnStore.count(service, "Wrnde"))
        proofread()
        actions.onFocus(text.indexOf("Wrnde"))
        actions.onEdit()
        type("blorx")
        actions.onEditDone()
        actions.onApply()
        assertEquals(0, PendingLearnStore.count(service, "Wrnde"))
        assertEquals(1, PendingLearnStore.count(service, "Blorx"))
        assertNull(store.learnedCasingOf("Blorx"))
    }
    
    @Test
    fun `an unknown word kept against its correction is learned at once`() {
        typeSecondSentence()
        native.preferred += "Wende"
        store.putWord(WordEntry("Wende", 1000L))
        proofread()
        actions.onFocus(text.indexOf("Wrnde"))
        assertEquals("Wende", reviewed().words.last().correction)
        actions.onChoose(ProofreadReview.Choice.ORIGINAL)
        // A known word that is kept says nothing new.
        actions.onFocus(text.indexOf("Kinder"))
        actions.onChoose(ProofreadReview.Choice.ORIGINAL)
        actions.onClose()
        assertEquals("Wrnde", store.learnedCasingOf("Wrnde"))
        assertNull(store.learnedCasingOf("Kinder"))
        assertEquals(1L, count("den", "Kinder"))
    }
    
    @Test
    fun `an incognito field neither learns nor forgets`() {
        typeSecondSentence()
        inject(AdaptKeyService::class.java, "isPasswordField", true)
        proofread()
        actions.onApply()
        assertEquals(listOf(1L, 0L), listOf(count("den", "Kinder"), count("den", "Kindern")))
    }
    
    private fun reviewed(): ProofreadReview {
        val current = checkNotNull(field("proofreading"))
        return current.javaClass.getDeclaredField("review").apply { isAccessible = true }.get(current) as ProofreadReview
    }
}
