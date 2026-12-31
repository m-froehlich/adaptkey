// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.credential.LoginFieldKind
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.emoji.EmojiDatasetLoader
import de.froehlichmedia.adaptkey.keyboard.ExtraRowMenuView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.FieldModeButton
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** D-713: the login and web address switches in the suggestion bar's row, and the menu behind the extra row's three dots. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
class ExtraRowMenuRoboTest {
    
    private lateinit var service: AdaptKeyService
    
    @Before
    fun setUp() {
        // Deliberately without create(), see GlideReleaseRoboTest.
        service = Robolectric.buildService(AdaptKeyService::class.java).get()
        inject("languageProfiles", emptyMap<Any, Any>())
        inject("emojiDataset", EmojiDatasetLoader.load(service))
        inject("activeLanguage", Language.ENGLISH)
        call("installStores", mapOf(Language.ENGLISH to InMemoryDictionaryStore()))
        val root = service.onCreateInputView()
        root.measure(View.MeasureSpec.makeMeasureSpec(411, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    }
    
    private fun field(name: String): Any? = AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.get(service)
    
    private fun inject(name: String, value: Any?) {
        AdaptKeyService::class.java.getDeclaredField(name).apply { isAccessible = true }.set(service, value)
    }
    
    private fun call(name: String, vararg args: Any): Any? {
        return AdaptKeyService::class.java.declaredMethods.single { it.name == name && it.parameterCount == args.size }
            .apply { isAccessible = true }
            .invoke(service, *args)
    }
    
    /** Lays the input view out like the full-height window does, with the keyboard at its lower edge. */
    private fun layOutWindow(height: Int) {
        val wrapper = field("inputWrapper") as View
        wrapper.measure(View.MeasureSpec.makeMeasureSpec(411, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        wrapper.layout(0, 0, 411, height)
    }
    
    private val login get() = field("credentialModeButton") as FieldModeButton
    private val url get() = field("urlModeButton") as FieldModeButton
    private val menu get() = field("extraRowMenu") as ExtraRowMenuView
    
    private fun lines(): List<View> {
        call("openExtraRowMenu")
        val card = menu.getChildAt(0) as LinearLayout
        return (0 until card.childCount).map { card.getChildAt(it) }
    }
    
    private fun glyphs(): List<String> = lines().map { ((it as ViewGroup).getChildAt(0) as TextView).text.toString() }
    
    @Test
    fun `an ordinary field shows no switch`() {
        call("showFieldModeButtons")
        assertEquals(View.GONE, login.visibility)
        assertEquals(View.GONE, url.visibility)
    }
    
    @Test
    fun `a suspected login field offers the switch and a tap turns it on and off`() {
        inject("weakSignalKind", LoginFieldKind.EMAIL)
        call("showFieldModeButtons")
        assertEquals(View.VISIBLE, login.visibility)
        assertFalse(login.active)
        login.performClick()
        assertTrue(login.active)
        assertEquals(LoginFieldKind.EMAIL, field("loginFieldKind"))
        login.performClick()
        assertFalse(login.active)
        assertEquals(View.VISIBLE, login.visibility)
    }
    
    @Test
    fun `the login switch is hidden in incognito and while the emoji search owns the bar`() {
        inject("loginFieldKind", LoginFieldKind.EMAIL)
        for (name in listOf("incognitoEffective", "emojiSearchActive", "cursorControlSessionActive")) {
            inject(name, true)
            call("showFieldModeButtons")
            assertEquals(name, View.GONE, login.visibility)
            inject(name, false)
            call("showFieldModeButtons")
            assertEquals(name, View.VISIBLE, login.visibility)
        }
    }
    
    @Test
    fun `the web address switch stays after it has been turned off`() {
        inject("isUrlVariationField", true)
        inject("urlMode", true)
        call("showFieldModeButtons")
        assertTrue(url.active)
        url.performClick()
        assertEquals(false, field("urlMode"))
        assertFalse(url.active)
        assertEquals(View.VISIBLE, url.visibility)
    }
    
    @Test
    fun `the menu switches the login suggestions on in a field that is not recognised`() {
        assertEquals(listOf("⚙", "🎯", "🔑"), glyphs())
        lines()[2].performClick()
        assertFalse(menu.isOpen)
        assertEquals(LoginFieldKind.USERNAME, field("loginFieldKind"))
        assertEquals(View.VISIBLE, login.visibility)
        login.performClick()
        assertEquals("nothing points at a login field any more", View.GONE, login.visibility)
    }
    
    @Test
    fun `the menu leaves the login entry out where it has no effect`() {
        inject("loginFieldKind", LoginFieldKind.PASSWORD)
        assertEquals(listOf("⚙", "🎯"), glyphs())
        inject("loginFieldKind", LoginFieldKind.NONE)
        for (name in listOf("incognitoEffective", "urlMode", "noSuggestionsField", "isPasswordField")) {
            inject(name, true)
            assertEquals(name, listOf("⚙", "🎯"), glyphs())
            inject(name, false)
        }
    }
    
    @Test
    fun `the menu switches the touch zones and the row shows it`() {
        lines()[1].performClick()
        assertTrue((field("extraRow") as ExtraRowView).touchZoneVisible)
        lines()[1].performClick()
        assertFalse((field("extraRow") as ExtraRowView).touchZoneVisible)
    }
    
    @Test
    fun `a tap beside the menu and a change of the page close it`() {
        lines()
        menu.performClick()
        assertFalse(menu.isOpen)
        assertEquals(0, menu.childCount)
        lines()
        call("setSurfaceNow", field("surface")!!, true, 1)
        assertFalse(menu.isOpen)
    }
    
    @Test
    @Config(qualifiers = "de-mdpi")
    fun `the menu is only as wide as its longest line`() {
        lines()
        menu.measure(View.MeasureSpec.makeMeasureSpec(411, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY))
        menu.layout(0, 0, 411, 400)
        val card = menu.getChildAt(0) as LinearLayout
        val labels = (0 until card.childCount).map { (card.getChildAt(it) as ViewGroup).getChildAt(1) as TextView }
        assertEquals(listOf("Settings", "Tippzonen", "Anmeldedaten"), labels.map { it.text.toString() })
        for (label in labels) {
            assertTrue("${label.text}", label.paint.measureText(label.text.toString()) <= label.width)
        }
        val widest = labels.maxOf { it.paint.measureText(it.text.toString()) }
        assertTrue("${card.width}", card.width <= maxOf(160f, widest + 70))
    }
    
    @Test
    fun `the menu is below the row from the first time it opens`() {
        layOutWindow(800)
        val row = field("extraRow") as ExtraRowView
        val anchor = (field("inputRoot") as View).top + row.bottom
        assertTrue("the keyboard is at the lower edge", anchor > 300)
        for (time in 1..2) {
            lines()
            layOutWindow(800)
            assertEquals("time $time", anchor, menu.getChildAt(0).top)
            menu.dismiss()
        }
    }
    
    @Test
    fun `the menu fits a keyboard that is lower than the menu needs`() {
        layOutWindow(800)
        val lineHeight = 48
        menu.show(List(3) { ExtraRowMenuView.Item("⚙", "Settings", null) { } }, 790, 1080, SkinResolver.original(service))
        layOutWindow(800)
        assertEquals(800 - 4 - 3 * lineHeight, menu.getChildAt(0).top)
        assertTrue(menu.getChildAt(0).bottom <= 800)
    }
}
