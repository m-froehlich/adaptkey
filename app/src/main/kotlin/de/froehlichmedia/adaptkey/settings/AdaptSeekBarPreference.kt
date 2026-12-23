// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import androidx.preference.PreferenceViewHolder
import androidx.preference.SeekBarPreference

/**
 * D-685: the settings screens' plain numeric slider - an [androidx.preference.SeekBarPreference]
 * carrying the two seams the stock class cannot:
 *
 * - the XML `android:defaultValue` is captured into [SliderDefaults] at inflation (the single
 *   source of truth; the `DEF_*` constants in [SettingsStore] are deliberately not consulted), so
 *   the rows' long-press menu can offer "reset to default";
 * - the row's long-press arms the undo/reset menu via [onRowLongPress] (see [SliderRowLongPress]).
 *
 * The stock seekbar listener set stays untouched, so the release-persist convention is exactly the
 * library's. The touch-drag snapping (plan `slider-undo-and-snapping.md` §5 - `app:seekBarIncrement`
 * is keyboard/D-Pad-only in androidx preference 1.2.1, the touch path takes the raw thumb position)
 * lands in this class's own round.
 */
class AdaptSeekBarPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SeekBarPreference(context, attrs), SliderRowLongPress {

    override var onRowLongPress: (() -> Unit)? = null

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any? {
        val value = super.onGetDefaultValue(a, index)
        // The key is read before the default inside Preference's own constructor, so it is set here.
        SliderDefaults.put(key, value?.toString() ?: "")
        return value
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        SliderRowLongPress.bindRowLongPress(holder, onRowLongPress)
    }
}
