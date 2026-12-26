// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.InputConnection
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.glide.GlidePoint
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.llama.LlamaNwpEngine
import de.froehlichmedia.adaptkey.prediction.llama.LlmSession
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService

/**
 * D-690: the release of a glide stroke evaluates the complete stroke, not only the part the last throttled live pass
 * saw. Drives the real service through the view's glide listener; the recognizer's executor and the main looper are
 * drained explicitly, so no test depends on timing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlideReleaseRoboTest {
    
    private lateinit var service: AdaptKeyService
    private lateinit var view: AdaptKeyboardView
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(): onCreate() imports the real dictionaries in the background and would replace
        // the small store used here.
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
        view = field(AdaptKeyService::class.java, "keyboardView") as AdaptKeyboardView
        connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), true)
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        view.shifted = false
    }
    
    private fun field(owner: Class<*>, name: String): Any? {
        return owner.getDeclaredField(name).apply { isAccessible = true }.get(service)
    }
    
    private fun inject(owner: Class<*>, name: String, value: Any) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any) {
        AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    /** The straight stroke through the key centres of [letters], up to and including the last one. */
    private fun stroke(letters: String): List<GlidePoint> {
        val centers = letters.map { view.glideKeyGeometry().centerOf(it)!! }
        return centers.zipWithNext().flatMap { (a, b) ->
            (0..10).map { GlidePoint(a.x + (b.x - a.x) * it / 10, a.y + (b.y - a.y) * it / 10) }
        }
    }
    
    private fun awaitRecognition() {
        (field(AdaptKeyService::class.java, "glideExecutor") as ExecutorService).submit {}.get()
    }
    
    private fun deliverResults() {
        awaitRecognition()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    /** Claims a stroke whose last live pass ended on the `l` of "hell". */
    private fun glideLiveHell() {
        view.onGlideListener!!.onGlideStrokeStarted()
        view.onGlideListener!!.onGlideUpdate(stroke("hel"))
        deliverResults()
        assertEquals("hell", text())
    }
    
    private fun release() {
        view.onGlideListener!!.onGlideReleased(stroke("helo"), "helo")
    }
    
    private fun text(): String = connection.editable.toString()
    
    private fun composing(): String {
        val start = BaseInputConnection.getComposingSpanStart(connection.editable!!)
        val end = BaseInputConnection.getComposingSpanEnd(connection.editable!!)
        return if (start < 0) "" else text().substring(start, end)
    }
    
    private fun backspace() = call("handleBackspace", connection as InputConnection)
    
    private fun boundary() = call("finalizePendingGlideCommit", connection as InputConnection)
    
    @Test
    fun `points after the last live pass decide the released word`() {
        glideLiveHell()
        release()
        deliverResults()
        assertEquals("hello", text())
        assertEquals("the word must stay a provisional preview (D-536)", "hello", composing())
        boundary()
        assertEquals("hello ", text())
    }
    
    @Test
    fun `a release before any live result still yields the complete word`() {
        view.onGlideListener!!.onGlideStrokeStarted()
        release()
        deliverResults()
        assertEquals("hello", composing())
        boundary()
        assertEquals("hello ", text())
    }
    
    @Test
    fun `a pre-armed Shift capitalises the complete word`() {
        glideLiveHell()
        view.shifted = true
        release()
        deliverResults()
        boundary()
        assertEquals("Hello ", text())
    }
    
    @Test
    fun `a word boundary before the result is delivered commits the complete word once`() {
        glideLiveHell()
        release()
        awaitRecognition()
        boundary()
        assertEquals("hello ", text())
        deliverResults()
        assertEquals("hello ", text())
    }
    
    @Test
    fun `the next stroke before the result is delivered commits the complete word`() {
        glideLiveHell()
        release()
        awaitRecognition()
        view.onGlideListener!!.onGlideStrokeStarted()
        deliverResults()
        assertEquals("hello ", text())
        assertEquals("", composing())
    }
    
    @Test
    fun `a word boundary does not wait forever and a late result overwrites nothing`() {
        glideLiveHell()
        val blocker = CountDownLatch(1)
        (field(AdaptKeyService::class.java, "glideExecutor") as ExecutorService).execute { blocker.await() }
        release()
        boundary()
        assertEquals("hell ", text())
        blocker.countDown()
        deliverResults()
        assertEquals("hell ", text())
    }
    
    @Test
    fun `a Backspace before the result is delivered keeps the edited preview`() {
        glideLiveHell()
        release()
        backspace()
        deliverResults()
        assertEquals("hel", text())
        assertEquals("hel", composing())
    }
    
    @Test
    fun `a chip tap before the result is delivered keeps the tapped word`() {
        glideLiveHell()
        release()
        call("onSuggestionClicked", SuggestionController.DisplayItem("hell", SuggestionController.Kind.GLIDE_CANDIDATE, "hell"))
        deliverResults()
        assertEquals("hell ", text())
        assertEquals("", composing())
    }
    
    private class FakeNative(private val preferred: String) : LlamaNwpEngine.Native {
        
        val asked = ArrayList<List<String>>()
        
        override fun loadModel(path: String, nCtx: Int, nThreads: Int): Boolean = true
        
        override fun scoreForms(text: String, forms: List<String>, budgetMs: Int, request: Int): FloatArray {
            asked.add(listOf(text) + forms)
            return floatArrayOf(LlamaNwpEngine.STATUS_OK) + forms.map { if (it == preferred) 0f else -5f }
        }
        
        override fun cancelScoring(request: Int) = Unit
        
        override fun getCpuVariant(): String = "test"
        
        override fun close() = Unit
    }
    
    /** A German field with "ich warte auf " in it, "doch" and "dich" in the dictionary, and a model that prefers one word. */
    private fun withModel(preferred: String): FakeNative {
        val native = FakeNative(preferred)
        val store = InMemoryDictionaryStore()
        store.putWord(WordEntry("doch", 9000L))
        store.putWord(WordEntry("dich", 1000L))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        inject(AdaptKeyService::class.java, "llmSession", LlmSession(LlamaNwpEngine.create(native), { "/model.gguf" }, { 0L }))
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to store))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        inject(AdaptKeyService::class.java, "dictionaryStore", store)
        inject(AdaptKeyService::class.java, "llmModelStamp", 1L)
        connection.commitText("ich warte auf ", 1)
        return native
    }
    
    /** A stroke whose third point lies between "o" and "i", so that both words fit equally well. */
    private fun ambiguousStroke(): List<GlidePoint> {
        val keys = view.glideKeyGeometry()
        val (o, i) = keys.centerOf('o')!! to keys.centerOf('i')!!
        val between = GlidePoint((o.x + i.x) / 2, (o.y + i.y) / 2)
        val path = listOf(keys.centerOf('d')!!, between, keys.centerOf('c')!!, keys.centerOf('h')!!)
        return path.zipWithNext().flatMap { (a, b) -> (0..10).map { GlidePoint(a.x + (b.x - a.x) * it / 10, a.y + (b.y - a.y) * it / 10) } }
    }
    
    private fun awaitModel() {
        (field(AdaptKeyService::class.java, "llmExecutor") as ExecutorService).submit {}.get()
    }
    
    private fun glideAmbiguously() {
        view.onGlideListener!!.onGlideStrokeStarted()
        view.onGlideListener!!.onGlideUpdate(ambiguousStroke())
        deliverResults()
        assertEquals("doch", composing())
        view.onGlideListener!!.onGlideReleased(ambiguousStroke(), "doch")
        deliverResults()
    }
    
    @Suppress("UNCHECKED_CAST")
    private fun chips() = field(AdaptKeyService::class.java, "lastPushedSuggestionItems") as List<SuggestionController.DisplayItem>
    
    @Test
    fun `the model decides between words of the same shape, in amber`() {
        val native = withModel("dich")
        glideAmbiguously()
        awaitModel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("dich", composing())
        assertEquals(listOf("dich", "doch"), chips().take(2).map { it.word })
        assertEquals(listOf(true, false), chips().take(2).map { it.fromLlm })
        assertEquals(listOf("\nich warte auf", "doch", "dich"), native.asked.last())
        boundary()
        assertEquals("ich warte auf dich ", text())
    }
    
    @Test
    fun `without a clear preference the best shape stays`() {
        withModel("doch")
        glideAmbiguously()
        awaitModel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("doch", composing())
        assertEquals(false, chips().any { it.fromLlm })
    }
    
    @Test
    fun `an answer after the word boundary changes nothing`() {
        withModel("dich")
        val blocker = CountDownLatch(1)
        (field(AdaptKeyService::class.java, "llmExecutor") as ExecutorService).execute { blocker.await() }
        glideAmbiguously()
        boundary()
        assertEquals("ich warte auf doch ", text())
        blocker.countDown()
        awaitModel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("ich warte auf doch ", text())
    }
    
    @Test
    fun `an answer after the waiting time still changes an unchanged preview`() {
        withModel("dich")
        val blocker = CountDownLatch(1)
        (field(AdaptKeyService::class.java, "llmExecutor") as ExecutorService).execute { blocker.await() }
        glideAmbiguously()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        assertEquals("doch", composing())
        blocker.countDown()
        awaitModel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("dich", composing())
        boundary()
        assertEquals("ich warte auf dich ", text())
    }
}
