// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.text.Selection
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.Key
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import de.froehlichmedia.adaptkey.keyboard.SymbolLayout
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.touch.AmbiguityResult
import de.froehlichmedia.adaptkey.touch.TapAmbiguity
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-720: minus, sign flip and decimal comma in real text fields with Android's own character filters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "de-rDE")
class NumericFieldRoboTest {
    
    private val decimal = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
    private lateinit var service: AdaptKeyService
    private lateinit var field: EditText
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        inject(AdaptKeyService::class.java, "languageProfiles", emptyMap<Any, Any>())
        inject(AdaptKeyService::class.java, "emojiDataset", EmojiDatasetLoader.load(service))
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore(), Language.GERMAN to InMemoryDictionaryStore()))
        val root = service.onCreateInputView()
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        inject(AdaptKeyService::class.java, "activeLanguage", Language.GERMAN)
    }
    
    private fun inject(owner: Class<*>, name: String, value: Any?) {
        owner.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any?): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    private fun open(inputType: Int, text: String = "") {
        field = EditText(RuntimeEnvironment.getApplication())
        field.inputType = inputType
        field.setText(text)
        Selection.setSelection(field.text, field.text.length)
        val info = EditorInfo()
        val connection: InputConnection = checkNotNull(field.onCreateInputConnection(info))
        inject(InputMethodService::class.java, "mStartedInputConnection", connection)
        inject(InputMethodService::class.java, "mInputEditorInfo", info)
    }
    
    private fun key(char: Char) = Key(label = char.toString(), code = KeyCode.CHAR, char = char)
    
    private fun type(text: String) {
        for (char in text) {
            call("handleKey", key(char), 0f, 0f, AmbiguityResult(TapAmbiguity.NONE), null)
        }
    }
    
    private fun flip() {
        call("handleLongPress", key(SymbolLayout.MINUS_SIGN))
    }
    
    private val content get() = field.text.toString()
    
    @Test
    fun `a negative decimal number can be typed with the minus and the comma key`() {
        open(decimal)
        type("${SymbolLayout.MINUS_SIGN}12,5")
        
        assertEquals("-12.5", content)
    }
    
    @Test
    fun `the sign flip works in a number field, there and back`() {
        open(decimal, "12.5")
        flip()
        assertEquals("-12.5", content)
        
        flip()
        assertEquals("12.5", content)
    }
    
    @Test
    fun `the sign flip leaves the number alone in a field without a sign`() {
        open(InputType.TYPE_CLASS_NUMBER, "12")
        flip()
        
        assertEquals("12", content)
    }
    
    @Test
    fun `a second comma and a comma in a whole number are still refused`() {
        open(decimal)
        type("1,5,")
        assertEquals("1.5", content)
        
        open(InputType.TYPE_CLASS_NUMBER)
        type("1,5")
        assertEquals("15", content)
    }
    
    @Test
    fun `a number field that takes the comma keeps it, without a space even while typing English`() {
        inject(AdaptKeyService::class.java, "activeLanguage", Language.ENGLISH)
        open(decimal)
        field.filters = emptyArray()
        field.keyListener = null
        type("1,5")
        
        assertEquals("1,5", content)
    }
    
    @Test
    @Config(qualifiers = "en-rUS")
    fun `the thousands separator never turns into a decimal point`() {
        open(decimal)
        type("1,250")
        
        assertEquals("1250", content)
    }
    
    @Test
    @Config(qualifiers = "de-rCH")
    fun `a dropped Swiss apostrophe leaves the value of the number unchanged`() {
        for (apostrophe in listOf("'", "\u2019")) {
            open(decimal)
            type("1")
            call("handleLongPressAlternative", key('.'), apostrophe)
            type("250.5")
            assertEquals("1250.5", content)
            
            flip()
            assertEquals("-1250.5", content)
        }
    }
    
    @Test
    fun `date and phone fields get the hyphen, and the sign flip leaves theirs alone`() {
        for (inputType in listOf(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE, InputType.TYPE_CLASS_PHONE)) {
            open(inputType)
            type("31${SymbolLayout.MINUS_SIGN}12")
            assertEquals("31-12", content)
            
            flip()
            assertEquals("31-12", content)
        }
    }
    
    @Test
    fun `an ordinary text field keeps the typographic minus and the comma`() {
        open(InputType.TYPE_CLASS_TEXT)
        type("${SymbolLayout.MINUS_SIGN}12,5")
        assertEquals("${SymbolLayout.MINUS_SIGN}12,5", content)
        
        flip()
        assertEquals("12,5", content)
    }
}
