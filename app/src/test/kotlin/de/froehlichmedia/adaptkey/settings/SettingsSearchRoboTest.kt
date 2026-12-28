// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Intent
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.google.android.material.appbar.MaterialToolbar
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.time.Duration

/** The settings root's search: query -> results -> tap -> the sub-screen, scrolled to and highlighting the key. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsSearchRoboTest {

    private lateinit var controller: ActivityController<SettingsActivity>
    private lateinit var activity: SettingsActivity

    @Before
    fun setUp() {
        // No calibration offer dialog over the root page.
        PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication()).edit()
            .putBoolean(SettingsStore.KEY_CALIBRATION_OFFERED, true).commit()
        val intent = Intent(RuntimeEnvironment.getApplication(), SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)
        controller = Robolectric.buildActivity(SettingsActivity::class.java, intent).setup()
        activity = controller.get()
        awaitIndex()
    }

    private fun awaitIndex() {
        val deadline = System.currentTimeMillis() + 10_000
        while (activity.searchIndex == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
            idle()
        }
        assertNotNull("index not built", activity.searchIndex)
    }

    /** The root page's titles: the setup wizard, then one entry per screen. */
    private fun rootTitles(): List<String> =
        listOf(activity.getString(R.string.onboarding_replay_title)) + SettingsScreens.all.map { activity.getString(it.titleRes) }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun shownFragment(): SettingsActivity.SettingsFragment {
        activity.supportFragmentManager.executePendingTransactions()
        idle()
        return activity.supportFragmentManager.findFragmentById(R.id.settings_container) as SettingsActivity.SettingsFragment
    }

    private fun toolbar(view: View = activity.window.decorView): MaterialToolbar? = when (view) {
        is MaterialToolbar -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { toolbar(view.getChildAt(it)) }
        else -> null
    }

    private fun searchItem(): MenuItem {
        idle()
        return toolbar()!!.menu.findItem(R.id.settings_search)
    }

    private fun search(query: String): SearchView {
        val item = searchItem()
        item.expandActionView()
        val searchView = item.actionView as SearchView
        searchView.setQuery(query, false)
        idle()
        return searchView
    }

    private fun titles(fragment: PreferenceFragmentCompat): List<String> {
        val screen = fragment.preferenceScreen
        return (0 until screen.preferenceCount).map { screen.getPreference(it).title.toString() }
    }

    @Test
    fun `typing shows results, tapping one opens its screen at the highlighted preference`() {
        search("vibr")
        val root = shownFragment()
        assertTrue(root.isRoot)
        val first = root.preferenceScreen.getPreference(0)
        assertEquals(activity.getString(R.string.d06_haptics_title), first.title.toString())
        assertTrue(first.summary.toString().startsWith(activity.getString(R.string.cat_feedback)))

        first.performClick()
        val sub = shownFragment()
        assertFalse(sub.isRoot)
        assertNotNull(sub.findPreference<Preference>("d06_key_haptics"))
        assertEquals(activity.getString(R.string.cat_feedback), activity.supportActionBar!!.title.toString())
        assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
        assertFalse(searchItem().isActionViewExpanded)
        assertFalse(searchItem().isVisible)

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals("d06_key_haptics", sub.lastHighlightedKey)

        // Back returns to the root entries with the search field available again.
        activity.onBackPressedDispatcher.onBackPressed()
        val back = shownFragment()
        assertTrue(back.isRoot)
        assertEquals(rootTitles(), titles(back))
        assertTrue(searchItem().isVisible)
    }

    @Test
    fun `clearing the query restores the root entries and back closes the search`() {
                val searchView = search("export")
        assertEquals(activity.getString(R.string.d278_pref_title), titles(shownFragment()).first())

        searchView.setQuery("", false)
        idle()
        assertEquals(rootTitles(), titles(shownFragment()))

        searchView.setQuery("zzzzqqq", false)
        idle()
        assertEquals(listOf(activity.getString(R.string.settings_search_no_results)), titles(shownFragment()))

        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        assertFalse(searchItem().isActionViewExpanded)
        assertFalse(activity.isFinishing)
        assertEquals(rootTitles(), titles(shownFragment()))
    }

    @Test
    fun `the last row of a long screen is scrolled to and highlighted`() {
        val item = activity.searchIndex!!.items.first { it.preferenceKey == SettingsStore.KEY_BOTTOM_INSET_MODE }
        activity.openSearchResult(item)
        val sub = shownFragment()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertEquals(SettingsStore.KEY_BOTTOM_INSET_MODE, sub.lastHighlightedKey)
    }

    @Test
    fun `enter opens the top result`() {
        search("vibration").setQuery("vibration", true)
        val sub = shownFragment()
        assertFalse(sub.isRoot)
        assertNotNull(sub.findPreference<Preference>("d06_key_haptics"))
        assertFalse(searchItem().isActionViewExpanded)
    }

    @Test
    fun `an open query survives recreation`() {
        search("swipe")
        val expected = titles(shownFragment())
        assertTrue(expected.isNotEmpty())
        controller.recreate()
        activity = controller.get()
        awaitIndex()
        assertTrue(searchItem().isActionViewExpanded)
        assertEquals("swipe", (searchItem().actionView as SearchView).query.toString())
        assertEquals(expected, titles(shownFragment()))
    }

    @Test
    fun `a deep link arriving during a search closes it and back restores the root entries`() {
        search("vibr")
        controller.newIntent(SettingsActivity.intentFor(activity, SettingsScreens.LAYOUT, SettingsStore.KEY_BOTTOM_INSET_MODE))
        assertFalse(shownFragment().isRoot)
        assertFalse(searchItem().isActionViewExpanded)

        activity.onBackPressedDispatcher.onBackPressed()
        val root = shownFragment()
        assertTrue(root.isRoot)
        assertEquals(rootTitles(), titles(root))
        assertFalse(searchItem().isActionViewExpanded)
    }

    @Test
    fun `the setup wizard's result starts the wizard`() {
        search("wizard")
        shownFragment().preferenceScreen.getPreference(0).performClick()
        assertEquals(LanguagePacksActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        assertFalse(searchItem().isActionViewExpanded)
    }

    @Test
    fun `a screen result opens that screen`() {
        search("layout")
        val root = shownFragment()
        val layout = (0 until root.preferenceScreen.preferenceCount).map { root.preferenceScreen.getPreference(it) }
            .first { it.title.toString() == activity.getString(R.string.cat_layout) }
        layout.performClick()
        val sub = shownFragment()
        assertNotNull(sub.findPreference<Preference>(SettingsStore.KEY_BOTTOM_INSET_MODE))
    }
}
