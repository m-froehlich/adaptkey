// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import de.froehlichmedia.adaptkey.R

/**
 * One sub-screen of the settings hierarchy.
 *
 * @property id stable identifier; also the key of the root page's entry row and the value of
 *           [SettingsActivity.EXTRA_SCREEN] / [SettingsActivity.SettingsFragment.ARG_SCREEN]
 * @property xmlRes the preference XML this screen inflates
 * @property titleRes toolbar title and root entry title
 * @property summaryRes root entry summary (what the screen contains)
 * @property glyph the [GlyphIconDrawable] glyph of the root entry
 * @property parentId the parent screen's id, or null for a child of the root page
 */
data class SettingsScreen(
    val id: String,
    @XmlRes val xmlRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    val glyph: String,
    val parentId: String? = null
)

/** A preference declared in a screen's XML; [defaultValue] is the raw `android:defaultValue`, if any. */
data class SettingsScreenEntry(val key: String, val tag: String, val defaultValue: String? = null) {
    /** Whether this is a group header (category) rather than a setting/action row. */
    val isGroup: Boolean
        get() = tag == "PreferenceCategory" || tag == "PreferenceScreen"
}

/**
 * The settings hierarchy: the root page ([SettingsActivity] with an argument-less [SettingsActivity.SettingsFragment])
 * lists [all] in order, each opening a [SettingsActivity.SettingsFragment] for its XML. Every screen is hosted by
 * that fragment; open one directly (optionally scrolled to a key) with
 * [SettingsActivity.intentFor].
 */
object SettingsScreens {

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    val CALIBRATION = SettingsScreen(
        "screen_calibration", R.xml.settings_calibration, R.string.cat_calibration,
        R.string.settings_screen_calibration_summary, "◎"
    )
    val DICTIONARY = SettingsScreen(
        "screen_dictionary", R.xml.settings_dictionary, R.string.cat_dictionary,
        R.string.settings_screen_dictionary_summary, "📚"
    )
    val CORRECTION = SettingsScreen(
        "screen_correction", R.xml.settings_correction, R.string.cat_capitalisation,
        R.string.settings_screen_correction_summary, "✓"
    )
    val KEYS = SettingsScreen(
        "screen_keys", R.xml.settings_keys, R.string.cat_key_behavior,
        R.string.settings_screen_keys_summary, "⌨"
    )
    val LAYOUT = SettingsScreen(
        "screen_layout", R.xml.settings_layout, R.string.cat_layout,
        R.string.settings_screen_layout_summary, "▦"
    )
    val FEEDBACK = SettingsScreen(
        "screen_feedback", R.xml.settings_feedback, R.string.cat_feedback,
        R.string.settings_screen_feedback_summary, "♪"
    )
    val BACKUP_DIAGNOSTICS = SettingsScreen(
        "screen_backup_diagnostics", R.xml.settings_backup_diagnostics, R.string.settings_screen_backup_diagnostics_title,
        R.string.settings_screen_backup_diagnostics_summary, "☁"
    )
    val INFO = SettingsScreen(
        "screen_info", R.xml.settings_info, R.string.cat_info,
        R.string.settings_screen_info_summary, "ℹ"
    )

    /** Every screen, in root-page order. */
    val all: List<SettingsScreen> = listOf(CALIBRATION, DICTIONARY, CORRECTION, KEYS, LAYOUT, FEEDBACK, BACKUP_DIAGNOSTICS, INFO)

    /** @return the screen with [id], or null */
    fun byId(id: String?): SettingsScreen? = all.firstOrNull { it.id == id }

    /** @return the direct children of [parentId] (null = the root page), in order */
    fun childrenOf(parentId: String?): List<SettingsScreen> = all.filter { it.parentId == parentId }

    /**
     * Reads the keyed preferences of [screen]'s XML in declaration order, without inflating them
     * (no Preference objects, cheap enough for indexing).
     */
    fun entriesOf(context: Context, screen: SettingsScreen): List<SettingsScreenEntry> {
        val result = mutableListOf<SettingsScreenEntry>()
        val parser = context.resources.getXml(screen.xmlRes)
        try {
            while (parser.next() != XmlResourceParser.END_DOCUMENT) {
                if (parser.eventType != XmlResourceParser.START_TAG) {
                    continue
                }
                val key = parser.getAttributeValue(ANDROID_NS, "key") ?: continue
                result += SettingsScreenEntry(
                    key, parser.name.substringAfterLast('.'), parser.getAttributeValue(ANDROID_NS, "defaultValue")
                )
            }
        } finally {
            parser.close()
        }
        return result
    }

    /** @return the screen that declares preference [key], or null */
    fun screenForKey(context: Context, key: String): SettingsScreen? =
        all.firstOrNull { screen -> entriesOf(context, screen).any { it.key == key } }
}
