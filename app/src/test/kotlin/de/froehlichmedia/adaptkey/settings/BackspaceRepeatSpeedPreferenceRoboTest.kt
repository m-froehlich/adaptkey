// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.keyboard.BackspaceRepeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The backspace repeat speed row is a labelled slider whose positions persist the speed in percent, slowest
 * first, every value inside the range the mapper accepts, with the unscaled 100 % among them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackspaceRepeatSpeedPreferenceRoboTest {
    
    private fun preference(): LabeledSeekBarPreference {
        val application = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(application, SettingsScreens.KEYS, SettingsStore.KEY_BACKSPACE_REPEAT_SPEED))
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        val preference = fragment.findPreference<LabeledSeekBarPreference>(SettingsStore.KEY_BACKSPACE_REPEAT_SPEED)
        assertNotNull("the setting must be a labelled slider", preference)
        return preference!!
    }
    
    @Test
    fun `the slider offers six speeds slowest first, each with a label`() {
        val preference = preference()
        
        assertEquals(BackspaceRepeat.SPEED_STEPS_PERCENT.map { it.toString() }, preference.values)
        assertEquals(preference.values.size, preference.labels.size)
        assertEquals(listOf("0.5×", "0.75×", "1×", "1.5×", "2×", "3×"), preference.labels.map { it.toString() })
    }
    
    @Test
    fun `every stored value resolves unchanged and the default is among them`() {
        val values = preference().values
        
        for (value in values) {
            assertEquals(value, BackspaceRepeat.speedPercentFromKey(value).toString())
        }
        assertTrue(AdaptSettings.DEFAULT_BACKSPACE_REPEAT_SPEED_PERCENT.toString() in values)
    }
}
