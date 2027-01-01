// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.codemode.CodeModeAppStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-729: the row that forgets the apps which start in code mode. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CodeModePreferenceRoboTest {
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    @Test
    fun `the row counts the apps and forgets them all`() {
        val apps = CodeModeAppStore.of(context)
        apps.add("com.example.one")
        apps.add("com.example.two")
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, SettingsActivity.intentFor(context, SettingsScreens.PERSONAL_DATA)).setup().get()
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        val row = fragment.findPreference<Preference>("d729_forget_code_mode_apps")!!
        assertEquals(context.getString(R.string.d729_forget_summary, 2), row.summary)
        assertTrue(row.isEnabled)
        row.performClick()
        assertEquals(0, apps.size)
        assertEquals(context.getString(R.string.d729_forget_summary, 0), row.summary)
        assertFalse(row.isEnabled)
    }
}
