// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-684: the level for foreign words and the settings that depend on it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ForeignWordsPreferenceRoboTest {
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    private fun open(): PreferenceFragmentCompat {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, SettingsActivity.intentFor(context, SettingsScreens.DICTIONARY)).setup().get()
        activity.supportFragmentManager.executePendingTransactions()
        return activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
    }
    
    private fun level(fragment: PreferenceFragmentCompat) = fragment.findPreference<ListPreference>(SettingsStore.KEY_FOREIGN_WORDS)!!
    
    private fun language(fragment: PreferenceFragmentCompat) = fragment.findPreference<ListPreference>(SettingsStore.KEY_SECOND_LANGUAGE)!!
    
    private fun choose(fragment: PreferenceFragmentCompat, key: String) {
        val preference = level(fragment)
        assertTrue(preference.callChangeListener(key))
        preference.value = key
    }
    
    @Test
    fun `the second language belongs to Vorschlagen, the automatic switch rests at Korrigieren`() {
        InstalledLanguagesStore.add(context, Language.GERMAN)
        val fragment = open()
        val switch = fragment.findPreference<Preference>(SettingsStore.KEY_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD)!!
        assertEquals("accept", level(fragment).value)
        assertFalse(language(fragment).isVisible)
        assertTrue(switch.isEnabled)
        choose(fragment, "suggest")
        assertTrue(language(fragment).isVisible)
        assertTrue(language(fragment).isEnabled)
        assertEquals(setOf("de", "en"), language(fragment).entryValues.map { it.toString() }.toSet())
        choose(fragment, "correct")
        assertFalse(language(fragment).isVisible)
        assertFalse(switch.isEnabled)
    }
    
    @Test
    fun `without another language the choice points to the language packs`() {
        val fragment = open()
        choose(fragment, "suggest")
        assertTrue(language(fragment).isVisible)
        assertFalse(language(fragment).isEnabled)
        assertEquals(context.getString(R.string.d684_second_language_none), language(fragment).summary)
    }
}
