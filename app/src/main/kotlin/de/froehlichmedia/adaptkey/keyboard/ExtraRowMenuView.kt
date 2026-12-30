// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.theme.Skin

/**
 * D-713: the menu behind the extra row's three dots, for functions that are needed too rarely for a button of their own.
 *
 * It is a layer over the whole keyboard in the keyboard's own window: a popup window that takes the focus could take it from the app,
 * and a tap beside one that does not would type a letter. Here a tap beside the menu only closes it.
 *
 * @param context the keyboard's context
 */
class ExtraRowMenuView(context: Context) : FrameLayout(context) {
    
    /**
     * One line of the menu.
     *
     * @property glyph the sign in front of the label
     * @property label the text
     * @property checked whether the function is on, or null if it is not a switch
     * @property onClick what the tap does; the menu is closed before
     */
    class Item(val glyph: String, val label: String, val checked: Boolean?, val onClick: () -> Unit)
    
    init {
        visibility = View.GONE
        setOnClickListener { dismiss() }
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    
    private var isPrepared = false
    
    val isOpen: Boolean
        get() = visibility == View.VISIBLE
    
    /** Closes the menu without an action. */
    fun dismiss() {
        visibility = View.GONE
        removeAllViews()
    }
    
    private fun itemView(item: Item, skin: Skin): View {
        fun text(value: String) = TextView(context).apply {
            text = value
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(skin.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val line = LinearLayout(context)
        line.orientation = LinearLayout.HORIZONTAL
        line.setPadding(dp(16), 0, dp(16), 0)
        line.addView(text(item.glyph), LinearLayout.LayoutParams(dp(36), LinearLayout.LayoutParams.MATCH_PARENT))
        line.addView(text(item.label), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        if (item.checked == true) {
            val mark = text(CHECK_MARK)
            mark.gravity = Gravity.CENTER_VERTICAL or Gravity.END
            line.addView(mark, LinearLayout.LayoutParams(dp(32), LinearLayout.LayoutParams.MATCH_PARENT))
        }
        line.contentDescription = item.label
        line.accessibilityDelegate = object : View.AccessibilityDelegate() {
            
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.isCheckable = item.checked != null
                info.isChecked = item.checked == true
            }
        }
        line.setOnClickListener {
            dismiss()
            item.onClick()
        }
        return line
    }
    
    private fun cardOf(items: List<Item>, skin: Skin): LinearLayout {
        val card = LinearLayout(context)
        card.orientation = LinearLayout.VERTICAL
        card.isClickable = true
        card.minimumWidth = dp(MIN_WIDTH_DP)
        card.background = GradientDrawable().apply {
            setColor(skin.popupBackground)
            setStroke(dp(1), skin.popupBorder)
            cornerRadius = dp(8).toFloat()
        }
        card.elevation = dp(6).toFloat()
        ViewCompat.setAccessibilityPaneTitle(card, context.getString(R.string.d713_menu))
        for (item in items) {
            card.addView(itemView(item, skin), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ITEM_HEIGHT_DP)))
        }
        return card
    }
    
    /**
     * Draws the menu once without showing it, so that its signs and classes are loaded before the first tap on the three dots.
     *
     * @param items the lines of the menu
     * @param skin the colours
     */
    fun prepare(items: List<Item>, skin: Skin) {
        if (isPrepared || isOpen) {
            return
        }
        isPrepared = true
        val card = cardOf(items, skin)
        val unlimited = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        card.measure(unlimited, unlimited)
        card.layout(0, 0, card.measuredWidth, card.measuredHeight)
        val bitmap = Bitmap.createBitmap(card.width, card.height, Bitmap.Config.ARGB_8888)
        card.draw(Canvas(bitmap))
        bitmap.recycle()
    }
    
    /**
     * Opens the menu at the right edge, or moves it up where the keyboard is too low for it.
     *
     * @param items the lines from top to bottom
     * @param anchorBottom the lower edge of the three-dot button's row, in this view's coordinates
     * @param skin the colours
     */
    fun show(items: List<Item>, anchorBottom: Int, skin: Skin) {
        removeAllViews()
        isPrepared = true
        val card = cardOf(items, skin)
        val margin = dp(MARGIN_DP)
        val params = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END)
        params.topMargin = anchorBottom.coerceAtMost(height - margin - items.size * dp(ITEM_HEIGHT_DP)).coerceAtLeast(0)
        params.marginStart = margin
        params.marginEnd = margin
        addView(card, params)
        visibility = View.VISIBLE
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
    
    private companion object {
        
        private const val CHECK_MARK = "✓"
        private const val ITEM_HEIGHT_DP = 48
        private const val MARGIN_DP = 4
        private const val MIN_WIDTH_DP = 160
    }
}
