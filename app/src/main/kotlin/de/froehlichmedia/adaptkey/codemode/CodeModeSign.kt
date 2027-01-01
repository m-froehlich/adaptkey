// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.codemode

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ReplacementSpan
import kotlin.math.ceil

/**
 * D-729: the sign of the code mode: `</>`, with a small lock behind it if the mode is remembered for the app. Both are drawn in the
 * colour of the text they stand in, as the lock emoji would always be coloured. The same sign is on the mode button, in its menu and in
 * the suggestion bar.
 */
object CodeModeSign {
    
    /** The sign without its lock, and what the text contains. */
    const val TEXT = "</>"
    
    /** The widest the sign may be: the buttons are 36 dp wide. */
    private const val MAX_WIDTH_DP = 32
    
    /**
     * @param context for the size of the screen's pixels
     * @param isForApp whether the mode is remembered for the app
     *
     * @return the sign, to be shown by any text view
     */
    fun text(context: Context, isForApp: Boolean): CharSequence {
        val span = SignSpan(isForApp, MAX_WIDTH_DP * context.resources.displayMetrics.density)
        return SpannableString(TEXT).apply { setSpan(span, 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }
    
    /**
     * Draws the sign in place of its text, no wider than [maxWidthPx] however large the user's font is.
     *
     * @property isLocked whether the lock is drawn
     */
    class SignSpan(val isLocked: Boolean, private val maxWidthPx: Float) : ReplacementSpan() {
        
        /** Everything is in proportion to the text size, so the sign only has to be measured once per paint. */
        private fun signPaint(paint: Paint): Paint {
            val sign = Paint(paint)
            sign.typeface = Typeface.DEFAULT_BOLD
            sign.textSize = paint.textSize * TEXT_SCALE
            sign.textSize *= (maxWidthPx / widthOf(sign)).coerceAtMost(1f)
            return sign
        }
        
        private fun widthOf(sign: Paint): Float {
            return sign.measureText(TEXT) + if (isLocked) sign.textSize * (LOCK_GAP + LOCK_WIDTH) else 0f
        }
        
        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            fm?.let(paint::getFontMetricsInt)
            return ceil(widthOf(signPaint(paint))).toInt()
        }
        
        override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            val sign = signPaint(paint)
            val bounds = Rect()
            sign.getTextBounds(TEXT, 0, TEXT.length, bounds)
            val baseline = (top + bottom) / 2f - bounds.exactCenterY()
            canvas.drawText(TEXT, x, baseline, sign)
            if (isLocked) {
                drawLock(canvas, x + sign.measureText(TEXT) + sign.textSize * LOCK_GAP, baseline, sign)
            }
        }
        
        private fun drawLock(canvas: Canvas, left: Float, bottom: Float, sign: Paint) {
            val size = sign.textSize
            val right = left + size * LOCK_WIDTH
            val bodyTop = bottom - size * LOCK_BODY_HEIGHT
            val corner = size * 0.06f
            canvas.drawRoundRect(left, bodyTop, right, bottom, corner, corner, sign)
            val shackle = Paint(sign)
            shackle.style = Paint.Style.STROKE
            shackle.strokeWidth = size * 0.1f
            val inset = size * 0.13f
            val radius = (right - left) / 2 - inset
            val arc = RectF(left + inset, bodyTop - size * 0.12f - radius, right - inset, bodyTop - size * 0.12f + radius)
            canvas.drawArc(arc, 180f, 180f, false, shackle)
            canvas.drawLine(arc.left, arc.centerY(), arc.left, bodyTop, shackle)
            canvas.drawLine(arc.right, arc.centerY(), arc.right, bodyTop, shackle)
        }
    }
    
    /** The letters are narrower than an emoji of the same text size, but there are three of them. */
    private const val TEXT_SCALE = 0.72f
    private const val LOCK_GAP = 0.06f
    private const val LOCK_WIDTH = 0.56f
    private const val LOCK_BODY_HEIGHT = 0.42f
}
