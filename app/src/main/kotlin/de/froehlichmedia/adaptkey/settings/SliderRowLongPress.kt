// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import androidx.preference.PreferenceViewHolder

/**
 * D-685: implemented by the settings screens' slider preference classes ([AdaptSeekBarPreference],
 * [LabeledSeekBarPreference]) so the fragment can arm the rows' long-press undo/reset menu - androidx
 * Preference has no long-click seam of its own (`setOnPreferenceLongClickListener` does not exist in
 * preference 1.2.1), and the row views only exist at bind time, so the hook travels with the classes.
 *
 * The long click lives on the ROW (title/summary area), never on the SeekBar widget itself: the bar
 * consumes its own touches as it must (the drag is the slider's primary interaction), so the menu is
 * reached the ordinary list-row way.
 */
interface SliderRowLongPress {

    /** Set by the fragment's slider walk; invoked from the bound row's long click. */
    var onRowLongPress: (() -> Unit)?

    companion object {

        /** The shared bind-time row hook: [handler] runs when armed, otherwise the row reports unhandled. */
        fun bindRowLongPress(holder: PreferenceViewHolder, handler: (() -> Unit)?) {
            holder.itemView.setOnLongClickListener {
                if (handler != null) {
                    handler.invoke()
                    true
                } else {
                    false
                }
            }
        }
    }
}
