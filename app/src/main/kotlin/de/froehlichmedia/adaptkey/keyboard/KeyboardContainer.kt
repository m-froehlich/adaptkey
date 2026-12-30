// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.content.Context
import android.view.View
import android.widget.FrameLayout

/**
 * Holds the keys and the panels that take their place (L-03). A panel is always exactly as high as the keys it covers, whatever rows, key
 * height and spacing they have, so that opening and closing it does not move anything.
 */
class KeyboardContainer(context: Context, private val keyboard: View, private val panels: List<View>) : FrameLayout(context) {
    
    init {
        addView(keyboard)
        for (panel in panels) {
            addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val panel = panels.firstOrNull { it.visibility != View.GONE }
        if (panel != null) {
            // The keys are gone while a panel is shown, so the layout pass below leaves them out.
            keyboard.measure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            panel.layoutParams.height = keyboard.measuredHeight
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
