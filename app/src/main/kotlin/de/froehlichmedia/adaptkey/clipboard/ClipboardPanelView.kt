// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.theme.Skin
import de.froehlichmedia.adaptkey.theme.SkinResolver

/**
 * D-676: the clipboard history (V-05) in the place of the keys: a title with the button that clears the history, and below it one line per
 * clip with its age, the pinned ones on top. The way back is the button in the extra row the panel was opened with.
 */
class ClipboardPanelView(context: Context) : LinearLayout(context) {
    
    interface Listener {
        
        /** A tap on a clip. */
        fun onPaste(entry: ClipEntry)
        
        /** A long press on a clip, which asks for its actions. */
        fun onActions(entry: ClipEntry)
        
        /** A tap on the button that clears the history. */
        fun onClear()
    }
    
    var listener: Listener? = null
    
    private var skin: Skin = SkinResolver.original(context)
    private var entries: List<ClipEntry> = emptyList()
    private var now = 0L
    private var selected: String? = null
    
    private val title = TextView(context).apply {
        setText(R.string.d676_title)
        gravity = Gravity.CENTER_VERTICAL
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setPadding(dp(PADDING_DP), 0, dp(PADDING_DP), 0)
    }
    private val clearButton = TextView(context).apply {
        text = "🗑"
        contentDescription = context.getString(R.string.d676_clear)
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setOnClickListener { listener?.onClear() }
    }
    private val rows = LinearLayout(context).apply {
        orientation = VERTICAL
    }
    
    init {
        orientation = VERTICAL
        val header = LinearLayout(context)
        header.addView(title, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        header.addView(clearButton, LayoutParams(dp(HEADER_HEIGHT_DP), LayoutParams.MATCH_PARENT))
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, dp(HEADER_HEIGHT_DP)))
        val scroll = ScrollView(context)
        scroll.addView(rows)
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        applySkin(skin)
    }
    
    /**
     * Shows the clips. All lines are built anew, which also cancels a touch that is going on: no tap can meet another clip than the one it
     * was aimed at.
     *
     * @param newEntries the clips in display order
     * @param time the current time in epoch milliseconds, for the ages
     * @param selectedText the text of the clip whose actions are offered in the suggestion bar, or null
     */
    fun show(newEntries: List<ClipEntry>, time: Long, selectedText: String?) {
        entries = newEntries
        now = time
        selected = selectedText
        render()
    }
    
    fun applySkin(newSkin: Skin) {
        skin = newSkin
        setBackgroundColor(newSkin.emojiPanelBackground)
        title.setTextColor(newSkin.emojiTabText)
        clearButton.setTextColor(newSkin.emojiTabText)
        render()
    }
    
    private fun render() {
        rows.removeAllViews()
        clearButton.visibility = if (entries.any { !it.isPinned }) View.VISIBLE else View.INVISIBLE
        if (entries.isEmpty()) {
            val empty = label(context.getString(R.string.d676_empty), skin.keyHint)
            empty.gravity = Gravity.CENTER
            rows.addView(empty, LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT_DP)))
            return
        }
        val ages = ClipAge(resources.configuration.locales.get(0))
        for ((index, entry) in entries.withIndex()) {
            if (index > 0 && entries[index - 1].isPinned && !entry.isPinned) {
                val divider = View(context)
                divider.setBackgroundColor(skin.emojiFramedTabStroke)
                rows.addView(divider, LayoutParams(LayoutParams.MATCH_PARENT, dp(1)))
            }
            rows.addView(row(entry, ages.text(entry.capturedAt, now)), LayoutParams(LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT_DP)))
        }
    }
    
    private fun row(entry: ClipEntry, age: String): View {
        val row = LinearLayout(context)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(PADDING_DP), 0, dp(PADDING_DP), 0)
        if (entry.text == selected) {
            row.setBackgroundColor(skin.emojiFramedTabFill)
        }
        if (entry.isPinned) {
            val pin = label("📌", skin.emojiTabText)
            pin.setPadding(0, 0, dp(6), 0)
            row.addView(pin)
        }
        row.addView(label(preview(entry.text), skin.emojiTabText), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val time = label(age, skin.keyHint)
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        time.setPadding(dp(PADDING_DP), 0, 0, 0)
        row.addView(time)
        row.setOnClickListener { listener?.onPaste(entry) }
        row.setOnLongClickListener {
            listener?.onActions(entry)
            true
        }
        return row
    }
    
    private fun label(content: String, color: Int): TextView {
        return TextView(context).apply {
            text = content
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        }
    }
    
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    
    companion object {
        
        private const val HEADER_HEIGHT_DP = 44
        private const val ROW_HEIGHT_DP = 40
        private const val PADDING_DP = 12
        
        /** More of a clip never fits into its line. */
        private const val PREVIEW_LENGTH = 200
        
        private val WHITESPACE = Regex("\\s+")
        
        /** The start of [text] in one line. */
        internal fun preview(text: String): String = text.trim().take(PREVIEW_LENGTH).replace(WHITESPACE, " ")
    }
}
