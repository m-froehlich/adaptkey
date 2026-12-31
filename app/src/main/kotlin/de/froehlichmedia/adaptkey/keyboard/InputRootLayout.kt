// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import kotlin.math.roundToInt

/**
 * The column of extra row, suggestion bar and keyboard. When the letters do not take the whole width, the rows above them keep to
 * the letters (D-716): the most likely suggestion is the leftmost one and would otherwise lie farthest from the right hand.
 *
 * @param keyboard the keys, which decide where the letters lie
 */
class InputRootLayout(context: Context, private val keyboard: AdaptKeyboardView) : LinearLayout(context) {
    
    /** The rows that keep to the letters. */
    var lettersOnly: List<View> = emptyList()
    
    var extraRow: ExtraRowView? = null
    
    /** The keys above the number block. */
    var blockBar: View? = null
    
    /** Whether there is a row the keys above the number block can lie in. */
    var blockBarAllowed = true
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }
    
    init {
        orientation = VERTICAL
    }
    
    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).roundToInt()
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val arrangement = keyboard.arrangeFor(width)
        val isNarrow = arrangement.form == KeyboardForm.NARROW
        for (view in lettersOnly) {
            val params = view.layoutParams as MarginLayoutParams
            params.leftMargin = if (isNarrow) px(arrangement.letters.left) else 0
            params.rightMargin = if (isNarrow) width - px(arrangement.letters.right) else 0
        }
        extraRow?.maxHeightPx = keyboard.lettersRowHeightPx.toInt()
        val block = arrangement.block
        blockBar?.let { bar ->
            // The visibility decides about the height of the slot, so it has to be right before the measuring below.
            val shown = isNarrow && block != null && blockBarAllowed
            bar.visibility = if (shown) View.VISIBLE else View.GONE
            if (shown) {
                val params = bar.layoutParams as MarginLayoutParams
                params.leftMargin = px(block!!.left)
                params.width = px(block.width)
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
