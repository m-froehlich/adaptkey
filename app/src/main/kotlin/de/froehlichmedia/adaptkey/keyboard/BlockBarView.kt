// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.theme.Skin

/**
 * D-716: the keys `:` `-` `/` above the number block, in the row of the suggestion bar. They look like the keys below them.
 *
 * @param onKey called with the tapped key
 */
class BlockBarView(context: Context, onKey: (Key) -> Unit) : LinearLayout(context) {
    
    private val keyViews = WideKeyLayout.ABOVE_BLOCK.map { key ->
        TextView(context).apply {
            text = key.label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, TEXT_SIZE_DP)
            isClickable = true
            setOnClickListener { onKey(key) }
        }
    }
    
    init {
        val gap = dp(KeyboardArrangement.KEY_GAP_DP)
        // Like the keys: a gap before each key and one behind the last.
        setPadding(0, 0, gap, 0)
        for (view in keyViews) {
            val params = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            params.setMargins(gap, dp(VERTICAL_MARGIN_DP), 0, dp(VERTICAL_MARGIN_DP))
            addView(view, params)
        }
    }
    
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()
    
    /** Colours the keys. */
    fun applySkin(skin: Skin) {
        fun shape(color: Int): Drawable = GradientDrawable().apply {
            setColor(color)
            cornerRadius = skin.keyCornerRadiusDp * resources.displayMetrics.density
            if (skin.keyBorderWidthDp > 0) {
                setStroke(dp(skin.keyBorderWidthDp).coerceAtLeast(1), skin.keyBorder)
            }
        }
        for (view in keyViews) {
            view.setTextColor(skin.keyText)
            view.background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), shape(skin.keyPressedBackground))
                addState(intArrayOf(), shape(skin.keyBackground))
            }
        }
    }
    
    private companion object {
        const val TEXT_SIZE_DP = 20f
        const val VERTICAL_MARGIN_DP = 3f
    }
}
