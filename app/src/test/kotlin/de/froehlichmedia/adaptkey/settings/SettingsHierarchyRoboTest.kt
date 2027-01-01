// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Intent
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.ActionBar
import androidx.core.view.children
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.google.android.material.appbar.MaterialToolbar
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
import kotlin.math.roundToInt

/** The settings hierarchy: root entries, navigation, and that the split lost no preference. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsHierarchyRoboTest {
    
    /** Every non-category key of the former single-page settings_preferences.xml, carried on through
     *  the split: post-split keys join here in screen order (D-636's d636_alt_hints_visible is the first). */
    private val formerKeys = setOf(
        "info_privacy", "info_license", "info_version", "d89_feature_overview",
        "d478_ui_language", "k01_calibration", "d474_touch_learning", "d280_language_packs",
        "d398_sustained_language_switch_threshold", "d615_layout_follows_explicit_language_switch",
        "c05_blacklist", "d177_learned_words", "d389_learned_word_expiry_window",
        "d177_pending_blacklist_expiry_days", "d142_credentials", "d224_save_credentials",
        "d191_contacts_suggestions_enabled", "d353_autocorrect_aggressiveness", "d618_verbatim_chip", "d682_emoji_chips",
        "d352_auto_split_mode", "d391_auto_merge_aggressiveness", "d348_double_tap_backspace_undo",
        "c04_highlight_color", "d556_resort_delay_ms", "c03_max_suggestions", "d500_auto_capitalisation",
        "c10_comma_line_not_sentence_start", "c07_shift_grace_ms", "c06_model", "d694_llm_enabled",
        "d508_calibration_profile", "d32_longpress_delay_ms", "d614_alt_popup_hysteresis_dp",
        "double_tap_delay_ms", "d670_double_space_period", "d508_backspace_repeat_initial_delay_ms",
        "d361_backspace_sticky",
        "d401_cursor_control", "d19_surface_swipe", "g03_swipe_down_dismiss", "d516_glide_typing",
        "d508_space_swipe_scale", "d508_field_swipe_scale", "c09_number_row", "d515_apostrophe_key_mode",
        "d507_combined_key_mode", "d555_bottom_row_emoji_key", "d686_enter_dictation", "d636_alt_hints_visible",
        "d681_keyboard_height", "d716_split_keyboard", "d55_space_below_number_row",
        "d55_space_above_space_row", "c01_comma_weight", "c01_period_weight",
        "c01_backspace_extra", "c01_shift_extra", "d486_bottom_inset_mode", "d05_key_sound",
        "d06_key_haptics", "caps_lock_haptics_enabled", "d278_backup", "d_diag_enabled",
        "d_diag_incognito_logging", "d_diag_log",
        "d191_contact_names_enabled", "d508_backspace_repeat_speed_percent", "d644_keyboard_skin",
        "d691_thorough_stock_cleanup", "d673_show_original", "d679_fetchling",
        "d684_foreign_words", "d684_multilingual_second",
        "d676_clipboard_history", "d676_clipboard_history_retention", "d677_snippets", "d729_forget_code_mode_apps"
    )
    
    /**
     * Every `android:defaultValue` of the former settings_preferences.xml, carried on through the split
     * (post-split keys join in screen order - D-636's d636_alt_hints_visible is the first). Its seven topic
     * categories' keys (`cat_*_group`, titles only, never persisted or referenced in code) are gone on
     * purpose: the root page's entries replace those headers.
     */
    private val formerDefaults = mapOf(
        "d474_touch_learning" to "true", "d398_sustained_language_switch_threshold" to "5",
        "d615_layout_follows_explicit_language_switch" to "true", "d389_learned_word_expiry_window" to "never",
        "d177_pending_blacklist_expiry_days" to "7", "d224_save_credentials" to "true",
        "d191_contacts_suggestions_enabled" to "false", "d353_autocorrect_aggressiveness" to "medium",
        "d618_verbatim_chip" to "true", "d682_emoji_chips" to "true", "d352_auto_split_mode" to "automatic",
        "d391_auto_merge_aggressiveness" to "off", "d348_double_tap_backspace_undo" to "true",
        "c04_highlight_color" to "#FF43A047", "d556_resort_delay_ms" to "0", "c03_max_suggestions" to "8",
        "d500_auto_capitalisation" to "true", "c10_comma_line_not_sentence_start" to "true",
        "c07_shift_grace_ms" to "300", "d32_longpress_delay_ms" to "200",
        "d614_alt_popup_hysteresis_dp" to "12", "double_tap_delay_ms" to "400",
        "d670_double_space_period" to "true",
        "d508_backspace_repeat_initial_delay_ms" to "400", "d361_backspace_sticky" to "true",
        "d401_cursor_control" to "true", "d19_surface_swipe" to "true", "g03_swipe_down_dismiss" to "true",
        "d516_glide_typing" to "false", "d508_space_swipe_scale" to "100", "d508_field_swipe_scale" to "100",
        "c09_number_row" to "true", "d515_apostrophe_key_mode" to "english_only", "d507_combined_key_mode" to "symbol",
        "d555_bottom_row_emoji_key" to "true", "d686_enter_dictation" to "true", "d636_alt_hints_visible" to "true",
        "d681_keyboard_height" to "normal", "d716_split_keyboard" to "automatic",
        "d55_space_below_number_row" to "7",
        "d55_space_above_space_row" to "7", "c01_comma_weight" to "140",
        "c01_period_weight" to "140", "c01_backspace_extra" to "10", "c01_shift_extra" to "0",
        "d486_bottom_inset_mode" to "auto", "d05_key_sound" to "false", "d06_key_haptics" to "false",
        "caps_lock_haptics_enabled" to "true", "d_diag_enabled" to "false",
        "d_diag_incognito_logging" to "false",
        "d191_contact_names_enabled" to "false", "d508_backspace_repeat_speed_percent" to "100",
        "d644_keyboard_skin" to "original", "d694_llm_enabled" to "true",
        "d691_thorough_stock_cleanup" to "true", "d673_show_original" to "true",
        "d684_foreign_words" to "accept",
        "d676_clipboard_history" to "false", "d676_clipboard_history_retention" to "day"
    )
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    private fun allEntries() = SettingsScreens.all.flatMap { SettingsScreens.entriesOf(context, it) }
    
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
    fun `the long pages are divided by headings, only the speed profile stands above them`() {
        for (screen in listOf(SettingsScreens.DICTIONARY, SettingsScreens.CORRECTION, SettingsScreens.KEYS, SettingsScreens.LAYOUT)) {
            val entries = SettingsScreens.entriesOf(context, screen)
            assertTrue(entries.count { it.isGroup } in 2..4)
            val ungrouped = entries.filter { !it.isGroup && it.groupKey == null }.map { it.key }
            assertEquals(if (screen == SettingsScreens.KEYS) listOf("d508_calibration_profile") else emptyList<String>(), ungrouped)
        }
    }
    
    /** D-714. */
    @Test
    fun `personal data and the mini-LLM have screens of their own`() {
        fun groupsOf(screen: SettingsScreen) = SettingsScreens.entriesOf(context, screen).filter { it.isGroup }.map { it.key }
        assertEquals(listOf("cat_input_languages_group", "cat_learned_words_group"), groupsOf(SettingsScreens.DICTIONARY))
        assertEquals(listOf("cat_credentials_contacts_group", "cat_snippets_group", "cat_clipboard_group", "cat_code_mode_group"), groupsOf(SettingsScreens.PERSONAL_DATA))
        assertEquals(
            listOf("c06_model", "d694_llm_enabled", "d673_show_original"),
            SettingsScreens.entriesOf(context, SettingsScreens.LLM).filterNot { it.isGroup }.map { it.key }
        )
        val chips = SettingsScreens.entriesOf(context, SettingsScreens.CORRECTION).filter { it.key in setOf("d618_verbatim_chip", "d682_emoji_chips") }
        assertEquals(listOf("cat_suggestion_bar_group", "cat_suggestion_bar_group"), chips.map { it.groupKey })
        assertEquals(SettingsScreens.all.indexOf(SettingsScreens.CORRECTION) + 1, SettingsScreens.all.indexOf(SettingsScreens.LLM))
    }
    
    @Test
    fun `every former default is unchanged`() {
        val defaults = allEntries().filter { it.defaultValue != null }.associate { it.key to it.defaultValue }
        assertEquals(formerDefaults, defaults)
    }
    
    @Test
    fun `opening only the root persists the defaults of every screen`() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().clear().commit()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        
        // As before the split, the string sliders and SeekBarPreferences defaulting to 0 (their initial
        // value, so androidx skips the write) are not persisted.
        val sliders = allEntries().filter { it.tag == "LabeledSeekBarPreference" }.map { it.key }.toSet()
        val expected = formerDefaults - sliders - setOf("d556_resort_delay_ms", "c01_shift_extra")
        assertEquals(expected, prefs.all.filterKeys { it in expected }.mapValues { it.value.toString() })
    }
    
    @Test
    fun `a new deep-link intent opens its screen above the root`() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        controller.newIntent(SettingsActivity.intentFor(context, SettingsScreens.LAYOUT, "d486_bottom_inset_mode"))
        
        assertNotNull(shownFragment(activity).findPreference<Preference>("d486_bottom_inset_mode"))
        assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
    }
    
    @Test
    fun `the root starts with the setup wizard and lists one entry per screen, 5 to 10 of them`() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val root = shownFragment(activity).preferenceScreen
        
        assertTrue(SettingsScreens.all.size in 5..10)
        assertEquals(listOf(SettingsScreens.WIZARD_KEY) + SettingsScreens.all.map { it.id },
            (0 until root.preferenceCount).map { root.getPreference(it).key })
        for (screen in SettingsScreens.all) {
            assertEquals(screen, SettingsScreens.screenForKey(context, SettingsScreens.entriesOf(context, screen).last().key))
        }
    }
    
    @Test
    fun `an entry opens its screen with title and up arrow, and up returns to the root`() {
        val intent = Intent(context, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_SHOW_SETUP, true)
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().get()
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
    
    /** D-715. */
    @Test
    fun `the title carries the app icon on the root and the icon of the list on a screen`() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        fun logo() = (activity.window.decorView as ViewGroup).let { root ->
            generateSequence(listOf<View>(root)) { level -> level.flatMap { (it as? ViewGroup)?.children?.toList().orEmpty() }.ifEmpty { null } }
                .flatten().filterIsInstance<MaterialToolbar>().single().logo
        }
        val density = context.resources.displayMetrics.density
        assertTrue(logo() is LayerDrawable)
        assertEquals((32 * density).roundToInt(), logo()!!.intrinsicHeight)
        controller.newIntent(SettingsActivity.intentFor(context, SettingsScreens.LAYOUT))
        shownFragment(activity)
        assertTrue(logo() is GlyphIconDrawable)
        assertEquals((24 * density).toInt(), logo()!!.intrinsicWidth)
        assertTrue(activity.onSupportNavigateUp())
        shownFragment(activity)
        assertTrue(logo() is LayerDrawable)
    }
    
    /** D-715: a cloud promised the one thing this app does not have. */
    @Test
    fun `no screen has a cloud for an icon`() {
        assertTrue(SettingsScreens.all.none { "☁" in it.glyph })
    }
    
    @Test
    fun `programmatic wiring follows its preference onto the sub-screen`() {
        val activity = Robolectric.buildActivity(
            SettingsActivity::class.java, SettingsActivity.intentFor(context, SettingsScreens.CORRECTION)
        ).setup().get()
        val fragment = shownFragment(activity)
        
        val slider = fragment.findPreference<LabeledSeekBarPreference>(SettingsStore.KEY_AUTOCORRECT_AGGRESSIVENESS)!!
        assertEquals(context.resources.getStringArray(R.array.d353_autocorrect_aggressiveness_values).toList(), slider.values)
    }
}
