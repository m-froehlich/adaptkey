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
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.PendingLearnStore
import de.froehlichmedia.adaptkey.dictionary.SpellingEvidence
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.settings.AdaptSettings
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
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

/** D-684: the three levels for foreign words and the second language's chip, in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecondLanguageServiceRoboTest {
    
    private val german = InMemoryDictionaryStore()
    private val english = InMemoryDictionaryStore()
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        for (word in listOf("wir", "haben", "das", "schon", "wird", "whatsappen", "whatsapp", "whatsappt")) {
            german.putWord(WordEntry(word, 5000L))
        }
        for (word in listOf("whatever", "word", "we", "have", "the", "already", "with", "this")) {
            english.putWord(WordEntry(word, 5000L))
        }
        english.putWord(WordEntry("Monday", 5000L, setOf(PartOfSpeech.PROPER_NOUN)))
        inject(AdaptKeyService::class.java, "languageProfiles", LanguageProfileLoader.loadProfiles(service))
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        // Its tip would take over the bar.
        FeatureTipStore.markShown(service, FeatureTipId.SECOND_LANGUAGE)
        ActiveLanguageStore.save(service, Language.GERMAN, explicit = false)
        call("installStores", mapOf(Language.ENGLISH to english, Language.GERMAN to german))
        val root = service.onCreateInputView()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), true)
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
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
    
    private fun enter(level: ForeignWordLevel, inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE) {
        val info = EditorInfo()
        info.packageName = "test.app"
        info.inputType = inputType
        service.onStartInput(info, false)
        inject(AdaptKeyService::class.java, "settings", (field("settings") as AdaptSettings).copy(foreignWordLevel = level))
    }
    
    private fun type(text: String) {
        for (char in text) {
            val key = if (char == ' ') Key(" ", KeyCode.SPACE) else Key(char.toString(), KeyCode.CHAR, char)
            call("handleKey", key, 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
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
    
    private fun foreignChip() = chips().singleOrNull { it.kind == SuggestionController.Kind.SECOND_LANGUAGE }
    
    private fun awaitWrites() = field("dictionaryWriter")!!.let { it.javaClass.getMethod("awaitIdle").invoke(it) }
    
    @Test
    fun `the chip stands in third place at Vorschlagen only`() {
        enter(ForeignWordLevel.SUGGEST)
        type("wir haben what")
        assertEquals(2, chips().indexOfFirst { it.kind == SuggestionController.Kind.SECOND_LANGUAGE })
        assertEquals("whatever", foreignChip()!!.word)
        assertEquals("EN", foreignChip()!!.languageLabel)
    }
    
    @Test
    fun `no chip at the other levels`() {
        for (level in listOf(ForeignWordLevel.ACCEPT, ForeignWordLevel.CORRECT)) {
            enter(level)
            type("wir haben what")
            assertNull(level.name, foreignChip())
            assertTrue(level.name, chips().any { it.word.equals("whatsapp", ignoreCase = true) })
            type(" ")
        }
    }
    
    @Test
    fun `a tap inserts the word as shown and writes nothing`() {
        enter(ForeignWordLevel.SUGGEST)
        type("wir haben ")
        awaitWrites()
        inject(AdaptKeyService::class.java, "consecutiveForeignWords", 3)
        val generations = german.writeGeneration() to english.writeGeneration()
        type("mond")
        call("onSuggestionClicked", foreignChip()!!)
        awaitWrites()
        assertTrue(connection.editable.toString(), connection.editable.toString().endsWith("haben Monday "))
        assertEquals(generations, german.writeGeneration() to english.writeGeneration())
        assertEquals(0, PendingLearnStore.count(service, "Monday"))
        assertNull(field("previousWord"))
        assertNull(field("previousPreviousWord"))
        assertEquals(3, field("consecutiveForeignWords"))
        // The next word must not be learned as following the English one.
        type("das ")
        awaitWrites()
        assertEquals(0L, german.learnedBigramFrequency("Monday", "das"))
    }
    
    @Test
    fun `no chip in a password field`() {
        enter(ForeignWordLevel.SUGGEST, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        type("what")
        assertNull(foreignChip())
    }
    
    @Test
    fun `an English word in a German text is corrected at Korrigieren only`() {
        for ((level, expected) in listOf(ForeignWordLevel.ACCEPT to "word ", ForeignWordLevel.SUGGEST to "word ", ForeignWordLevel.CORRECT to "wird ")) {
            enter(level)
            type("das word ")
            assertTrue("$level: ${connection.editable}", connection.editable.toString().endsWith(expected))
        }
    }
    
    @Test
    fun `an English text stays with the active language at Korrigieren`() {
        val context = "we have the word already and this is with the other people who were there "
        for ((level, language) in listOf(ForeignWordLevel.ACCEPT to Language.ENGLISH, ForeignWordLevel.CORRECT to Language.GERMAN)) {
            enter(level)
            val choice = call("resolveDict", context)!!
            assertEquals(level.name, language, choice.javaClass.getMethod("getLanguage").invoke(choice))
            assertEquals(level.name, false, choice.javaClass.getMethod("getSuppressAutocorrect").invoke(choice))
        }
    }
    
    @Test
    fun `an English word is learned at Korrigieren only`() {
        for ((level, count) in listOf(ForeignWordLevel.ACCEPT to 0, ForeignWordLevel.CORRECT to 1)) {
            enter(level)
            call("selectActiveDictionary", "das ")
            assertTrue(field("dictionaryStore") !== english)
            call("learnWord", "already", SpellingEvidence.TYPED)
            assertEquals(level.name, count, PendingLearnStore.count(service, "already"))
        }
    }
}
