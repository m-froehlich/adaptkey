// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.clipboard.ClipboardHistoryStore
import de.froehlichmedia.adaptkey.clipboard.ClipboardRetention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-676: the settings of the clipboard history. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardHistoryPreferenceRoboTest {
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    @Test
    fun `the history is off by default and kept for a day once it is on`() {
        assertNull(SettingsStore.load(context).clipboardRetention)
        val prefs = SettingsStore.prefs(context)
        prefs.edit().putBoolean(SettingsStore.KEY_CLIPBOARD_HISTORY, true).commit()
        assertEquals(ClipboardRetention.DAY, SettingsStore.load(context).clipboardRetention)
        prefs.edit().putString(SettingsStore.KEY_CLIPBOARD_RETENTION, "session").commit()
        assertEquals(ClipboardRetention.SESSION, SettingsStore.load(context).clipboardRetention)
        prefs.edit().putBoolean(SettingsStore.KEY_CLIPBOARD_HISTORY, false).commit()
        assertNull(SettingsStore.load(context).clipboardRetention)
    }
    
    @Test
    fun `the time shows only while the history is on and switching off deletes the file`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, SettingsActivity.intentFor(context, SettingsScreens.PERSONAL_DATA)).setup().get()
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        val history = fragment.findPreference<SwitchPreferenceCompat>(SettingsStore.KEY_CLIPBOARD_HISTORY)!!
        val retention = fragment.findPreference<ListPreference>(SettingsStore.KEY_CLIPBOARD_RETENTION)!!
        assertFalse(history.isChecked)
        assertFalse(retention.isVisible)
        assertEquals(ClipboardRetention.entries.map { it.key }, retention.entryValues.map { it.toString() })
        assertTrue(history.callChangeListener(true))
        assertTrue(retention.isVisible)
        val file = ClipboardHistoryStore.file(context)
        file.writeText("[]")
        assertTrue(history.callChangeListener(false))
        assertFalse(retention.isVisible)
        assertFalse(file.exists())
    }
}
