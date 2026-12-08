// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Application
import android.content.ComponentName
import android.provider.Settings
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import de.froehlichmedia.adaptkey.AdaptKeyService
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The keyboard-setup row at the top of the settings root follows the enabled/selected state of AdaptKey. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyboardSetupRowRoboTest {
    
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
    
    private fun launch(): Pair<SettingsActivity, PreferenceFragmentCompat> {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        return activity to fragment
    }
    
    private fun row(fragment: PreferenceFragmentCompat): Preference {
        val row = fragment.findPreference<Preference>(SettingsActivity.SettingsFragment.KEY_KEYBOARD_SETUP)
        assertNotNull("the root must carry the setup row", row)
        return row!!
    }
    
    @Test
    fun `not enabled shows Enable AdaptKey at the top, opening the system keyboard settings`() {
        setEnabled(false)
        setDefault(false)
        val (activity, fragment) = launch()
        val row = row(fragment)
        
        assertTrue(row.isVisible)
        assertEquals(application.getString(R.string.keyboard_setup_enable_title), row.title.toString())
        assertEquals(application.getString(R.string.keyboard_setup_enable_summary), row.summary.toString())
        val screen = fragment.preferenceScreen
        for (i in 0 until screen.preferenceCount) {
            val other = screen.getPreference(i)
            if (other !== row) {
                assertTrue("${other.key} must sort below the setup row", row.order < other.order)
            }
        }
        
        row.onPreferenceClickListener!!.onPreferenceClick(row)
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, shadowOf(activity).nextStartedActivity?.action)
    }
    
    @Test
    fun `enabled but not current shows Switch to AdaptKey`() {
        setEnabled(true)
        setDefault(false)
        val (_, fragment) = launch()
        val row = row(fragment)
        
        assertTrue(row.isVisible)
        assertEquals(application.getString(R.string.keyboard_setup_switch_title), row.title.toString())
    }
    
    @Test
    fun `tapping Switch to AdaptKey opens no activity and does not crash`() {
        setEnabled(true)
        setDefault(false)
        val (activity, fragment) = launch()
        val row = row(fragment)
        
        // showInputMethodPicker is not shadowed; the click must take the picker path, not the settings one.
        row.onPreferenceClickListener!!.onPreferenceClick(row)
        assertEquals(null, shadowOf(activity).nextStartedActivity)
    }
    
    @Test
    fun `enabled and current hides the row`() {
        setEnabled(true)
        setDefault(true)
        val (_, fragment) = launch()
        
        assertFalse(row(fragment).isVisible)
    }
    
    @Test
    fun `regaining window focus after the picker re-checks the row`() {
        setEnabled(true)
        setDefault(false)
        val (activity, fragment) = launch()
        assertTrue(row(fragment).isVisible)
        
        setDefault(true)
        activity.onWindowFocusChanged(true)
        
        assertFalse(row(fragment).isVisible)
    }
    
    @Test
    fun `the row is never persisted`() {
        setEnabled(false)
        setDefault(false)
        val (_, fragment) = launch()
        
        assertFalse(row(fragment).isPersistent)
        val prefs = PreferenceManager.getDefaultSharedPreferences(application)
        assertFalse(prefs.contains(SettingsActivity.SettingsFragment.KEY_KEYBOARD_SETUP))
    }
}
