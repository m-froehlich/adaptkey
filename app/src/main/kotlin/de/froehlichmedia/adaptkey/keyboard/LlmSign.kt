// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ReplacementSpan
import kotlin.math.ceil

/**
 * D-732: the letters "LLM" as the icon of the mini-LLM's button. They are drawn as wide as the button allows, whatever font size the user
 * has set, so that they never wrap. Their colour is that of the text.
 */
object LlmSign {
    
    /** The same in every language. */
    const val TEXT = "LLM"
    
    private const val WIDTH_DP = 28
    
    /** @param context for the size of the screen's pixels */
    fun text(context: Context): CharSequence {
        val span = SignSpan(WIDTH_DP * context.resources.displayMetrics.density)
        return SpannableString(TEXT).apply { setSpan(span, 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }
    
    private class SignSpan(private val widthPx: Float) : ReplacementSpan() {
        
        private fun signPaint(paint: Paint): Paint {
            val sign = Paint(paint)
            sign.typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
            sign.letterSpacing = -0.03f
            sign.textSize = 100f
            sign.textSize *= widthPx / sign.measureText(TEXT)
            return sign
        }
        
        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            fm?.let(paint::getFontMetricsInt)
            return ceil(widthPx).toInt()
        }
        
        override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val sign = signPaint(paint)
            val bounds = Rect()
            sign.getTextBounds(TEXT, 0, TEXT.length, bounds)
            canvas.drawText(TEXT, x + widthPx / 2 - bounds.exactCenterX(), (top + bottom) / 2f - bounds.exactCenterY(), sign)
        }
    }
}
