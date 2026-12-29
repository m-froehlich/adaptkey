// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.os.Looper
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.inputmethodservice.InputMethodService
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.SuggestionController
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

/**
 * D-703: the emoji search in the real service, with the built-in English terms and a language pack.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiSearchServiceRoboTest {
    
    private lateinit var service: AdaptKeyService
    private lateinit var connection: BaseInputConnection
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        val terms = LanguagePackStorage.emojiFile(service, Language.GERMAN)
        terms.parentFile!!.mkdirs()
        terms.writeText("S\t❤️\trotes herz|herz\nS\t👋\twinkende hand|gruß\n")
        field("languageProfiles").set(service, emptyMap<Any, Any>())
        field("emojiDataset").set(service, EmojiDatasetLoader.load(service))
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to InMemoryDictionaryStore()))
        service.onCreateInputView()
        connection = BaseInputConnection(View(RuntimeEnvironment.getApplication()), true)
        InputMethodService::class.java.getDeclaredField("mStartedInputConnection").apply { isAccessible = true }.set(service, connection)
    }
    
    private fun field(name: String) = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }
    
    private fun call(name: String, vararg args: Any) {
        AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    /** Waits until the background has answered, by queueing behind it. */
    private fun settle() {
        (field("emojiSearchExecutor").get(service) as ExecutorService).submit {}.get(30, TimeUnit.SECONDS)
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun type(text: String) = text.forEach { call("handleEmojiSearchKey", Key(it.toString(), KeyCode.CHAR, it)) }
    
    @Suppress("UNCHECKED_CAST")
    private fun results(): List<String> = (field("lastPushedSuggestionItems").get(service) as List<SuggestionController.DisplayItem>)
        .filter { it.kind == SuggestionController.Kind.EMOJI_SEARCH_RESULT }.map { it.word }
    
    @Test
    fun `German and English words are found, in the remembered tone`() {
        field("emojiTone").set(service, 3)
        call("enterEmojiSearch")
        type("gruss")
        settle()
        assertEquals("👋🏽", results().first())
        
        repeat(5) { call("handleEmojiSearchKey", Key("", KeyCode.DELETE)) }
        type("coffee")
        settle()
        assertEquals("☕", results().first())
        assertEquals("", connection.editable.toString())
    }
    
    @Test
    fun `leaving the search before the answer brings no results`() {
        call("enterEmojiSearch")
        type("herz")
        call("exitEmojiSearch")
        settle()
        assertTrue(field("lastPushedSuggestionItems").get(service).let { it == null || results().isEmpty() })
    }
    
    @Test
    fun `opening the panel loads the terms, closing it releases them`() {
        val loaded = field("emojiSearcher").get(service).let { searcher ->
            searcher.javaClass.getDeclaredField("loaded").apply { isAccessible = true }.get(searcher) as Map<*, *>
        }
        AdaptKeyService::class.java.declaredMethods.single { it.name == "setSurfaceNow" }.apply { isAccessible = true }.let { open ->
            open.invoke(service, InputSurface.EMOJI, true, 1)
            settle()
            assertEquals(setOf(Language.ENGLISH, Language.GERMAN), loaded.keys)
            open.invoke(service, InputSurface.LETTERS, false, 1)
            settle()
            assertTrue(loaded.isEmpty())
        }
    }
}
