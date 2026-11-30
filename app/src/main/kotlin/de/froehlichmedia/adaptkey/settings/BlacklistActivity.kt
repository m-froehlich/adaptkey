// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import java.text.DateFormat
import java.text.Collator
import java.util.Date
import java.util.Locale

/**
 * Minimal blacklist editor (C-05 / A-04): lists the persisted blacklist, adds a word under a chosen
 * category, and removes an entry on tap. Language-aware - each dictionary language (DE / EN / EL) has its
 * own SQLite store and blacklist, so a language selector picks which one is edited, and it opens the very
 * store the running keyboard uses for that language. Backed directly by SQLite, so - like the other
 * Android-facing store layers - it is covered by instrumented rather than unit tests.
 */
class BlacklistActivity : SettingsScreenActivity() {
    
    private lateinit var store: SqliteDictionaryStore
    private var language: Language = Language.ENGLISH
    // D-280: the selectable languages - English (always bundled) plus whatever is currently installed -
    // resolved once in onCreate() rather than DictionaryLoader's own fixed constant, since which languages
    // exist is now a runtime, per-device fact rather than a fixed 3-entry list.
    private lateinit var languages: List<Language>
    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var adapter: ArrayAdapter<String>
    private val words = ArrayList<String>()
    // D-606: the exact-surface entries of the casing-scoped table (blacklist_casing), listed alongside
    // the folded ones so a rejected "Fröhlich" is findable and removable here. Removal and the provenance
    // popup must route to the casing-scoped store methods for these rows - a folded unblacklist call
    // would miss them by design (that is the whole point of the exact-match table).
    private val casingWords = HashSet<String>()
    // D-206: bundled entries (e.g. the archaic-spelling seed) are rarely of interest and should rarely be
    // removed at all - the list starts filtered to user-added entries only; this reveals bundled ones too.
    private var showBundled = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blacklist)
        title = getString(R.string.blacklist_title)
        
        // D-188: same edge-to-edge inset fix as CalibrationActivity's own K-01 fix (§13) - Android 15
        // (targetSdk 35) draws this activity edge-to-edge too, so its top/bottom controls (language
        // spinner, add row, list) were sliding under the status bar/display cutout and the gesture-nav
        // area, unusable there. Adds the inset on top of the layout's own static 16dp padding rather than
        // replacing it, so the existing spacing is unchanged everywhere the inset itself is zero.
        val root = findViewById<View>(R.id.blacklist_root)
        val basePadding = root.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            v.setPadding(
                basePadding,
                basePadding,
                basePadding,
                basePadding + maxOf(navBars.bottom, gestures.bottom)
            )
            insets
        }
        
        languages = DictionaryLoader.activeLanguages(this)
        // D-295: defaults to whichever language the keyboard itself currently/last had active, not always
        // the first entry (English) - see LearnedWordsActivity's identical block for the full reasoning.
        val initialLanguage = ActiveLanguageStore.load(this).takeIf { it in languages } ?: languages.first()
        openStore(initialLanguage)
        listView = findViewById(R.id.blacklist_list)
        emptyView = findViewById(R.id.blacklist_empty)
        
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList<String>())
        listView.adapter = adapter
        
        val languageSpinner = findViewById<Spinner>(R.id.blacklist_language_spinner)
        languageSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            languages.map { languageName(it) }
        )
        languageSpinner.setSelection(languages.indexOf(initialLanguage))
        languageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = languages[position]
                if (selected != language) {
                    openStore(selected)
                    refresh()
                }
            }
            
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        
        findViewById<CheckBox>(R.id.blacklist_show_bundled).setOnCheckedChangeListener { _, checked ->
            showBundled = checked
            refresh()
        }
        
        val categorySpinner = findViewById<Spinner>(R.id.blacklist_category)
        categorySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            BlacklistCategory.entries.map { it.name }
        )
        
        val wordField = findViewById<EditText>(R.id.blacklist_word)
        findViewById<Button>(R.id.blacklist_add).setOnClickListener {
            val word = wordField.text.toString().trim()
            if (word.isEmpty()) {
                return@setOnClickListener
            }
            val category = BlacklistCategory.entries[categorySpinner.selectedItemPosition]
            // D-488: a hand-typed entry records its own provenance.
            store.blacklist(word, category, BlacklistOrigin.EDITOR_MANUAL, System.currentTimeMillis())
            wordField.text.clear()
            refresh()
        }
        
        listView.setOnItemClickListener { _, _, position, _ -> confirmRemove(words[position]) }
        
        refresh()
    }
    
    /**
     * D-473-followup: matches [LearnedWordsActivity]'s own per-entry dialog layout (a word row with a copy
     * button beside it), per explicit request to align the two screens' usability - a neutral title (not
     * repeating [word], unlike the Learned Words dialog's own word-as-title), the word itself shown
     * read-only (no edit affordance - there is nothing here to save, unlike a Learned Words casing edit) with
     * the copy button beside it exactly as there, and no positive button at all (nothing to save, so that
     * slot simply stays empty rather than being filled with a placeholder). "Entfernen" takes the neutral
     * slot - the same position "Vergessen" (Forget) occupies in the Learned Words dialog - and Cancel (negative)
     * is untouched.
     */
    private fun confirmRemove(word: String) {
        val wordView = TextView(this).apply {
            text = word
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val copyButton = squareIconButton(COPY_GLYPH, getString(R.string.copy_to_clipboard_action)).apply {
            setOnClickListener { copyToClipboard(word) }
        }
        // D-488: the provenance button, same compact square shape as the copy button beside it - the
        // dialog's own button bar (Entfernen/Cancel + the reserved empty positive slot, §496) stays
        // untouched. Opens the D-488 info popup (origin + when, copyable).
        val infoButton = squareIconButton(INFO_GLYPH, getString(R.string.blacklist_entry_info_action)).apply {
            setOnClickListener { showBlacklistEntryInfo(word) }
        }
        val fieldRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(wordView)
            addView(copyButton)
            addView(infoButton)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = dp(20)
            setPadding(padding, dp(8), padding, 0)
            addView(fieldRow)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.blacklist_entry_title)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.blacklist_remove_confirm_action) { _, _ ->
                // D-606: a casing-scoped row is removed through its own exact-match API - a folded
                // unblacklist call can never reach it (by design), and must not: removing "Fröhlich"
                // here must not touch a folded "fröhlich" row that may legitimately exist beside it.
                if (word in casingWords) {
                    store.unblacklistCasing(word)
                } else {
                    store.unblacklist(word)
                }
                Toast.makeText(this, getString(R.string.blacklist_removed, word), Toast.LENGTH_SHORT).show()
                refresh()
            }
            // D-473-followup: a real positive button reserves that slot's own layout space - without one at
            // all, the button bar only knows about two buttons and Cancel slides into the now-vacant
            // rightmost slot instead of staying in its usual middle position. Hidden (not omitted) right
            // after the dialog is created instead, so the slot renders empty while Cancel still lands where
            // it always has, one position to its left, matching the Learned Words dialog's own Cancel/Save
            // layout exactly, just with nothing actually in the Save slot.
            .setPositiveButton("", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
                visibility = View.INVISIBLE
                isEnabled = false
            }
        }
        dialog.show()
    }
    
    private fun copyToClipboard(value: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.blacklist_title), value))
        Toast.makeText(this, getString(R.string.copy_to_clipboard_done, value), Toast.LENGTH_SHORT).show()
    }
    
    /**
     * D-488: the per-entry provenance popup - answers "when, how and why is this word on the blacklist"
     * from the entry's own stored origin/timestamp. Copy hands over word + origin + when as text (the
     * intended workflow is pasting it into a diagnosis session), Close dismisses. A pre-D-488 entry
     * (origin UNKNOWN, timestamp 0) honestly says so.
     */
    private fun showBlacklistEntryInfo(word: String) {
        // D-606: casing-scoped rows read their provenance from the exact-match table; a folded lookup
        // would answer null for them (also by design).
        val entry = (if (word in casingWords) store.casingBlacklistEntry(word) else store.blacklistEntry(word))
            ?: return
        val originLabel = when (entry.origin) {
            BlacklistOrigin.GESTURE_G04 -> getString(R.string.blacklist_origin_gesture_g04)
            BlacklistOrigin.ESCALATION -> getString(R.string.blacklist_origin_escalation)
            BlacklistOrigin.W03_FORBID -> getString(R.string.blacklist_origin_w03_forbid)
            BlacklistOrigin.EDITOR_MANUAL -> getString(R.string.blacklist_origin_editor_manual)
            BlacklistOrigin.BACKUP_IMPORT -> getString(R.string.blacklist_origin_backup_import)
            BlacklistOrigin.BUNDLED_SEED -> getString(R.string.blacklist_origin_bundled_seed)
            BlacklistOrigin.CAPS_REJECT -> getString(R.string.blacklist_origin_caps_reject)
            BlacklistOrigin.UNKNOWN -> getString(R.string.blacklist_origin_unknown)
        }
        val addedLabel = if (entry.addedAtMillis > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.addedAtMillis))
        } else {
            NO_TIMESTAMP_PLACEHOLDER
        }
        val infoText = getString(R.string.blacklist_info_origin_label) + ": " + originLabel + "\n" +
            getString(R.string.blacklist_info_added_label) + ": " + addedLabel
        val infoView = TextView(this).apply {
            val padding = dp(20)
            setPadding(padding, dp(8), padding, 0)
            text = infoText
            setTextIsSelectable(true)
        }
        AlertDialog.Builder(this)
            .setTitle(word)
            .setView(infoView)
            .setPositiveButton(R.string.blacklist_info_copy_action) { _, _ -> copyToClipboard("$word\n$infoText") }
            .setNegativeButton(R.string.blacklist_info_close_action, null)
            .show()
    }
    
    /**
     * (Re)opens the SQLite store for [language], closing any previously open one. The store name matches
     * the one the running keyboard uses for that language ([DictionaryLoader]), so edits take effect there.
     * 
     * @param language the language whose blacklist to edit
     */
    private fun openStore(language: Language) {
        if (this::store.isInitialized) {
            store.close()
        }
        this.language = language
        store = SqliteDictionaryStore(this, DictionaryLoader.databaseName(language))
    }
    
    /**
     * The display (endonym) name for a dictionary language in the selector.
     * 
     * @param language the language
     * @return its native name
     */
    private fun languageName(language: Language): String = language.endonym
    
    /**
     * D-388: always alphanumeric, case-insensitive - `wkey` (what [SqliteDictionaryStore.blacklistedWords]
     * returns) is already lower-cased at storage time, so nothing to fold there; the remaining gap is
     * locale-aware ordering (a [Collator] for the currently open [language], so an umlaut/accent sorts at
     * its natural alphabetic position) rather than raw [String] comparison's UTF-8 byte order. No sort
     * picker here - unlike Learned Words, this list stays small and is only ever browsed alphabetically.
     */
    private fun refresh() {
        words.clear()
        casingWords.clear()
        // D-206: hide BUNDLED entries by default (showBundled = false) - a bundled entry (e.g. the
        // archaic-spelling seed, or the cross-language confusables of §107/§113) is rarely of interest and
        // should rarely be removed at all, unlike a USER entry a person deliberately added themselves.
        words.addAll(store.blacklistedWords().filter { showBundled || store.blacklistCategory(it) == BlacklistCategory.USER })
        // D-606: the casing-scoped rejections ride in the same list, under their exact surface - they are
        // all user-created by construction (the D-606 chip is the only writer), so showBundled does not
        // apply to them.
        val casingEntries = store.casingBlacklistedEntries()
        casingEntries.forEach { entry ->
            words.add(entry.word)
            casingWords.add(entry.word)
        }
        val collator = Collator.getInstance(Locale(language.code))
        words.sortWith(compareBy(collator) { it })
        adapter.clear()
        adapter.addAll(words.map { word ->
            if (word in casingWords) {
                // D-606: an exact-surface row - the suffix says what makes it different from the folded
                // entries around it (it only blocks this one spelling).
                "$word  (USER · ${getString(R.string.blacklist_casing_suffix)})"
            } else {
                "$word  (${store.blacklistCategory(word)?.name ?: ""})"
            }
        })
        adapter.notifyDataSetChanged()
        emptyView.visibility = if (words.isEmpty()) TextView.VISIBLE else TextView.GONE
    }
    
    override fun onDestroy() {
        store.close()
        super.onDestroy()
    }
}

/** D-488: shown instead of a formatted date for a pre-D-488 entry (no timestamp was ever recorded). */
private const val NO_TIMESTAMP_PLACEHOLDER = "–"

/** D-488: the provenance button's glyph, matching the copy button's own compact-square idiom. */
const val INFO_GLYPH = "ⓘ"
