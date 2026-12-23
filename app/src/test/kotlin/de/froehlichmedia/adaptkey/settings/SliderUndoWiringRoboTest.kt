// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.SeekBarPreference
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * D-685: the settings screen's own undo wiring, JVM-only - the recorder seam records a burst entry
 * whose start is the value before the first grab of the burst (the labeled slider's setIndex path
 * and the plain slider's callChangeListener+setValue release path alike), the undo restores exactly
 * that start through the same seam and consumes the entry, and the value text carries the declared
 * unit. The snackbar's visuals and the cover-check scroll are device-round material, not Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SliderUndoWiringRoboTest {
    
    private fun fragmentOnKeysScreen(): SettingsActivity.SettingsFragment {
        val application = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(application, SettingsScreens.KEYS, null))
        activity.supportFragmentManager.executePendingTransactions()
        return activity.supportFragmentManager.findFragmentById(R.id.settings_container)
            as SettingsActivity.SettingsFragment
    }
    
    @Test
    fun `a labelled slider's grab records a burst whose start survives further grabs, and the undo restores it`() {
        val fragment = fragmentOnKeysScreen()
        val preference = fragment.findPreference<LabeledSeekBarPreference>(
            SettingsStore.KEY_BACKSPACE_REPEAT_SPEED
        )
        assertNotNull(preference)
        val slider = preference!!
        val before = slider.storedValue()
        val firstIndex = (slider.values.indexOf(before) + 1) % slider.values.size
        val firstValue = slider.values[firstIndex]
        
        slider.setIndex(firstIndex, notify = true)
        val entry = SettingsChangeHistory.entry(slider.key)
        assertNotNull("the labelled slider's change must be recorded", entry)
        assertEquals(before, entry!!.startValue)
        assertEquals(firstValue, entry.lastValue)
        
        val secondIndex = (firstIndex + 1) % slider.values.size
        slider.setIndex(secondIndex, notify = true)
        assertEquals("grabs within the window collapse into one entry", before, SettingsChangeHistory.entry(slider.key)!!.startValue)
        
        fragment.undoSlider(slider.key)
        assertEquals(before, slider.storedValue())
        assertNull("the undo consumes the entry", SettingsChangeHistory.entry(slider.key))
    }
    
    @Test
    fun `a plain slider's release path records, and the undo restores the start value`() {
        val fragment = fragmentOnKeysScreen()
        val preference = fragment.findPreference<SeekBarPreference>(SettingsStore.KEY_LONGPRESS_DELAY)
        assertNotNull(preference)
        val slider = preference!!
        val before = fragment.storedValueOf(slider)
        assertEquals("200", before)
        
        // The release path's own shape: callChangeListener (the recorder seam) fires first, then
        // the accepted value is set - setValue itself bypasses the listener by design.
        assertTrue(slider.callChangeListener(333))
        slider.setValue(333)
        
        val entry = SettingsChangeHistory.entry(slider.key)!!
        assertEquals("200", entry.startValue)
        assertEquals("333", entry.lastValue)
        
        fragment.undoSlider(slider.key)
        assertEquals(200, slider.value)
        assertNull(SettingsChangeHistory.entry(slider.key))
    }
    
    @Test
    fun `the value text carries the declared unit - and the labelled slider its own label`() {
        val fragment = fragmentOnKeysScreen()
        val delay = fragment.findPreference<SeekBarPreference>(SettingsStore.KEY_LONGPRESS_DELAY)!!
        assertEquals("410 ms", fragment.formatSliderValue(delay, "410"))
        
        val speed = fragment.findPreference<LabeledSeekBarPreference>(
            SettingsStore.KEY_BACKSPACE_REPEAT_SPEED
        )!!
        assertEquals("1.5\u00d7", fragment.formatSliderValue(speed, "150"))
    }
}
