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
import android.view.inputmethod.SurroundingText
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.onboarding.FeatureTips
import de.froehlichmedia.adaptkey.prediction.LlmStatistics
import de.froehlichmedia.adaptkey.prediction.llama.LlamaNwpEngine
import de.froehlichmedia.adaptkey.prediction.llama.LlmSession
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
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

/**
 * D-694: the way from the typed text through the mini-LLM into the suggestion bar, in the real service. The model is played by
 * a stand-in that always prefers the forms in [preferred]; executors and the main looper are drained explicitly.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CasusServiceRoboTest {
    
    private class FakeNative : LlamaNwpEngine.Native {
        
        var preferred = setOf("Männern", "Kindern", "neuen")
        var disliked = emptySet<String>()
        val asked = ArrayList<String>()
        var cancelled = 0
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean = true
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
            asked.add("$text|${forms.first()}")
            return floatArrayOf(LlamaNwpEngine.STATUS_OK) + forms.map { if (it in preferred) 0f else if (it in disliked) -10f else -5f }
        }
        
        override fun cancelScoring(request: Int) {
            cancelled++
        }
        
        override fun getCpuVariant(): String = "test"
        
        override fun close() = Unit
    }
    
    /** Tells its text with positions, as a real text field does; without them no word can be tapped into. */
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
    
    private val native = FakeNative()
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        val store = InMemoryDictionaryStore()
        store.importForms(listOf("../dictionaries/de/forms.tsv", "dictionaries/de/forms.tsv").map(::File).first { it.isFile }.reader())
        for (word in listOf("mit", "den", "dem", "Kind", "Kinder", "Hund", "und", "neue", "wir", "gehen")) {
            store.putWord(WordEntry(word, 1000L))
        }
        store.putWord(WordEntry("prüf", 1000L, setOf(PartOfSpeech.NOUN)))
        store.putWord(WordEntry("deswegen", 1000L, setOf(PartOfSpeech.OTHER)))
        repeat(4) { store.learn("Testpaket", null, categoryHint = PartOfSpeech.NOUN) }
        store.putBigram("den", "Kind", 30L)
        store.putBigram("den", "Hund", 20L)
        store.putBigram("den", "und", 10L)
        inject(AdaptKeyService::class.java, "languageProfiles", emptyMap<Any, Any>())
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        inject(AdaptKeyService::class.java, "llmSession", LlmSession(LlamaNwpEngine.create(native), { "/model.gguf" }, { 0L }))
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to store))
        val root = service.onCreateInputView()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        connection = Editor()
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        inject(AdaptKeyService::class.java, "llmModelStamp", 1L)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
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
    
    private fun settle() {
        repeat(4) {
            for (executor in listOf("suggestExecutor", "expensiveSuggestionExecutor", "llmExecutor")) {
                (field(executor) as ExecutorService).submit {}.get()
            }
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
    
    private fun type(text: String) {
        for (char in text) {
            val key = if (char == ' ') Key(" ", KeyCode.SPACE) else Key(char.toString(), KeyCode.CHAR, char)
            call("handleKey", key, 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
            // The editor reports every caret position back, also those of our own commits.
            val caret = connection.editable!!.length
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        }
        settle()
    }
    
    private fun bar(): List<SuggestionController.DisplayItem> {
        val controller = field("controller") as SuggestionController
        @Suppress("UNCHECKED_CAST")
        val changes = (field("lastLlmCorrections") as Map<String, String>) + (call("chosenCorrection") as Map<String, String>)
        return de.froehlichmedia.adaptkey.prediction.Tier3OriginMarking.marked(controller.displayed(), changes)
    }
    
    @Test
    fun `next words appear in the right form, with the changed letters marked`() {
        type("wir gehen mit den ")
        assertEquals(listOf("Kindern", "Hunden", "und"), bar().map { it.word })
        assertEquals(listOf(4, 4, -1), bar().map { it.llmDiffStart })
        assertTrue(native.asked.any { it.startsWith("\nwir gehen mit den|") || it.startsWith("\nWir gehen mit den|") })
    }
    
    @Test
    fun `completions of the next word use the same answer without another question`() {
        type("wir gehen mit den ")
        val asked = native.asked.size
        type("ki")
        assertEquals(asked, native.asked.size)
        assertEquals(listOf("Kindern"), bar().map { it.word }.filter { it.startsWith("Kind") })
    }
    
    @Test
    fun `a learned noun appears in the right form, an unknown small word stays`() {
        type("wir gehen mit den ")
        type("testp")
        assertEquals(listOf("Testpaketen"), bar().map { it.word }.filter { it.startsWith("Test") })
        type(" den ")
        type("desw")
        assertEquals(listOf("deswegen"), bar().map { it.word }.filter { it.lowercase().startsWith("desw") })
    }
    
    @Test
    fun `a compound typed four times is offered in the right form`() {
        // This tiny dictionary would split the word in two.
        val settings = field("settings") as de.froehlichmedia.adaptkey.settings.AdaptSettings
        inject(AdaptKeyService::class.java, "settings", settings.copy(autoSplitMode = de.froehlichmedia.adaptkey.dictionary.AutoSplitMode.OFF))
        val learned = (1..4).map {
            type("wir gehen mit dem Prüfhund und ")
            (field("dictionaryStore") as de.froehlichmedia.adaptkey.dictionary.DictionaryStore).learnedCasingOf("Prüfhund")
        }
        assertEquals(listOf(null, null, null, "Prüfhund"), learned)
        type("wir gehen mit den ")
        type("Prüfh")
        assertEquals(listOf("Prüfhunden"), bar().map { it.word }.filter { it.startsWith("Prüf") })
    }
    
    @Test
    fun `a case known from the user's own texts needs no question and no amber`() {
        type("wir gehen mit ")
        // The dictionary follows the language of the text, so it is only settled now.
        val store = field("dictionaryStore") as de.froehlichmedia.adaptkey.dictionary.DictionaryStore
        listOf("Freunden", "Hunden", "Tieren", "Autos").forEach { store.learnContext(it, "den", "mit") }
        val asked = native.asked.size
        type("den ")
        assertEquals(asked, native.asked.size)
        assertEquals(listOf("Kindern"), bar().map { it.word }.filter { it.startsWith("Kind") })
        assertTrue(bar().all { it.llmDiffStart == -1 })
        type("ki")
        assertEquals(asked, native.asked.size)
        assertEquals(listOf("Kindern"), bar().map { it.word }.filter { it.startsWith("Kind") })
    }
    
    private fun counted(count: LlmStatistics.Count): Long = LlmStatistics.of(service).lastDays()?.get(count) ?: 0L
    
    @Test
    fun `the statistics count answers, new chips and taps`() {
        // The first change brings up the tip about the amber letters, which covers the bar.
        type("wir gehen mit den ")
        (field("featureTips") as FeatureTips).onTap()
        type("wir gehen mit ")
        val chips = counted(LlmStatistics.Count.CHIPS)
        val changed = counted(LlmStatistics.Count.LLM_CHIPS)
        val answers = counted(LlmStatistics.Count.LLM_ANSWERS)
        type("den ")
        assertEquals(answers + 1, counted(LlmStatistics.Count.LLM_ANSWERS))
        assertEquals(changed + 2, counted(LlmStatistics.Count.LLM_CHIPS))
        assertTrue(counted(LlmStatistics.Count.CHIPS) >= chips + 3)
        val shown = counted(LlmStatistics.Count.CHIPS)
        call("showSuggestions")
        assertEquals("a chip that stays counts once", shown, counted(LlmStatistics.Count.CHIPS))
        call("onSuggestionClicked", bar().first { it.fromLlm })
        assertEquals(1L, counted(LlmStatistics.Count.TAPS))
        assertEquals(1L, counted(LlmStatistics.Count.LLM_TAPS))
    }
    
    @Test
    fun `the line in the space bar shows whether the model really runs`() {
        val view = field("keyboardView") as AdaptKeyboardView
        type("wir ")
        assertTrue(view.llmRunning)
        inject(AdaptKeyService::class.java, "isPasswordField", true)
        call("updateSpaceLabel")
        assertFalse(view.llmRunning)
        inject(AdaptKeyService::class.java, "isPasswordField", false)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.MALAY)
        call("updateSpaceLabel")
        assertFalse("not measured", view.llmRunning)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.ENGLISH)
        call("updateSpaceLabel")
        assertTrue("no word forms, but the other tasks", view.llmRunning)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        call("updateSpaceLabel")
        assertTrue(view.llmRunning)
        val settings = field("settings") as de.froehlichmedia.adaptkey.settings.AdaptSettings
        inject(AdaptKeyService::class.java, "settings", settings.copy(llmEnabled = false))
        call("updateSpaceLabel")
        assertFalse(view.llmRunning)
    }
    
    /** Types "wir gehen tiesig" with "riesig" in the dictionary, pauses, and ends the word. */
    private fun typeUnknownWord(preferred: String): String {
        native.preferred = setOf(preferred)
        val store = field("dictionaryStore") as de.froehlichmedia.adaptkey.dictionary.DictionaryStore
        type("wir gehen ")
        listOf(store, field("dictionaryStore")).distinct().forEach { (it as InMemoryDictionaryStore).putWord(WordEntry("riesig", 9000L)) }
        type("tiesig")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        settle()
        shadowOf(Looper.getMainLooper()).idle()
        val pending = (field("controller") as SuggestionController).showsVerbatimChip
        type(" ")
        return connection.editable.toString().trim().substringAfterLast(' ') + if (pending) " announced" else ""
    }
    
    @Test
    fun `a correction the model finds much better is made`() {
        assertEquals("riesig announced", typeUnknownWord("riesig"))
        assertEquals(listOf(1L, 0L), listOf(counted(LlmStatistics.Count.CORRECTIONS), counted(LlmStatistics.Count.PREVENTED_CORRECTIONS)))
    }
    
    @Test
    fun `an unknown word that fits the sentence stays as typed`() {
        assertEquals("tiesig", typeUnknownWord("tiesig"))
        assertEquals(listOf(1L, 1L), listOf(counted(LlmStatistics.Count.CORRECTIONS), counted(LlmStatistics.Count.PREVENTED_CORRECTIONS)))
    }
    
    /** Types "wir gehen tiesig" with two equally close words in the dictionary, pauses, and ends the word. */
    private fun typeWithTwoCorrections(preferred: String): String {
        native.preferred = setOf(preferred)
        native.disliked = setOf("tiesig", "Tiesig")
        type("wir gehen ")
        val stores = listOf(field("dictionaryStore"), field("dictionaryStore")).distinct()
        stores.forEach { store -> listOf(WordEntry("riesig", 9000L), WordEntry("ziesig", 5000L)).forEach { (store as InMemoryDictionaryStore).putWord(it) } }
        type("tiesig")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        settle()
        shadowOf(Looper.getMainLooper()).idle()
        val announced = bar().filter { it.word.lowercase() in setOf("riesig", "ziesig") }.joinToString(",") { it.word + if (it.fromLlm) "*" else "" }
        type(" ")
        return connection.editable.toString().trim().substringAfterLast(' ') + " " + announced
    }
    
    @Test
    fun `among equally close corrections the model may prefer the rarer one`() {
        assertEquals("ziesig", typeWithTwoCorrections("ziesig").substringBefore(' '))
        assertEquals(1L, counted(LlmStatistics.Count.CORRECTIONS))
        assertEquals(0L, counted(LlmStatistics.Count.PREVENTED_CORRECTIONS))
    }
    
    @Test
    fun `without a preference the more frequent correction stays`() {
        assertEquals("riesig", typeWithTwoCorrections("riesig").substringBefore(' '))
    }
    
    @Test
    fun `the preferred correction is announced in amber`() {
        assertTrue(typeWithTwoCorrections("ziesig").substringAfter(' ').startsWith("ziesig*"))
    }
    
    /** Types "wir gehen" and an English word with "bitte" and "das" in the German dictionary, pauses, and ends the word. */
    private fun typeNearMiss(typed: String, preferred: String): String {
        native.preferred = setOf(preferred)
        native.disliked = setOf(typed, typed.replaceFirstChar { it.uppercaseChar() }).minus(preferred)
        type("wir gehen ")
        @Suppress("UNCHECKED_CAST")
        val stores = field("stores") as Map<Language, InMemoryDictionaryStore>
        listOf("bitte" to 15_000L, "das" to 250_000L).forEach { (word, frequency) -> stores.getValue(Language.GERMAN).putWord(WordEntry(word, frequency)) }
        listOf("bite" to 450L, "day" to 11_920L).forEach { (word, frequency) -> stores.getValue(Language.ENGLISH).putWord(WordEntry(word, frequency)) }
        type(typed)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        settle()
        shadowOf(Looper.getMainLooper()).idle()
        type(" ")
        return connection.editable.toString().trim().substringAfterLast(' ')
    }
    
    @Test
    fun `D-687 a missing double consonant is corrected unless the English word fits better`() {
        assertEquals("bitte", typeNearMiss("bite", "bitte"))
        assertEquals("bite", typeNearMiss("bite", "bite"))
    }
    
    @Test
    fun `D-687 a neighbouring key is corrected only if the German word fits clearly better`() {
        assertEquals("day", typeNearMiss("day", "day"))
        assertEquals("das", typeNearMiss("day", "das"))
    }
    
    @Test
    fun `D-687 without the model a neighbouring key stays and a double consonant is corrected`() {
        val settings = field("settings") as de.froehlichmedia.adaptkey.settings.AdaptSettings
        inject(AdaptKeyService::class.java, "settings", settings.copy(llmEnabled = false))
        assertEquals(listOf("day", "bitte"), listOf(typeNearMiss("day", "das"), typeNearMiss("bite", "bite")))
    }
    
    @Test
    fun `D-687 a word taken back stays as typed`() {
        assertEquals("bitte", typeNearMiss("bite", "bitte"))
        assertEquals(true, call("performAutocorrectUndo", connection, false))
        assertEquals("wir gehen bite ", connection.editable.toString())
        type("bite ")
        assertEquals("wir gehen bite bite ", connection.editable.toString())
    }
    
    @Test
    fun `D-687 a retired entry of the shipped blacklist disappears, the user's own stays`() {
        val shipped = InMemoryDictionaryStore().apply { blacklist("due", de.froehlichmedia.adaptkey.dictionary.BlacklistCategory.BUNDLED) }
        val own = InMemoryDictionaryStore().apply { blacklist("due", de.froehlichmedia.adaptkey.dictionary.BlacklistCategory.USER) }
        call("seedBundledBlacklist", Language.GERMAN, shipped)
        call("seedBundledBlacklist", Language.GERMAN, own)
        assertEquals(listOf(false, true, true), listOf(shipped.isBlacklisted("due"), own.isBlacklisted("due"), shipped.isBlacklisted("sue")))
    }
    
    /** Types an unknown word into the English dictionary, which has no word forms. */
    private fun typeInEnglish(preferred: String): String {
        val english = InMemoryDictionaryStore()
        for (word in listOf("we", "are", "going")) {
            english.putWord(WordEntry(word, 1000L))
        }
        call("installStores", mapOf(Language.ENGLISH to english))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.ENGLISH)
        native.preferred = setOf(preferred)
        type("we are going ")
        assertEquals("nothing is asked about the case", emptyList<String>(), native.asked)
        english.putWord(WordEntry("round", 9000L))
        type("rounf")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        settle()
        shadowOf(Looper.getMainLooper()).idle()
        type(" ")
        return connection.editable.toString().trim().substringAfterLast(' ')
    }
    
    @Test
    fun `English has the brake but no question about the case`() {
        assertEquals("rounf", typeInEnglish("rounf"))
        assertTrue(native.asked.isNotEmpty() && native.asked.all { it.endsWith("|rounf") })
    }
    
    @Test
    fun `a better correction is made in English too`() {
        assertEquals("round", typeInEnglish("round"))
    }
    
    @Test
    fun `without the switch nothing is asked and nothing changes`() {
        val settings = field("settings") as de.froehlichmedia.adaptkey.settings.AdaptSettings
        inject(AdaptKeyService::class.java, "settings", settings.copy(llmEnabled = false))
        type("wir gehen mit den ")
        assertEquals(emptyList<String>(), native.asked)
        assertEquals(listOf("Kind", "Hund", "und"), bar().map { it.word })
        assertEquals(0L, counted(LlmStatistics.Count.CHIPS))
    }
    
    @Test
    fun `the caret passing through words asks nothing until it rests`() {
        type("wir gehen mit den kinder ")
        val asked = native.asked.size
        for (caret in listOf(20, 19, 15, 12, 7, 6)) {
            connection.setSelection(caret, caret)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
            settle()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
            settle()
        }
        assertEquals("the word under the caret is taken up at every stop", "gehen", (field("composing") as CharSequence).toString())
        assertEquals(asked, native.asked.size)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        settle()
        assertEquals(asked + 1, native.asked.size)
        assertTrue(native.asked.last(), native.asked.last().startsWith("\nwir|"))
    }
    
    @Test
    fun `a tap into a word asks once and typing on keeps the answer`() {
        type("wir gehen mit den kinder ")
        val asked = native.asked.size
        connection.setSelection(21, 21)
        service.onUpdateSelection(0, 0, 21, 21, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        settle()
        assertEquals(asked + 1, native.asked.size)
        assertTrue(native.asked.last(), native.asked.last().startsWith("\nwir gehen mit den|"))
        assertEquals(listOf("Kindern"), bar().map { it.word }.filter { it.startsWith("Kind") })
    }
    
    @Test
    fun `the answer changes the words in the bar without another search`() {
        type("wir gehen mit den kin ")
        connection.setSelection(21, 21)
        service.onUpdateSelection(0, 0, 21, 21, -1, -1)
        // Both searches, the quick and the thorough one, are done; the caret has not rested long enough for a question yet.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(330))
        settle()
        val searched = checkNotNull(field("typedWords"))
        assertEquals(listOf("Kind", "Kinder"), bar().map { it.word }.filter { it.startsWith("Kind") }.sorted())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        settle()
        assertEquals(listOf("Kindern"), bar().map { it.word }.filter { it.startsWith("Kind") })
        assertSame(searched, field("typedWords"))
    }
    
    @Test
    fun `lifting the finger after the cursor gesture takes up the word and asks at once`() {
        type("wir gehen mit den kinder ")
        val asked = native.asked.size
        val gesture = (field("keyboardView") as AdaptKeyboardView).onCursorControlListener!!
        gesture.onCursorControlArmed()
        for (caret in listOf(23, 22, 21)) {
            connection.setSelection(caret, caret)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        }
        settle()
        assertEquals(asked, native.asked.size)
        gesture.onCursorControlEnded()
        settle()
        assertEquals("kinder", (field("composing") as CharSequence).toString())
        assertEquals(asked + 1, native.asked.size)
        assertTrue("suggestions are back", bar().isNotEmpty())
    }
}
