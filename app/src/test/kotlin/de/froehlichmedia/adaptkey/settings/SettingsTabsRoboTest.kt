// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Intent
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.ActionBar
import androidx.preference.PreferenceManager
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.tabs.TabLayout
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import org.robolectric.shadows.ShadowDialog

/** D-671: the settings shell - which tab opens when, and what toolbar, back and search do on each. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsTabsRoboTest {
    
    private val application = RuntimeEnvironment.getApplication()
    
    private val setupIntent: Intent
        get() = Intent(application, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)
    
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    
    private fun launch(intent: Intent? = null): ActivityController<SettingsActivity> =
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().also { idle() }
    
    private fun selectTab(activity: SettingsActivity, position: Int) {
        val tabs = activity.findViewById<TabLayout>(R.id.settings_tabs)
        tabs.selectTab(tabs.getTabAt(position))
        idle()
    }
    
    private fun assertTab(activity: SettingsActivity, setup: Boolean) {
        idle()
        assertEquals(if (setup) 1 else 0, activity.findViewById<TabLayout>(R.id.settings_tabs).selectedTabPosition)
        assertEquals(if (setup) View.GONE else View.VISIBLE, activity.findViewById<View>(R.id.try_it_out).visibility)
        assertEquals(if (setup) View.VISIBLE else View.GONE, activity.findViewById<View>(R.id.settings_container).visibility)
    }
    
    private fun toolbar(view: View): MaterialToolbar? = when (view) {
        is MaterialToolbar -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { toolbar(view.getChildAt(it)) }
        else -> null
    }
    
    private fun searchItem(activity: SettingsActivity): MenuItem {
        idle()
        return toolbar(activity.window.decorView)!!.menu.findItem(R.id.settings_search)
    }
    
    private fun title(activity: SettingsActivity): String = activity.supportActionBar!!.title.toString()
    
    private fun showsUpArrow(activity: SettingsActivity): Boolean =
        activity.supportActionBar!!.displayOptions and ActionBar.DISPLAY_HOME_AS_UP != 0
    
    private fun setCalibrationOffered(offered: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(application).edit()
            .putBoolean(SettingsStore.KEY_CALIBRATION_OFFERED, offered).commit()
    }
    
    @Test
    fun `the app opens on the try-it-out tab without search`() {
        val activity = launch().get()
        assertTab(activity, setup = false)
        assertFalse(searchItem(activity).isVisible)
        
        selectTab(activity, 1)
        assertTab(activity, setup = true)
        assertTrue(searchItem(activity).isVisible)
    }
    
    @Test
    fun `the gear button's extra opens the setup tab, on start and in the running screen`() {
        assertTab(launch(setupIntent).get(), setup = true)
        
        val controller = launch()
        controller.newIntent(setupIntent)
        assertTab(controller.get(), setup = true)
    }
    
    @Test
    fun `the gear button's extra keeps an open sub-screen`() {
        val controller = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT))
        val activity = controller.get()
        selectTab(activity, 0)
        controller.newIntent(setupIntent)
        
        assertTab(activity, setup = true)
        assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
        assertEquals(activity.getString(R.string.cat_layout), title(activity))
    }
    
    @Test
    fun `a deep link opens the setup tab, on start and in the running screen`() {
        val deepLink = SettingsActivity.intentFor(application, SettingsScreens.LAYOUT)
        assertTab(launch(deepLink).get(), setup = true)
        
        val controller = launch()
        controller.newIntent(deepLink)
        assertTab(controller.get(), setup = true)
        assertEquals(controller.get().getString(R.string.cat_layout), title(controller.get()))
    }
    
    @Test
    fun `title and up arrow of an open sub-screen show on the setup tab only`() {
        val activity = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT)).get()
        assertEquals(activity.getString(R.string.cat_layout), title(activity))
        assertTrue(showsUpArrow(activity))
        
        selectTab(activity, 0)
        assertEquals(activity.getString(R.string.settings_title), title(activity))
        assertFalse(showsUpArrow(activity))
        assertFalse(searchItem(activity).isVisible)
        
        selectTab(activity, 1)
        assertEquals(activity.getString(R.string.cat_layout), title(activity))
        assertTrue(showsUpArrow(activity))
        assertFalse(searchItem(activity).isVisible)
    }
    
    @Test
    fun `a hidden sub-screen resuming leaves the toolbar alone`() {
        val controller = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT))
        val activity = controller.get()
        selectTab(activity, 0)
        controller.pause().resume()
        idle()
        
        assertEquals(activity.getString(R.string.settings_title), title(activity))
        assertFalse(showsUpArrow(activity))
    }
    
    @Test
    fun `back on the try-it-out tab leaves the app instead of popping the hidden sub-screen`() {
        val activity = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT)).get()
        selectTab(activity, 0)
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        
        assertTrue(activity.isFinishing)
        assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
    }
    
    @Test
    fun `back on the setup tab still returns to the root after switching tabs`() {
        val activity = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT)).get()
        selectTab(activity, 0)
        selectTab(activity, 1)
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        
        assertFalse(activity.isFinishing)
        assertEquals(0, activity.supportFragmentManager.backStackEntryCount)
        assertEquals(activity.getString(R.string.settings_title), title(activity))
    }
    
    @Test
    fun `leaving the setup tab closes an open search`() {
        val activity = launch(setupIntent).get()
        searchItem(activity).expandActionView()
        assertTrue(searchItem(activity).isActionViewExpanded)
        
        selectTab(activity, 0)
        assertFalse(searchItem(activity).isActionViewExpanded)
    }
    
    @Test
    fun `the calibration offer waits until the setup tab is shown`() {
        setCalibrationOffered(false)
        ShadowDialog.reset()
        val activity = launch().get()
        assertNull(ShadowDialog.getLatestDialog())
        
        selectTab(activity, 1)
        assertNotNull(ShadowDialog.getLatestDialog())
    }
    
    @Test
    fun `tab, sub-screen and typed text survive recreation`() {
        val controller = launch(SettingsActivity.intentFor(application, SettingsScreens.LAYOUT))
        controller.get().findViewById<EditText>(R.id.try_it_out_field).setText("Hallo")
        controller.recreate()
        val activity = controller.get()
        
        assertTab(activity, setup = true)
        assertEquals(activity.getString(R.string.cat_layout), title(activity))
        assertEquals("Hallo", activity.findViewById<EditText>(R.id.try_it_out_field).text.toString())
        
        // Back must not pop the restored sub-screen while the other tab is shown.
        selectTab(activity, 0)
        controller.recreate()
        assertTab(controller.get(), setup = false)
        controller.get().onBackPressedDispatcher.onBackPressed()
        assertTrue(controller.get().isFinishing)
    }
    
    @Test
    fun `version and code show in the footer on the setup tab and in the field on the start tab`() {
        val activity = launch().get()
        val info = application.packageManager.getPackageInfo(application.packageName, 0)
        val footer = activity.findViewById<TextView>(R.id.settings_version_footer)
        
        val watermark = activity.findViewById<TextView>(R.id.try_it_out_version)
        val expected = "${activity.getString(R.string.app_name)} ${info.versionName} (${info.longVersionCode})"
        
        assertEquals(expected, watermark.text.toString())
        assertEquals(expected, footer.text.toString())
        assertEquals(View.GONE, footer.visibility)
        
        selectTab(activity, 1)
        assertEquals(View.VISIBLE, footer.visibility)
    }
}
