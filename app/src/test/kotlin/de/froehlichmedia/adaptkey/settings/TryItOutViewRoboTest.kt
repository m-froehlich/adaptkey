// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import com.google.android.material.tabs.TabLayout
import de.froehlichmedia.adaptkey.AdaptKeyService
import de.froehlichmedia.adaptkey.IncognitoPolicy
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.onboarding.OnboardingStore
import de.froehlichmedia.adaptkey.onboarding.OnboardingWizardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** D-671: the setup card and the field of the try-it-out tab follow the enabled/selected state of AdaptKey. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TryItOutViewRoboTest {
    
    private val application: Application = RuntimeEnvironment.getApplication()
    
    private val ownId: String
        get() = ComponentName(application.packageName, AdaptKeyService::class.java.name).flattenToShortString()
    
    private fun setEnabled(enabled: Boolean) {
        val imm = application.getSystemService(InputMethodManager::class.java)
        val list = if (enabled) {
            listOf(InputMethodInfo(application.packageName, AdaptKeyService::class.java.name, "AdaptKey", null))
        } else {
            listOf(InputMethodInfo("com.example.other", "com.example.other.Ime", "Other", null))
        }
        shadowOf(imm).setEnabledInputMethodInfoList(list)
    }
    
    private fun setDefault(isDefault: Boolean) {
        val id = if (isDefault) ownId else "com.example.other/.Ime"
        Settings.Secure.putString(application.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, id)
    }
    
    /** Starts the screen in a focused window, which Robolectric's own setup leaves out. */
    private fun start(intent: Intent? = null): ActivityController<SettingsActivity> =
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().windowFocusChanged(true)
    
    private fun launch(): SettingsActivity = start().get()
    
    private fun status(activity: SettingsActivity): String =
        activity.findViewById<TextView>(R.id.try_it_out_status).text.toString()
    
    private fun action(activity: SettingsActivity): Button = activity.findViewById(R.id.try_it_out_action)
    
    private fun field(activity: SettingsActivity): EditText = activity.findViewById(R.id.try_it_out_field)
    
    @Test
    fun `not enabled offers Enable AdaptKey, opening the system keyboard settings`() {
        setEnabled(false)
        setDefault(false)
        val activity = launch()
        
        assertEquals(application.getString(R.string.keyboard_setup_enable_summary), status(activity))
        assertEquals(View.VISIBLE, action(activity).visibility)
        assertEquals(application.getString(R.string.keyboard_setup_enable_title), action(activity).text.toString())
        assertFalse(field(activity).isFocusable)
        
        action(activity).performClick()
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, shadowOf(activity).nextStartedActivity?.action)
    }
    
    @Test
    fun `enabled but not current offers Switch to AdaptKey, opening no activity`() {
        setEnabled(true)
        setDefault(false)
        val activity = launch()
        
        assertEquals(application.getString(R.string.keyboard_setup_switch_summary), status(activity))
        assertEquals(application.getString(R.string.keyboard_setup_switch_title), action(activity).text.toString())
        assertFalse(field(activity).isFocusable)
        
        // showInputMethodPicker is not shadowed; the click must take the picker path, not the settings one.
        action(activity).performClick()
        assertNull(shadowOf(activity).nextStartedActivity)
    }
    
    @Test
    fun `enabled, current and set up hides the buttons and opens the field`() {
        setEnabled(true)
        setDefault(true)
        OnboardingStore.save(application, OnboardingWizardState(isFinished = true))
        val activity = launch()
        
        assertEquals(application.getString(R.string.try_it_out_status_ready), status(activity))
        assertEquals(View.GONE, action(activity).visibility)
        assertTrue(field(activity).isEnabled)
        assertTrue(field(activity).requestFocus())
    }
    
    @Test
    fun `regaining window focus after the picker re-checks the card`() {
        OnboardingStore.save(application, OnboardingWizardState(isFinished = true))
        setEnabled(true)
        setDefault(false)
        val activity = launch()
        assertFalse(field(activity).isFocusable)
        
        setDefault(true)
        activity.onWindowFocusChanged(true)
        
        assertEquals(View.GONE, action(activity).visibility)
        assertTrue(field(activity).isFocusableInTouchMode)
    }
    
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    
    private fun isKeyboardOpen(): Boolean {
        idle()
        return shadowOf(application.getSystemService(InputMethodManager::class.java)).isSoftInputVisible
    }
    
    private fun selectTab(activity: SettingsActivity, position: Int) {
        val tabs = activity.findViewById<TabLayout>(R.id.settings_tabs)
        tabs.selectTab(tabs.getTabAt(position))
    }
    
    private fun setReady(ready: Boolean) {
        setEnabled(true)
        setDefault(ready)
    }
    
    @Test
    fun `the app opens with the field focused and the keyboard open`() {
        setReady(true)
        val activity = launch()
        
        assertTrue(isKeyboardOpen())
        assertTrue(field(activity).isFocused)
    }
    
    @Test
    fun `the keyboard opens once AdaptKey has been selected`() {
        setReady(false)
        val activity = launch()
        assertFalse(isKeyboardOpen())
        
        setDefault(true)
        activity.onWindowFocusChanged(true)
        assertTrue(isKeyboardOpen())
        assertTrue(field(activity).isFocused)
    }
    
    @Test
    fun `the keyboard closes and opens with the tab`() {
        setReady(true)
        val activity = launch()
        assertTrue(isKeyboardOpen())
        
        selectTab(activity, 1)
        assertFalse(isKeyboardOpen())
        selectTab(activity, 0)
        assertTrue(isKeyboardOpen())
    }
    
    @Test
    fun `a keyboard closed by the user stays closed on return to the app`() {
        setReady(true)
        val controller = start()
        assertTrue(isKeyboardOpen())
        
        application.getSystemService(InputMethodManager::class.java)
            .hideSoftInputFromWindow(field(controller.get()).windowToken, 0)
        controller.windowFocusChanged(false).pause().resume().windowFocusChanged(true)
        assertFalse(isKeyboardOpen())
    }
    
    @Test
    fun `the gear button's extra opens no keyboard`() {
        setReady(true)
        val intent = Intent(application, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)
        start(intent)
        assertFalse(isKeyboardOpen())
    }
    
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `on a tablet the keyboard opens by itself in landscape as well (D-716)`() {
        setReady(true)
        launch()
        
        assertTrue(isKeyboardOpen())
    }
    
    @Test
    @Config(qualifiers = "land")
    fun `in landscape the keyboard waits for a tap`() {
        setReady(true)
        launch()
        assertFalse(isKeyboardOpen())
    }
    
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the version makes way for text that reaches it, also after scrolling`() {
        setReady(true)
        val activity = launch()
        val field = field(activity)
        val version = activity.findViewById<View>(R.id.try_it_out_version)
        idle()
        assertEquals(View.VISIBLE, version.visibility)
        assertTrue("the field must offer room for many lines", field.height > 5 * field.lineHeight)
        
        // Short lines pass on the left of it, a long last line does not.
        field.setText("a\n".repeat(100))
        idle()
        assertEquals(View.VISIBLE, version.visibility)
        field.setText("Lorem ipsum dolor sit amet ".repeat(200))
        idle()
        assertEquals(View.INVISIBLE, version.visibility)
        
        field.setText("Hallo")
        idle()
        assertEquals(View.VISIBLE, version.visibility)
    }
    
    @Test
    fun `the field asks for no personalized learning, but not for no suggestions`() {
        setEnabled(true)
        setDefault(true)
        val field = field(launch())
        
        assertTrue(IncognitoPolicy.isFlagged(field.imeOptions))
        assertEquals(0, field.inputType and EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
    }
    
    private fun typeBox(activity: SettingsActivity): Spinner = activity.findViewById(R.id.try_it_out_type)
    
    private fun selectType(activity: SettingsActivity, type: TryItOutFieldType) {
        typeBox(activity).setSelection(type.ordinal)
        idle()
    }
    
    /** Puts [text] into the field through the filters Android derives from the field type, as typing does. */
    private fun accepted(activity: SettingsActivity, type: TryItOutFieldType, text: String): String {
        selectType(activity, type)
        val field = field(activity)
        field.text.clear()
        text.forEach { field.append(it.toString()) }
        return field.text.toString()
    }
    
    @Test
    fun `the field starts as a normal one that keeps its text`() {
        setReady(true)
        val activity = launch()
        field(activity).setText("Hallo")
        idle()
        
        assertEquals(TryItOutFieldType.NORMAL.ordinal, typeBox(activity).selectedItemPosition)
        assertEquals(TryItOutFieldType.NORMAL.inputType, field(activity).inputType)
        assertEquals("Hallo", field(activity).text.toString())
    }
    
    @Test
    fun `every type declares the field, empties it and stays incognito`() {
        setReady(true)
        val activity = launch()
        val field = field(activity)
        for (type in TryItOutFieldType.entries.drop(1) + TryItOutFieldType.NORMAL) {
            field.setText("1")
            selectType(activity, type)
            
            val normal = type == TryItOutFieldType.NORMAL
            assertEquals(type.name, type.inputType, field.inputType)
            assertEquals(type.name, "", field.text.toString())
            assertEquals(type.name, !normal, field.isSingleLine)
            assertEquals(
                type.name,
                if (normal) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT,
                field.layoutParams.height
            )
            assertEquals(type.name, type == TryItOutFieldType.PASSWORD, field.transformationMethod is PasswordTransformationMethod)
            assertTrue(type.name, IncognitoPolicy.isFlagged(field.imeOptions))
            assertTrue(type.name, isKeyboardOpen())
        }
    }
    
    @Test
    @Config(qualifiers = "de-rDE")
    fun `Android itself decides which characters a number and a date accept`() {
        setReady(true)
        val activity = launch()
        
        assertEquals("31.12.2026", accepted(activity, TryItOutFieldType.DATE, "31.12.2026"))
        assertEquals("2026-12-31", accepted(activity, TryItOutFieldType.DATE, "2026-12-31"))
        assertEquals("1230", accepted(activity, TryItOutFieldType.DATE, "12:30"))
        assertEquals("-12.5", accepted(activity, TryItOutFieldType.NUMBER, "-12.5"))
        assertEquals("125", accepted(activity, TryItOutFieldType.NUMBER, "12,5"))
        assertEquals("53", accepted(activity, TryItOutFieldType.NUMBER, "5*3"))
    }
    
    @Test
    fun `type and text survive a recreation of the screen`() {
        setReady(true)
        val controller = start()
        selectType(controller.get(), TryItOutFieldType.URL)
        field(controller.get()).setText("example.org")
        
        controller.recreate()
        idle()
        
        val activity = controller.get()
        assertEquals(TryItOutFieldType.URL.ordinal, typeBox(activity).selectedItemPosition)
        assertEquals(TryItOutFieldType.URL.inputType, field(activity).inputType)
        assertEquals("example.org", field(activity).text.toString())
    }
    
    @Test
    fun `the type cannot be chosen before AdaptKey is the current keyboard`() {
        setReady(false)
        val activity = launch()
        assertFalse(typeBox(activity).isEnabled)
        
        setDefault(true)
        activity.onWindowFocusChanged(true)
        assertTrue(typeBox(activity).isEnabled)
    }
}
