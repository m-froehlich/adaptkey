// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.appcompat.app.ActionBar
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The settings hierarchy: root entries, navigation, and that the split lost no preference. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsHierarchyRoboTest {
    
    /** Every non-category key of the former single-page settings_preferences.xml. */
    private val formerKeys = setOf(
        "info_privacy", "info_license", "info_version", "onboarding_replay", "d89_feature_overview",
        "d478_ui_language", "k01_calibration", "d474_touch_learning", "d280_language_packs",
        "d398_sustained_language_switch_threshold", "d615_layout_follows_explicit_language_switch",
        "c05_blacklist", "d177_learned_words", "d389_learned_word_expiry_window",
        "d177_pending_blacklist_expiry_days", "d142_credentials", "d224_save_credentials",
        "d191_contacts_suggestions_enabled", "d353_autocorrect_aggressiveness", "d618_verbatim_chip",
        "d352_auto_split_mode", "d391_auto_merge_aggressiveness", "d348_double_tap_backspace_undo",
        "c04_highlight_color", "d556_resort_delay_ms", "c03_max_suggestions", "d500_auto_capitalisation",
        "c10_comma_line_not_sentence_start", "c07_shift_grace_ms", "c06_model", "c06_llm_threshold",
        "d508_calibration_profile", "d32_longpress_delay_ms", "d614_alt_popup_hysteresis_dp",
        "double_tap_delay_ms", "d508_backspace_repeat_initial_delay_ms", "d361_backspace_sticky",
        "d401_cursor_control", "d19_surface_swipe", "g03_swipe_down_dismiss", "d516_glide_typing",
        "d508_space_swipe_scale", "d508_field_swipe_scale", "c09_number_row", "d515_apostrophe_key",
        "d507_combined_key_mode", "d555_bottom_row_emoji_key", "d55_space_below_number_row",
        "d55_space_above_space_row", "c01_space_weight", "c01_comma_weight", "c01_period_weight",
        "c01_backspace_extra", "c01_shift_extra", "d486_bottom_inset_mode", "d05_key_sound",
        "d06_key_haptics", "caps_lock_haptics_enabled", "d278_backup", "d_diag_enabled", "d_diag_log"
    )
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    private fun shownFragment(activity: SettingsActivity): PreferenceFragmentCompat {
        activity.supportFragmentManager.executePendingTransactions()
        return activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
    }
    
    @Test
    fun `the screens together declare exactly the former keys, each once`() {
        val keys = SettingsScreens.all.flatMap { screen ->
            SettingsScreens.entriesOf(context, screen).filterNot { it.isGroup }.map { it.key }
        }
        assertEquals("no key may appear on two screens", keys.size, keys.toSet().size)
        assertEquals(formerKeys, keys.toSet())
    }
    
    @Test
    fun `the root lists one entry per screen and has 5 to 9 entries`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = shownFragment(activity).preferenceScreen
        
        assertTrue(SettingsScreens.all.size in 5..9)
        assertEquals(SettingsScreens.all.map { it.id }, (0 until root.preferenceCount).map { root.getPreference(it).key })
        for (screen in SettingsScreens.all) {
            assertEquals(screen, SettingsScreens.screenForKey(context, SettingsScreens.entriesOf(context, screen).last().key))
        }
    }
    
    @Test
    fun `an entry opens its screen with title and up arrow, and up returns to the root`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = shownFragment(activity)
        root.findPreference<Preference>(SettingsScreens.CORRECTION.id)!!.performClick()
        
        val sub = shownFragment(activity)
        assertNotNull(sub.findPreference<Preference>(SettingsStore.KEY_HIGHLIGHT_COLOR))
        assertEquals(activity.getString(R.string.cat_capitalisation), activity.supportActionBar!!.title.toString())
        assertTrue(activity.supportActionBar!!.displayOptions and ActionBar.DISPLAY_HOME_AS_UP != 0)
        
        assertTrue(activity.onSupportNavigateUp())
        shownFragment(activity)
        assertEquals(activity.getString(R.string.settings_title), activity.supportActionBar!!.title.toString())
        assertEquals(0, activity.supportActionBar!!.displayOptions and ActionBar.DISPLAY_HOME_AS_UP)
        assertTrue(!activity.isFinishing)
    }
    
    @Test
    fun `programmatic wiring follows its preference onto the sub-screen`() {
        val activity = Robolectric.buildActivity(
            SettingsActivity::class.java, SettingsActivity.intentFor(context, SettingsScreens.CORRECTION)
        ).setup().get()
        val fragment = shownFragment(activity)
        
        val slider = fragment.findPreference<LabeledSeekBarPreference>(SettingsStore.KEY_AUTOCORRECT_AGGRESSIVENESS)!!
        assertEquals(context.resources.getStringArray(R.array.d353_autocorrect_aggressiveness_values).toList(), slider.values)
        val threshold = fragment.findPreference<Preference>(SettingsStore.KEY_LLM_THRESHOLD)!!
        assertTrue(threshold.summary.toString().contains("\n"))
    }
}
