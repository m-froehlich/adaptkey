// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.view.View
import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.settings.SettingsActivity
import de.froehlichmedia.adaptkey.settings.SettingsScreens
import de.froehlichmedia.adaptkey.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric tests for [ApostropheKeyMode]'s wiring: the view's built letters surface follows the mode
 * per layout kind, and the settings row is a list whose values match the enum.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApostropheKeyModeRoboTest {
    
    private fun charKeyCount(kind: LayoutKind, mode: ApostropheKeyMode?, typingEnglish: Boolean = false): Int {
        val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
        view.showNumberRow = false
        view.layoutKind = kind
        view.apostropheTypingEnglish = typingEnglish
        if (mode != null) {
            view.apostropheKeyMode = mode
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(TEST_WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, TEST_WIDTH_PX, view.measuredHeight)
        return view.charKeyGeometry().size
    }
    
    @Test
    fun `English QWERTY keeps the key by default and drops it with Never`() {
        val byDefault = charKeyCount(LayoutKind.LATIN_QWERTY, null)
        assertEquals(byDefault, charKeyCount(LayoutKind.LATIN_QWERTY, ApostropheKeyMode.ALL))
        assertEquals(byDefault - 1, charKeyCount(LayoutKind.LATIN_QWERTY, ApostropheKeyMode.NEVER))
    }
    
    @Test
    fun `QWERTZ gains the key only with All`() {
        val byDefault = charKeyCount(LayoutKind.LATIN_QWERTZ, null)
        assertEquals(byDefault, charKeyCount(LayoutKind.LATIN_QWERTZ, ApostropheKeyMode.NEVER))
        assertEquals(byDefault + 1, charKeyCount(LayoutKind.LATIN_QWERTZ, ApostropheKeyMode.ALL))
    }
    
    @Test
    fun `the pinned QWERTZ arrangement keeps the key for English typing with English only`() {
        // The device round's finding (1.4.36/672): the D-400 layout pin keeps a German-system device on
        // QWERTZ for every language, so the ENGLISH_ONLY mode must key on the typing language as well -
        // the view's own setter rebuilds the letters page when the language bit flips the resolution.
        val without = charKeyCount(LayoutKind.LATIN_QWERTZ, ApostropheKeyMode.ENGLISH_ONLY)
        assertEquals(without + 1, charKeyCount(LayoutKind.LATIN_QWERTZ, ApostropheKeyMode.ENGLISH_ONLY, typingEnglish = true))
        // The language bit never rescues Never, and switching the bit off hides it again.
        val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
        view.showNumberRow = false
        view.layoutKind = LayoutKind.LATIN_QWERTZ
        view.apostropheKeyMode = ApostropheKeyMode.NEVER
        view.apostropheTypingEnglish = true
        val neverCount = view.charKeyGeometry().size
        view.apostropheTypingEnglish = false
        assertEquals(neverCount, view.charKeyGeometry().size)
    }
    
    @Test
    fun `the settings row lists the enum values and defaults to English only`() {
        val application = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT, SettingsStore.KEY_APOSTROPHE_KEY_MODE))
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        val preference = fragment.findPreference<ListPreference>(SettingsStore.KEY_APOSTROPHE_KEY_MODE)
        assertNotNull(preference)
        
        assertEquals(ApostropheKeyMode.entries.map { it.name.lowercase() }, preference!!.entryValues.map { it.toString() })
        assertEquals("english_only", preference.value)
        val current = application.getString(R.string.pref_current_value, application.getString(R.string.d515_apostrophe_key_mode_english_only))
        assertTrue(preference.summary.toString().endsWith(current))
    }
    
    @Test
    fun `the settings screen migrates the legacy switch before persisting its default`() {
        val prefs = SettingsStore.prefs(RuntimeEnvironment.getApplication())
        prefs.edit().putBoolean(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY, true).commit()
        
        val application = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT, SettingsStore.KEY_APOSTROPHE_KEY_MODE))
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        
        assertEquals("all", fragment.findPreference<ListPreference>(SettingsStore.KEY_APOSTROPHE_KEY_MODE)!!.value)
        assertEquals("all", prefs.getString(SettingsStore.KEY_APOSTROPHE_KEY_MODE, null))
        assertFalse(prefs.contains(SettingsStore.KEY_LEGACY_APOSTROPHE_KEY))
    }
    
    private companion object {
        const val TEST_WIDTH_PX = 1080
    }
}
