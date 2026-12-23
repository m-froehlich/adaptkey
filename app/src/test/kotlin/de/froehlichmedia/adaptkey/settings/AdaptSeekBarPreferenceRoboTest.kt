// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.view.LayoutInflater
import android.widget.SeekBar
import androidx.preference.PreferenceViewHolder
import androidx.preference.SeekBarPreference
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * D-685 round 2: the plain sliders are now [AdaptSeekBarPreference]s, their touch release rasters
 * to the declared increment (the keyboard path keeps the library's own behaviour), the c01 extras
 * carry their decided 5-step (V1), and the XML defaults sit in [SliderDefaults] for the long-press
 * menu. The release path is exercised through the real bound row, the listener the class installs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdaptSeekBarPreferenceRoboTest {
    
    private fun fragmentOn(screen: SettingsScreen): SettingsActivity.SettingsFragment {
        val application = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(application, screen, null))
        activity.supportFragmentManager.executePendingTransactions()
        return activity.supportFragmentManager.findFragmentById(R.id.settings_container)
            as SettingsActivity.SettingsFragment
    }
    
    private fun bindRow(slider: SeekBarPreference): SeekBar {
        val context = RuntimeEnvironment.getApplication()
        // The Material SeekBarPreference style makes the WHOLE row the widget layout
        // (android:layout = preference_widget_seekbar_material, title/summary/seekbar/label in one),
        // so there is no widget_frame to inflate into - one inflate carries everything.
        val view = LayoutInflater.from(context).inflate(slider.layoutResource, null, false)
        slider.onBindViewHolder(PreferenceViewHolder.createInstanceForTests(view))
        val bar = view.findViewById<SeekBar>(androidx.preference.R.id.seekbar)
        assertNotNull("the library's seekbar must be in the row layout", bar)
        return bar!!
    }
    
    @Test
    fun `the plain sliders are the adapting class with their declared increments`() {
        val keys = fragmentOn(SettingsScreens.KEYS)
        val delay = keys.findPreference<AdaptSeekBarPreference>(SettingsStore.KEY_LONGPRESS_DELAY)
        assertNotNull(delay)
        assertEquals(10, delay!!.getSeekBarIncrement())
        assertEquals("200", SliderDefaults.get(SettingsStore.KEY_LONGPRESS_DELAY))
        
        val layout = fragmentOn(SettingsScreens.LAYOUT)
        val backspaceExtra = layout.findPreference<AdaptSeekBarPreference>(SettingsStore.KEY_BACKSPACE_EXTRA)
        assertNotNull(backspaceExtra)
        assertEquals("the decided V1 step: 11 notches over 0..50", 5, backspaceExtra!!.getSeekBarIncrement())
        assertEquals(5, layout.findPreference<AdaptSeekBarPreference>(SettingsStore.KEY_SHIFT_EXTRA)!!.getSeekBarIncrement())
    }
    
    @Test
    fun `a drag release lands on the increment's notch, persists it and records the burst`() {
        val keys = fragmentOn(SettingsScreens.KEYS)
        val slider = keys.findPreference<AdaptSeekBarPreference>(SettingsStore.KEY_LONGPRESS_DELAY)!!
        assertEquals(200, slider.value)
        
        val bar = bindRow(slider)
        val listener = shadowOf(bar).onSeekBarChangeListener
        assertNotNull("the class's snapping listener must be installed", listener)
        
        // A drag that releases at 345 ms (between the 340/350 notches, tie rounds up): the release
        // persists the snapped 350, the thumb lands exactly on its notch.
        bar.progress = 345 - 80
        listener!!.onStopTrackingTouch(bar)
        
        assertEquals(350, slider.value)
        assertEquals("the thumb sits exactly on the notch afterwards", 350 - 80, bar.progress)
        assertEquals(
            "the snapped value is persisted",
            350,
            SettingsStore.prefs(RuntimeEnvironment.getApplication()).getInt(SettingsStore.KEY_LONGPRESS_DELAY, -1)
        )
        val entry = SettingsChangeHistory.entry(SettingsStore.KEY_LONGPRESS_DELAY)!!
        assertEquals("200", entry.startValue)
        assertEquals("350", entry.lastValue)
    }
    
    @Test
    fun `the keyboard path stays the library's own (unsnapped values can arrive via keys and snap there)`() {
        // The key path goes through onKeyDown -> keyProgressIncrement; this screen only pins that
        // the library's increments are still configured (the snap on that path rides the same
        // applySnapped seam the release uses).
        val keys = fragmentOn(SettingsScreens.KEYS)
        val slider = keys.findPreference<AdaptSeekBarPreference>(SettingsStore.KEY_DOUBLE_TAP_DELAY)!!
        assertEquals(10, slider.getSeekBarIncrement())
        assertTrue(slider.min == 200 && slider.max == 800)
    }
}
