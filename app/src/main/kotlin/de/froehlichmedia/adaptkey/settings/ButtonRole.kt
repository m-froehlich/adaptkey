// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.res.ColorStateList
import android.graphics.Color
import androidx.appcompat.widget.TooltipCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.R as MaterialR
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import de.froehlichmedia.adaptkey.R

/** D-701, D-710: what a button on the pages for language packs and the mini-LLM does, told by its look. */
internal enum class ButtonRole(private val usualIcon: Int) {
    
    /** Gets something new, which is an offer: filled in a pale mint. */
    INSTALL(R.drawable.ic_action_download),
    
    /** Gets something newer, the step to take now: filled in the blue of the space bar's update marker. */
    UPDATE(R.drawable.ic_action_update),
    
    /** Ends something that is running, neutral. */
    CANCEL(R.drawable.ic_action_cancel),
    
    /** Opens the menu with the less important actions, neutral. */
    MENU(R.drawable.ic_action_more);
    
    /**
     * Gives a round button the look and the icon of this role. It may be called again with another role.
     *
     * @param button a button with one of the icon button styles
     * @param description what it does, for screen readers and as a tooltip
     * @param icon the icon if it is not the usual one of this role
     */
    fun applyTo(button: MaterialButton, description: String, icon: Int = usualIcon) {
        val content = contentColor(button)
        val fill = when (this) {
            INSTALL -> button.context.getColor(R.color.install_background)
            UPDATE -> button.context.getColor(R.color.space_update_background)
            CANCEL, MENU -> Color.TRANSPARENT
        }
        val disabledFill = if (fill == Color.TRANSPARENT) fill else withAlpha(onSurface(button), 0.12f)
        button.setIconResource(icon)
        button.iconTint = states(content, withAlpha(onSurface(button), 0.38f))
        button.backgroundTintList = states(fill, disabledFill)
        button.rippleColor = ColorStateList.valueOf(withAlpha(content, 0.16f))
        button.contentDescription = description
        TooltipCompat.setTooltipText(button, description)
    }
    
    private fun contentColor(button: MaterialButton): Int = when (this) {
        INSTALL -> button.context.getColor(R.color.install_icon)
        UPDATE -> button.context.getColor(R.color.space_update_text)
        CANCEL, MENU -> MaterialColors.getColor(button, MaterialR.attr.colorOnSurfaceVariant)
    }
    
    private fun onSurface(button: MaterialButton): Int = MaterialColors.getColor(button, MaterialR.attr.colorOnSurface)
    
    private fun withAlpha(color: Int, alpha: Float): Int = ColorUtils.setAlphaComponent(color, (alpha * 255).toInt())
    
    private fun states(enabled: Int, disabled: Int) =
        ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(disabled, enabled))
}
