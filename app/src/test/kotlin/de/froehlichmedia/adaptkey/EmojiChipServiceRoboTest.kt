// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.Selection
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.dictionary.LanguagePackImport
import de.froehlichmedia.adaptkey.dictionary.LanguagePackInstaller
import de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.emoji.FavoriteEmojiStore
import de.froehlichmedia.adaptkey.glide.GlideCandidate
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.LanguageProfileLoader
import de.froehlichmedia.adaptkey.onboarding.FeatureTipId
import de.froehlichmedia.adaptkey.onboarding.FeatureTipStore
import de.froehlichmedia.adaptkey.settings.AdaptSettings
import de.froehlichmedia.adaptkey.suggestion.SuggestionConfig
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import java.io.File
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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** D-682: the emoji chip in the real service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiChipServiceRoboTest {
    
    private val german = InMemoryDictionaryStore()
    private val english = InMemoryDictionaryStore()
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        for (word in listOf("wir", "haben", "einen", "und", "danken", "hunden", "gift", "schwimme")) {
            german.putWord(WordEntry(word, 5000L))
        }
        for (word in listOf("Hund", "Danke", "Schwimmen")) {
            german.putWord(WordEntry(word, 5000L, setOf(PartOfSpeech.NOUN)))
        }
        LanguagePackStorage.emojiFile(service, Language.GERMAN).apply { parentFile!!.mkdirs() }
            .writeText("C\thund\t🐶\nC\tdanke\t🙏\nC\tschwimmen\t🏊\n")
        inject(AdaptKeyService::class.java, "languageProfiles", LanguageProfileLoader.loadProfiles(service))
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        // Its tip would take over the bar.
        FeatureTipStore.markShown(service, FeatureTipId.EMOJI_CHIP)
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
    
    private fun enter(inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, imeOptions: Int = 0) {
        val info = EditorInfo()
        info.packageName = "test.app"
        info.inputType = inputType
        info.imeOptions = imeOptions
        service.onStartInput(info, false)
        type("wir ")
    }
    
    private fun type(text: String) {
        for (char in text) {
            val key = if (char == ' ') Key(" ", KeyCode.SPACE) else Key(char.toString(), KeyCode.CHAR, char)
            call("handleKey", key, 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
            val caret = Selection.getSelectionEnd(connection.editable)
            service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        }
        repeat(4) {
            for (executor in listOf("suggestExecutor", "expensiveSuggestionExecutor", "emojiSearchExecutor")) {
                (field(executor) as ExecutorService).submit {}.get()
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        }
        // The words of the language arrive after the first word; the bar shows them with its next refresh.
        call("showSuggestions")
    }
    
    private fun chips(): List<SuggestionController.DisplayItem> =
        (field("lastPushedSuggestionItems") as List<*>?).orEmpty().map { it as SuggestionController.DisplayItem }
    
    private fun emojiChip() = chips().singleOrNull { it.kind == SuggestionController.Kind.EMOJI_CHIP }
    
    private fun uses(emoji: String) = FavoriteEmojiStore.load(service).filter { it.emoji == emoji }.sumOf { it.count }
    
    @Test
    fun `the chip appears with the last letter only and in a visible place`() {
        enter()
        type("hun")
        assertNull(emojiChip())
        type("d")
        assertEquals("🐶", emojiChip()!!.word)
        assertTrue(chips().indexOf(emojiChip()) <= 2)
        type("en")
        assertNull(emojiChip())
    }
    
    @Test
    fun `an English word has no chip in German`() {
        enter()
        type("gift")
        assertNull(emojiChip())
    }
    
    private fun text() = connection.editable.toString()
    
    private fun tapChip() {
        call("onSuggestionClicked", emojiChip()!!)
        val caret = Selection.getSelectionEnd(connection.editable)
        service.onUpdateSelection(0, 0, caret, caret, -1, -1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
    }
    
    private fun backspace(after: Long) {
        SystemClock.sleep(after)
        call("handleKey", Key("", KeyCode.DELETE), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
    }
    
    private fun undoByDoubleTap(on: Boolean) {
        inject(AdaptKeyService::class.java, "settings", (field("settings") as AdaptSettings).copy(doubleTapBackspaceUndo = on))
    }
    
    @Test
    fun `before the space the emoji replaces the word, which is not learned`() {
        enter()
        type("hund")
        val before = uses("🐶")
        val generation = german.writeGeneration()
        tapChip()
        assertEquals("wir 🐶", text().lowercase())
        assertEquals("", field("composing").toString())
        assertEquals(before + 1, uses("🐶"))
        assertEquals(generation, german.writeGeneration())
        assertNull(emojiChip())
    }
    
    @Test
    fun `behind the space the emoji is appended`() {
        enter()
        type("hund ")
        assertEquals("🐶", emojiChip()!!.word)
        tapChip()
        assertEquals("wir hund 🐶", text().lowercase())
        assertNull(emojiChip())
        type(" ")
        assertNull(emojiChip())
    }
    
    @Test
    fun `the next letter ends the chip of a finished word`() {
        enter()
        type("hund ")
        type("w")
        assertNull(emojiChip())
    }
    
    @Test
    fun `an emoji put between two words keeps them apart`() {
        enter()
        type("hund ")
        connection.commitText("wir", 1)
        Selection.setSelection(connection.editable, text().length - 3)
        call("showSuggestions")
        tapChip()
        assertEquals("wir hund 🐶 wir", text().lowercase())
    }
    
    @Test
    fun `one Backspace brings the word back`() {
        undoByDoubleTap(false)
        enter()
        undoByDoubleTap(false)
        type("hund")
        tapChip()
        backspace(after = 2000)
        assertEquals("wir hund", text().lowercase())
    }
    
    @Test
    fun `two fast Backspaces bring the word back if set so`() {
        enter()
        undoByDoubleTap(true)
        type("hund")
        tapChip()
        backspace(after = 2000)
        assertEquals("wir ", text().lowercase())
        backspace(after = 50)
        assertEquals("wir hund", text().lowercase())
    }
    
    @Test
    fun `two slow Backspaces only delete`() {
        enter()
        undoByDoubleTap(true)
        type("hund")
        tapChip()
        backspace(after = 2000)
        backspace(after = 2000)
        assertEquals("wir", text().lowercase())
    }
    
    @Test
    fun `the chip has the tone of the panel`() {
        enter()
        inject(AdaptKeyService::class.java, "emojiTone", 3)
        type("schwimmen")
        assertEquals("🏊🏽", emojiChip()!!.word)
    }
    
    @Test
    fun `an incognito field keeps the chip but counts nothing`() {
        enter(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        type("hund")
        val before = uses("🐶")
        call("onSuggestionClicked", emojiChip()!!)
        assertEquals("wir 🐶", text().lowercase())
        assertEquals(before, uses("🐶"))
    }
    
    @Test
    fun `no chip in a password field or when switched off`() {
        enter(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        type("hund")
        assertNull(emojiChip())
        enter()
        inject(AdaptKeyService::class.java, "config", SuggestionConfig(showEmojiChips = false))
        type("hund")
        assertNull(emojiChip())
    }
    
    @Test
    fun `no chip beside a pending correction`() {
        enter()
        type("hund")
        (field("controller") as SuggestionController).let { controller ->
            SuggestionController::class.java.getDeclaredField("pendingReplacement").apply { isAccessible = true }.set(controller, "Hunden")
        }
        call("showSuggestions")
        assertNull(emojiChip())
    }
    
    @Test
    fun `a finished glide stroke offers the emoji and keeps its word`() {
        enter()
        type("hund")
        inject(AdaptKeyService::class.java, "glideSessionActive", true)
        val candidates = listOf(GlideCandidate("Hund", 1.0, 0.0))
        call("showGlideChips", candidates, null)
        assertNull(emojiChip())
        inject(AdaptKeyService::class.java, "glideSessionActive", false)
        call("showGlideChips", candidates, null)
        assertEquals("🐶", emojiChip()!!.word)
    }
    
    private fun importPack(version: Int, emoji: String) {
        val archive = File.createTempFile("pack", ".zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            for ((name, text) in listOf("dict.tsv" to "Danke\t5000\tNOUN\nwir\t9000\tOTHER\n", "forms.tsv" to "#forms\t1\n",
                "emoji.tsv" to emoji, "version.txt" to "$version\nde\n3\n")) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        val entry = LanguagePackCatalog.ENTRIES.single { it.language == Language.GERMAN }
        assertEquals(LanguagePackInstaller.VersionCheck.INSTALL, LanguagePackImport.run(service, archive, entry).check)
        archive.delete()
        // The service answers a changed pack with new stores, see loadDictionariesAsync().
        call("installStores", mapOf(Language.ENGLISH to english, Language.GERMAN to german))
    }
    
    @Test
    fun `an updated pack brings its words to the running keyboard`() {
        val emoji = listOf("../dictionaries/de/emoji.tsv", "dictionaries/de/emoji.tsv").map(::File).first { it.exists() }.readText()
        importPack(81, emoji.lineSequence().filterNot { it.startsWith("C\t") }.joinToString("\n"))
        enter()
        type("danke")
        assertNull(emojiChip())
        type(" ")
        importPack(82, emoji)
        type("wir ")
        type("danke")
        assertEquals("🙏", emojiChip()!!.word)
    }
}
