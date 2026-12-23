// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

/**
 * D-685: the sliders' XML defaults, captured at inflation for the long-press menu's "reset to
 * default" entry. The `android:defaultValue` in the four `settings_*.xml` screens stays the single
 * source of truth (the D-301 discipline) - [AdaptSeekBarPreference.onGetDefaultValue] and
 * [LabeledSeekBarPreference.onGetDefaultValue] register exactly what the XML carried and nothing
 * else ever writes here; the `DEF_*` constants in [SettingsStore] are deliberately NOT consulted,
 * so a future XML default change cannot drift apart from a second registry.
 *
 * Defaults only exist once the screen carrying the slider has been inflated (the fragment walk
 * reads them at long-press time, never earlier), and the map is read-only everywhere outside the
 * two capturing classes.
 */
object SliderDefaults {

    private val defaults = mutableMapOf<String, String>()

    fun put(key: String, defaultValue: String) {
        defaults[key] = defaultValue
    }

    /** The XML default for [key], or null before the screen's first inflation / for non-slider keys. */
    fun get(key: String): String? = defaults[key]
}
