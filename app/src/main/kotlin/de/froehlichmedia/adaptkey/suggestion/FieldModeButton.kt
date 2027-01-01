// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * D-713: a button at the left of the suggestion bar that switches a mode of the focused field, such as the login suggestions or the
 * keyboard for web addresses. It looks like a button of the extra row and is hidden until the field needs it.
 *
 * @param context the keyboard's context
 * @param glyph the button's sign, which may be drawn by a span
 * @param description what a screen reader announces
 */
@SuppressLint("ViewConstructor")
class FieldModeButton(context: Context, glyph: CharSequence, description: String) : FrameLayout(context) {
    
    private var skin: Skin = SkinResolver.original(context)
    
    private val face = TextView(context).apply {
        text = glyph
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_PX, ExtraRowView.glyphSizePx(context))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    
    /** The button's sign. */
    var glyph: CharSequence = glyph
        set(value) {
            field = value
            face.text = value
        }
    
    private var flashAnimator: ValueAnimator? = null
    
    /** Whether the mode is on; the button's background shows it. */
    var active: Boolean = false
        set(value) {
            field = value
            isSelected = value
            showState()
        }
    
    init {
        contentDescription = description
        isClickable = true
        visibility = View.GONE
        val size = dp(FACE_SIZE_DP)
        addView(face, LayoutParams(size, size, Gravity.CENTER))
        applySkin(skin)
    }
    
    /** Re-colours the button from [newSkin], keeping its state. */
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.barBackground)
        showState()
    }
    
    private fun showState() {
        face.setTextColor(if (active) skin.extraRowActiveText else skin.extraRowButtonText)
        face.background = faceBackground()
    }
    
    /** D-142: pulses a few times to point out that the field might need this mode, without switching it on. */
    fun flash() {
        flashAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(1f, 0.3f)
        animator.duration = FLASH_DURATION_MS
        animator.repeatMode = ValueAnimator.REVERSE
        animator.repeatCount = FLASH_REPEAT_COUNT
        animator.addUpdateListener { face.alpha = it.animatedValue as Float }
        animator.addListener(object : AnimatorListenerAdapter() {
            
            override fun onAnimationEnd(animation: Animator) {
                face.alpha = 1f
                flashAnimator = null
            }
        })
        flashAnimator = animator
        animator.start()
    }
    
    private fun faceBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(if (active) skin.extraRowButtonActive else skin.extraRowButton)
            cornerRadius = dp(skin.buttonCornerRadiusDp.toInt()).toFloat()
        }
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
    
    private companion object {
        
        private const val FACE_SIZE_DP = 36
        private const val FLASH_DURATION_MS = 220L
        private const val FLASH_REPEAT_COUNT = 3
    }
}
