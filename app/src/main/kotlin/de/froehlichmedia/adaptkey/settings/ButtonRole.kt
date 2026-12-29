// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.res.ColorStateList
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import de.froehlichmedia.adaptkey.R

/** D-701: what a button on the pages for language packs and the mini-LLM does, told by its look. */
internal enum class ButtonRole {
    
    /** The step to take now, filled in the blue of the space bar's update marker. */
    PRIMARY,
    
    /** A further necessary step, with a blue outline. */
    SECONDARY,
    
    /** Possible, but nothing that needs to be done: blue text only. */
    QUIET,
    
    /** Ends something that is running, with a neutral outline. */
    CANCEL,
    
    /** Deletes something: small red text. */
    REMOVE;
    
    /**
     * Gives a button the look of this role. It may be called again with another role.
     *
     * @param button a button with the outlined style, which has no shadow
     */
    fun applyTo(button: MaterialButton) {
        val context = button.context
        val onSurface = MaterialColors.getColor(button, MaterialR.attr.colorOnSurface)
        val text = when (this) {
            PRIMARY -> context.getColor(R.color.space_update_text)
            SECONDARY, QUIET -> context.getColor(R.color.link_text)
            CANCEL -> onSurface
            REMOVE -> context.getColor(R.color.suggestion_blacklist_confirm_text)
        }
        val fill = if (this == PRIMARY) context.getColor(R.color.space_update_background) else Color.TRANSPARENT
        val disabledFill = if (this == PRIMARY) withAlpha(onSurface, 0.12f) else Color.TRANSPARENT
        val outlined = this == SECONDARY || this == CANCEL
        button.setTextColor(states(text, withAlpha(onSurface, 0.38f)))
        button.backgroundTintList = states(fill, disabledFill)
        button.strokeColor = states(text, withAlpha(onSurface, 0.12f))
        button.strokeWidth = if (outlined) maxOf(1, button.resources.displayMetrics.density.toInt()) else 0
        button.rippleColor = ColorStateList.valueOf(withAlpha(text, 0.16f))
        val padding = ((if (this == PRIMARY || outlined) 16 else 12) * button.resources.displayMetrics.density).toInt()
        // The red text ends where the lines below it end.
        button.setPaddingRelative(padding, button.paddingTop, if (this == REMOVE) 0 else padding, button.paddingBottom)
        if (this == REMOVE) {
            button.textSize = 13f
            val touchSize = (48 * button.resources.displayMetrics.density).toInt()
            button.minWidth = touchSize
            button.minimumWidth = touchSize
        }
    }
    
    private fun withAlpha(color: Int, alpha: Float): Int = ColorUtils.setAlphaComponent(color, (alpha * 255).toInt())
    
    private fun states(enabled: Int, disabled: Int) =
        ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(disabled, enabled))
}
