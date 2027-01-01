// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.snippet.Snippet
import de.froehlichmedia.adaptkey.snippet.SnippetStore
import java.text.Collator
import java.util.Locale

/** D-677: the editor of the text snippets: a list by shortcut with a search, and a dialog to add, change or delete one. */
class SnippetsActivity : SettingsScreenActivity() {
    
    private lateinit var searchField: EditText
    private lateinit var emptyView: TextView
    private lateinit var adapter: ArrayAdapter<String>
    private val shown = ArrayList<Snippet>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_snippets)
        title = getString(R.string.d677_title)
        
        // D-188: keeps the list clear of the navigation bar, as in BlacklistActivity.
        val root = findViewById<View>(R.id.snippets_root)
        val basePadding = root.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            v.setPadding(basePadding, basePadding, basePadding, basePadding + maxOf(navBars.bottom, gestures.bottom))
            insets
        }
        
        searchField = findViewById(R.id.snippets_search)
        emptyView = findViewById(R.id.snippets_empty)
        adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, ArrayList<String>()) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                return super.getView(position, convertView, parent).also { view ->
                    (view as TextView).isSingleLine = true
                    view.ellipsize = TextUtils.TruncateAt.END
                }
            }
        }
        val listView = findViewById<ListView>(R.id.snippets_list)
        listView.adapter = adapter
        listView.setOnItemClickListener { _, _, position, _ -> edit(shown[position]) }
        findViewById<Button>(R.id.snippets_add).setOnClickListener { edit(null) }
        searchField.doAfterTextChanged { refresh() }
        refresh()
    }
    
    private fun refresh() {
        val all = SnippetStore.all(this)
        val query = searchField.text.toString().trim()
        val collator = Collator.getInstance(Locale.getDefault())
        shown.clear()
        shown.addAll(
            all.filter { it.shortcut.contains(query, ignoreCase = true) || it.expansion.contains(query, ignoreCase = true) }
                .sortedWith(compareBy(collator) { it.shortcut })
        )
        adapter.clear()
        adapter.addAll(shown.map { "${it.shortcut}  →  ${it.expansion.trim().replace(LINE_BREAKS, " ↵ ")}" })
        searchField.visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        emptyView.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        emptyView.setText(if (all.isEmpty()) R.string.d677_empty else R.string.d677_no_match)
    }
    
    private fun save(shortcut: String, expansion: String, edited: Snippet?, dialog: AlertDialog) {
        SnippetStore.put(this, shortcut, expansion, System.currentTimeMillis(), edited?.shortcut)
        dialog.dismiss()
        refresh()
    }
    
    private fun confirmDelete(snippet: Snippet) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.credentials_remove_confirm_title, snippet.shortcut))
            .setPositiveButton(R.string.credentials_remove_confirm_action) { _, _ ->
                SnippetStore.remove(this, snippet.shortcut)
                Toast.makeText(this, getString(R.string.credentials_removed, snippet.shortcut), Toast.LENGTH_SHORT).show()
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    
    /** Opens the dialog for [snippet], or for a new one when it is null. */
    private fun edit(snippet: Snippet?) {
        val shortcutField = EditText(this).apply {
            id = R.id.snippet_shortcut
            setHint(R.string.d677_shortcut)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(Snippet.MAX_SHORTCUT_LENGTH))
            setText(snippet?.shortcut)
        }
        val expansionField = EditText(this).apply {
            id = R.id.snippet_expansion
            setHint(R.string.d677_expansion)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            filters = arrayOf(InputFilter.LengthFilter(Snippet.MAX_EXPANSION_LENGTH))
            setText(snippet?.expansion)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(shortcutField)
            addView(expansionField)
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(if (snippet == null) R.string.d677_add else R.string.d677_edit)
            .setView(container)
            .setPositiveButton(R.string.learned_words_save_action, null)
            .setNegativeButton(android.R.string.cancel, null)
        if (snippet != null) {
            builder.setNeutralButton(R.string.credentials_remove_confirm_action) { _, _ -> confirmDelete(snippet) }
        }
        val dialog = builder.create()
        dialog.show()
        
        val saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        fun validate() {
            val shortcut = shortcutField.text.toString().trim()
            val isShortcutValid = Snippet.isValidShortcut(shortcut)
            shortcutField.error = if (shortcut.isEmpty() || isShortcutValid) null else getString(R.string.d677_shortcut_invalid)
            saveButton.isEnabled = isShortcutValid && Snippet.isValidExpansion(expansionField.text.toString())
        }
        shortcutField.doAfterTextChanged { validate() }
        expansionField.doAfterTextChanged { validate() }
        validate()
        // Set here and not in the builder, as the dialog has to stay open while the user is asked about replacing.
        saveButton.setOnClickListener {
            val shortcut = shortcutField.text.toString().trim()
            val expansion = expansionField.text.toString()
            val existing = SnippetStore.find(this, shortcut)
            if (existing == null || existing.key == snippet?.key) {
                save(shortcut, expansion, snippet, dialog)
            } else {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.d677_replace_title, existing.shortcut))
                    .setMessage(existing.preview)
                    .setPositiveButton(R.string.d677_replace) { _, _ -> save(shortcut, expansion, snippet, dialog) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }
    
    private companion object {
        
        /** Line breaks with the blanks and empty lines around them. */
        val LINE_BREAKS = Regex("\\s*\\n\\s*")
    }
}
