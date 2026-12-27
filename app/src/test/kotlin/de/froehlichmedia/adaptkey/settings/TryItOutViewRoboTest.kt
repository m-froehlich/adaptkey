// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Application
import android.content.ComponentName
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import de.froehlichmedia.adaptkey.AdaptKeyService
import de.froehlichmedia.adaptkey.IncognitoPolicy
import de.froehlichmedia.adaptkey.R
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
import org.robolectric.annotation.Config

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
    
    private fun launch(): SettingsActivity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
    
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
    fun `enabled and current hides the button and opens the field`() {
        setEnabled(true)
        setDefault(true)
        val activity = launch()
        
        assertEquals(application.getString(R.string.try_it_out_status_ready), status(activity))
        assertEquals(View.GONE, action(activity).visibility)
        assertTrue(field(activity).isEnabled)
        assertTrue(field(activity).requestFocus())
    }
    
    @Test
    fun `regaining window focus after the picker re-checks the card`() {
        setEnabled(true)
        setDefault(false)
        val activity = launch()
        assertFalse(field(activity).isFocusable)
        
        setDefault(true)
        activity.onWindowFocusChanged(true)
        
        assertEquals(View.GONE, action(activity).visibility)
        assertTrue(field(activity).isFocusableInTouchMode)
    }
    
    @Test
    fun `the field asks for no personalized learning, but not for no suggestions`() {
        setEnabled(true)
        setDefault(true)
        val field = field(launch())
        
        assertTrue(IncognitoPolicy.isFlagged(field.imeOptions))
        assertEquals(0, field.inputType and EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
    }
}
