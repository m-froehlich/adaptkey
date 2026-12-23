// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import android.widget.SeekBar
import android.widget.TextView
import androidx.preference.PreferenceViewHolder
import androidx.preference.SeekBarPreference
import kotlin.math.roundToInt

/**
 * D-685: the settings screens' plain numeric slider - an [androidx.preference.SeekBarPreference]
 * carrying the three seams the stock class cannot:
 *
 * - the XML `android:defaultValue` is captured into [SliderDefaults] at inflation (the single
 *   source of truth; the `DEF_*` constants in [SettingsStore] are deliberately not consulted), so
 *   the rows' long-press menu can offer "reset to default";
 * - the row's long-press arms the undo/reset menu via [onRowLongPress] (see [SliderRowLongPress]);
 * - **the touch drag rasters** (plan §5): `app:seekBarIncrement` is keyboard/D-Pad-only in androidx
 *   preference 1.2.1 (`setKeyProgressIncrement` feeds the key path; `onProgressChanged` takes the
 *   raw thumb position `mMin + progress`), so without this class every declared 10/50/5-step is
 *   effectively delta 1. The stock listener is rebound with a snapping one: the VALUE LABEL shows
 *   the snapped value live while the thumb keeps following the finger, and on release the value
 *   lands on the nearest notch - through [callChangeListener], so the D-685 recorder records exactly
 *   one persist per release (today's convention) and a veto restores thumb and label to the stored
 *   value. Keyboard/D-Pad increments keep working unchanged (the library's own key path).
 */
class AdaptSeekBarPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SeekBarPreference(context, attrs), SliderRowLongPress {

    override var onRowLongPress: (() -> Unit)? = null

    private var valueLabel: TextView? = null

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any? {
        val value = super.onGetDefaultValue(a, index)
        // The key is read before the default inside Preference's own constructor, so it is set here.
        SliderDefaults.put(key, value?.toString() ?: "")
        return value
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        SliderRowLongPress.bindRowLongPress(holder, onRowLongPress)
        // The library's own listener is private and its label update private with it - rebinding is
        // the only seam. Everything the old listener did (persist on release, label while dragging,
        // veto resync) is re-implemented below, snapped.
        val bar = holder.findViewById(androidx.preference.R.id.seekbar) as? SeekBar ?: return
        valueLabel = holder.findViewById(androidx.preference.R.id.seekbar_value) as? TextView
        var trackingTouch = false
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {

            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val snapped = snapToIncrement(getMin() + progress, getMin(), getMax(), getSeekBarIncrement())
                if (fromUser && trackingTouch) {
                    // Dragging: the label shows the snapped value live, the thumb keeps following
                    // the finger (no fighting the hand mid-gesture).
                    valueLabel?.text = snapped.toString()
                } else if (fromUser) {
                    // Keyboard/D-Pad (not touch tracking): the library persisted immediately - the
                    // convention stays, snapped.
                    applySnapped(seekBar, snapped)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                trackingTouch = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                trackingTouch = false
                applySnapped(seekBar, snapToIncrement(getMin() + seekBar.progress, getMin(), getMax(), getSeekBarIncrement()))
            }
        })
    }

    /** The release path: accept the snapped value or restore the stored one, then land on the notch. */
    private fun applySnapped(seekBar: SeekBar, snapped: Int) {
        if (snapped != getValue()) {
            if (callChangeListener(snapped)) {
                setValue(snapped)
                seekBar.progress = snapped - getMin()
                return
            }
            // Vetoed: label and thumb return to the stored value.
            valueLabel?.text = getValue().toString()
            seekBar.progress = getValue() - getMin()
            return
        }
        // Released back onto the stored value: just place the thumb on its notch (a release between
        // notches that snaps back to the start value would otherwise rest mid-track).
        seekBar.progress = snapped - getMin()
    }

    companion object {

        /**
         * The release snap, pure for the unit tests: [value] moves to the nearest multiple of
         * [increment] above [min] (ties up), clamped into [min]..[max] - the clamp also carries a
         * range tail that the increment does not divide cleanly to the max. A non-positive
         * increment passes through (clamped only).
         */
        fun snapToIncrement(value: Int, min: Int, max: Int, increment: Int): Int {
            if (increment <= 0 || max <= min) {
                return value.coerceIn(min, max)
            }
            val notches = ((value - min).toDouble() / increment).roundToInt()
            return (min + notches * increment).coerceIn(min, max)
        }
    }
}
