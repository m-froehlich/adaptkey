// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.format.DateFormat
import android.text.style.ForegroundColorSpan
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.LearnedWordEntry
import de.froehlichmedia.adaptkey.dictionary.LearnedWordsTsv
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.StockRelation
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import java.text.Collator
import java.util.Date
import java.util.Locale

/**
 * D-177: lists the words the keyboard has learned purely from the user's own typing (never the bundled
 * dictionary asset - see [SqliteDictionaryStore]'s own KDoc for the split), so any of them can be removed
 * directly - including one that could never be reached via the ordinary G-04 drag-to-trash gesture at all,
 * because it happens to match the current input and S-02 then never shows it as its own suggestion.
 * 
 * Removing an entry here runs the exact same action as G-04's own learned-word branch
 * ([de.froehlichmedia.adaptkey.AdaptKeyService.onBlacklistWord]): forget it outright, then mark it
 * provisionally pending rather than blacklisting it immediately - see [SqliteDictionaryStore.markPendingBlacklist]'s
 * own KDoc for why. Structurally mirrors [BlacklistActivity] (language spinner, list, tap-to-remove with
 * confirmation); backed directly by SQLite, so - like the other Android-facing store layers - it is covered
 * by instrumented rather than unit tests.
 * 
 * D-292: tapping an entry now also lets its own casing be corrected in place ([SqliteDictionaryStore.
 * recaseLearnedWord]) - deliberately restricted to a casing-only edit (Save stays disabled unless the edited
 * text is case-insensitively identical to the original), so this can never be used to sneak an entirely
 * different word into the learned lexicon under someone else's frequency/history; a genuinely different word
 * still has to be typed and learned normally.
 * 
 * D-404: the list itself is consolidated - only entries with no base-form link ([LearnedWordEntry.lemma] ==
 * null) are shown as their own row, so an inflected form the keyboard already linked to a base (e.g.
 * "Hundes" once "Hund" is also known) no longer clutters the list on its own. An entry whose category is
 * still undetermined ("unbekannt") is marked with a trailing asterisk. The same tap-to-edit dialog now also
 * offers a category multi-select and a "Grundform" dropdown, so a power user can review or correct either.
 *
 * D-691: an entry whose word is also in this language's stock dictionary carries a coloured mark ([stockMark]), whatever its
 * categories or capitalisation: "=" for the same entry, "!" for other categories (D-639), "→ Weg" for another capitalisation.
 * The edit dialog explains the mark in the same colour and marks every category that differs from the stock entry. "In stock
 * first" sorts these entries to the top. Every Save in this editor stamps the row's `user_edited` provenance flag (D-639), which
 * exempts it from the automatic stock purge while its categories differ from the stock entry; the dialog's Forget button still removes it.
 */
class LearnedWordsActivity : SettingsScreenActivity() {
    
    private lateinit var store: SqliteDictionaryStore
    private var language: Language = Language.ENGLISH
    // D-280: the selectable languages - English (always bundled) plus whatever is currently installed -
    // resolved once in onCreate() rather than DictionaryLoader's own fixed constant, since which languages
    // exist is now a runtime, per-device fact rather than a fixed 3-entry list.
    private lateinit var languages: List<Language>
    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var adapter: ArrayAdapter<CharSequence>
    // D-404: every learned word, unfiltered - the "Grundform" dropdown's own candidate list needs every
    // entry, not just the base-level ones [words] itself is filtered down to for display.
    private val allWords = ArrayList<LearnedWordEntry>()
    // D-404: only entries with no base-form link ([LearnedWordEntry.lemma] == null) - see this class's own
    // KDoc.
    private val words = ArrayList<LearnedWordEntry>()
    // D-388: how the list is currently ordered - see the sort spinner in onCreate(). Alphabetical by
    // default (browsing/searching for a specific word, this screen's primary use, per the user's own
    // framing - frequency was explicitly ruled out as a user-facing criterion for this list).
    private var sortMode = SortMode.ALPHA
    
    // D-691: a check box's own colours, to take a mark back.
    private val defaultCheckBoxColors: ColorStateList by lazy { CheckBox(this).textColors }
    private val defaultCheckBoxTint: ColorStateList? by lazy { CheckBox(this).buttonTintList }
    
    private enum class SortMode { RECENT, ALPHA, STOCK_FIRST }
    
    // D-641 M3: the stock-TSV export rides the backup screen's own SAF save flow (CreateDocument),
    // scoped to the currently selected language's entries at the moment the picker was launched.
    private val createTsvDocument =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
            if (uri != null) {
                exportTsv(uri)
            }
        }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_learned_words)
        title = getString(R.string.learned_words_title)
        
        // D-188: same edge-to-edge inset fix as CalibrationActivity's own K-01 fix (§13) - see
        // BlacklistActivity's identical block for the full reasoning.
        val root = findViewById<View>(R.id.learned_words_root)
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
        // the first entry (English) - falls back to the first available language on the vanishingly rare
        // chance the persisted active language's own pack was removed without AdaptKeyService having run
        // since (it would otherwise already have self-corrected ActiveLanguageStore back to English itself,
        // see installStores()'s own KDoc).
        val initialLanguage = ActiveLanguageStore.load(this).takeIf { it in languages } ?: languages.first()
        openStore(initialLanguage)
        listView = findViewById(R.id.learned_words_list)
        emptyView = findViewById(R.id.learned_words_empty)
        
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList<CharSequence>())
        listView.adapter = adapter
        
        val languageSpinner = findViewById<Spinner>(R.id.learned_words_language_spinner)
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
        
        // D-388: short, user-facing labels only - "Recent" (last touched, newest first) and "A-Z"
        // (alphabetical, case-insensitive/locale-folded via Collator in refresh()). Frequency is
        // deliberately not offered here - see this class's own KDoc update / the design discussion this
        // came out of.
        val sortSpinner = findViewById<Spinner>(R.id.learned_words_sort_spinner)
        sortSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf(
                getString(R.string.learned_words_sort_recent),
                getString(R.string.learned_words_sort_alpha),
                getString(R.string.learned_words_sort_stock)
            )
        )
        sortSpinner.setSelection(SortMode.entries.indexOf(sortMode))
        sortSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = SortMode.entries[position]
                if (selected != sortMode) {
                    sortMode = selected
                    refresh()
                }
            }
            
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        
        // D-641 M3: the stock-TSV export over this language's learned entries (the §2a call: every
        // entry, lemma empty where none) - the launch snapshots the CURRENT list, the write happens
        // off the main thread exactly like the backup screen's own export.
        findViewById<Button>(R.id.learned_words_export_button).setOnClickListener {
            createTsvDocument.launch("adaptkey_learned_${language.code}.tsv")
        }
        
        findViewById<View>(R.id.learned_words_donation_button).setOnClickListener { askForWords() }
        
        listView.setOnItemClickListener { _, _, position, _ -> showEntryDialog(words[position]) }
        
        refresh()
    }
    
    /**
     * D-641 M3: writes the stock-dictionary TSV ([LearnedWordsTsv.build] over a snapshot of
     * [allWords]) to the user-picked location, then reports the count - the BackupActivity export
     * flow's own off-main-thread shape, the store queries staying on this side of the picker.
     */
    private fun exportTsv(uri: Uri) {
        val snapshot = allWords.toList()
        Thread {
            val result = runCatching {
                val tsv = LearnedWordsTsv.build(snapshot)
                contentResolver.openOutputStream(uri).use { output ->
                    requireNotNull(output) { "cannot open $uri" }
                    output.write(tsv.toByteArray(Charsets.UTF_8))
                }
                snapshot.size
            }
            runOnUiThread {
                result.onSuccess { count ->
                    Toast.makeText(
                        this,
                        getString(R.string.learned_words_export_done, count),
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure {
                    Toast.makeText(this, R.string.learned_words_export_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }
    
    /**
     * D-292/D-294: the per-entry dialog. [AlertDialog.Builder]'s own two built-in buttons were originally
     * Forget (positive) / Cancel (negative), matching the original single-purpose confirm dialog exactly;
     * Copy and Save moved into the custom view instead, as two compact buttons directly beside the
     * (weighted, so it fills the remaining width) casing field - Save still needs to visibly grey out when
     * disabled, which a real [Button] already does automatically, unlike a hand-rolled icon-only touch
     * target. D-430: Save and Forget's own button *roles* (not their text/behaviour) were later swapped -
     * see the dialog's own `setPositiveButton`/`setNeutralButton` calls below for the current arrangement.
     * 
     * D-293: the field itself opts out of [de.froehlichmedia.adaptkey.AdaptKeyService]'s own suggestion/
     * learning pipeline entirely via `TYPE_TEXT_FLAG_NO_SUGGESTIONS` - editing a word's casing here must
     * never itself feed back into the dictionary or show a suggestion bar.
     * 
     * D-404: also offers a category multi-select ([CATEGORY_CHOICES], one [CheckBox] per tag) and a
     * "Grundform" [Spinner] (every other learned word, plus [R.string.learned_words_lemma_unknown] for "no
     * link") - a power-user-only correction surface for whatever the capitalisation heuristic / conservative
     * lookup-linker got wrong or missed. Both save unconditionally on Save (independent of the casing-only
     * gate below, which only concerns the text field itself).
     * 
     * D-692: ticking categories adapts the first letter's case ([LearnedWordCasing.adapt]), and a button beside the field switches it.
     * 
     * @param entry the learned-word entry tapped
     */
    private fun showEntryDialog(entry: LearnedWordEntry) {
        val editText = EditText(this).apply {
            setText(entry.word)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        // D-294/D-296: plain emoji glyphs rather than new vector-drawable icon assets - this app has none
        // yet, and an emoji needs no per-locale string resource of its own; the localised action name still
        // carries the accessible label via contentDescription. Square (width == height), not the ordinary
        // wide/padded Button look - borderlessButtonStyle drops the raised Material chrome that would
        // otherwise look wrong squeezed this small, and the explicit square LayoutParams (not WRAP_CONTENT)
        // is what actually guarantees the square shape regardless of the glyph's own measured width.
        val copyButton = squareIconButton(COPY_GLYPH, getString(R.string.copy_to_clipboard_action)).apply {
            setOnClickListener { copyToClipboard(editText.text.toString()) }
        }
        // D-692: the first letter follows the ticked categories until the user has chosen a spelling, by typing or by this button.
        var spellingChosen = false
        var adapting = false
        fun showSpelling(word: String) {
            if (word != editText.text.toString()) {
                adapting = true
                editText.setText(word)
                editText.setSelection(word.length)
                adapting = false
            }
        }
        val caseButton = squareIconButton(CASE_GLYPH, getString(R.string.learned_words_toggle_case_action)).apply {
            // A letter pair is wider than an emoji and must not be put in capitals by the button style.
            isAllCaps = false
            setOnClickListener {
                spellingChosen = true
                showSpelling(LearnedWordCasing.toggle(editText.text.toString(), language))
            }
        }
        // D-404-followup: Save used to live here too, right next to the text field - moved down into the
        // dialog's own button row (see setPositiveButton below, D-430) after the user kept mis-tapping
        // Forget while reaching for it up here.
        val fieldRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(editText)
            addView(caseButton)
            addView(copyButton)
        }
        // D-404-followup: frequency and last-used date, so a power user can tell an entry's real standing
        // (and how stale it is relative to C-24's own expiry window) without leaving this dialog.
        val infoLine = TextView(this).apply {
            text = getString(R.string.learned_words_frequency_label, entry.frequency) + "  ·  " +
                getString(R.string.learned_words_last_used_label, DateFormat.getDateFormat(this@LearnedWordsActivity).format(Date(entry.lastTouched)))
            setPadding(0, dp(8), 0, 0)
        }
        val hint = TextView(this).apply {
            text = getString(R.string.learned_words_edit_hint)
            setPadding(0, dp(4), 0, 0)
        }
        // D-639/D-691: says that and how the word is in stock, in the colour of its mark in the list. For a word in stock the
        // Forget button below is clean (no pending mark, D-488).
        val relation = stockRelation(entry)
        val stockPos = store.bundledPartsOfSpeechOf(entry.word)
        val stockNote = stockNoteText(entry, relation)?.let { note ->
            TextView(this).apply {
                text = note
                setTextColor(stockColor(relation))
                setPadding(0, dp(8), 0, 0)
            }
        }
        val categoryLabel = TextView(this).apply {
            text = getString(R.string.learned_words_category_label)
            setPadding(0, dp(12), 0, 0)
        }
        val categoryCheckboxes = CATEGORY_CHOICES.associateWith { pos ->
            CheckBox(this).apply {
                text = getString(categoryLabelRes(pos))
                isChecked = pos in entry.partsOfSpeech
                stockPos?.let { markDifference(this, pos, it) }
            }
        }
        categoryCheckboxes.forEach { (pos, box) ->
            box.setOnCheckedChangeListener { _, _ ->
                stockPos?.let { markDifference(box, pos, it) }
                if (!spellingChosen) {
                    val ticked = categoryCheckboxes.filterValues { it.isChecked }.keys
                    showSpelling(LearnedWordCasing.adapt(editText.text.toString(), ticked, language))
                }
            }
        }
        val categoryRows = categoryCheckboxes.values.chunked(CATEGORY_ROW_SIZE).map { rowBoxes ->
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                rowBoxes.forEach { addView(it) }
            }
        }
        val lemmaLabel = TextView(this).apply {
            text = getString(R.string.learned_words_lemma_label)
            setPadding(0, dp(12), 0, 0)
        }
        // D-404: every other learned word (base or not - a mis-linked child can itself be relinked), sorted,
        // with "unbekannt"/"unknown" prepended as the "no link" option at index 0.
        val lemmaChoices = listOf(getString(R.string.learned_words_lemma_unknown)) +
            allWords.filter { it.word != entry.word }.map { it.word }.sorted()
        val lemmaSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@LearnedWordsActivity, android.R.layout.simple_spinner_dropdown_item, lemmaChoices)
            setSelection(entry.lemma?.let { lemmaChoices.indexOf(it) }.takeIf { it != null && it >= 0 } ?: 0)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = dp(20)
            setPadding(padding, dp(8), padding, 0)
            addView(fieldRow)
            addView(infoLine)
            addView(hint)
            stockNote?.let { addView(it) }
            addView(categoryLabel)
            categoryRows.forEach { addView(it) }
            addView(lemmaLabel)
            addView(lemmaSpinner)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(entry.word)
            .setView(container)
            // D-430: Save and Forget's own button roles swapped, per explicit request - Save is now the
            // dialog's positive button (still needs to visibly grey out when disabled, which a real
            // [Button] already does automatically), Forget the neutral one; Cancel (negative) is untouched.
            .setPositiveButton(R.string.learned_words_save_action) { _, _ ->
                store.recaseLearnedWord(entry.word, editText.text.toString())
                store.recaseSpellings(entry.word, editText.text.toString())
                val selectedCategories = categoryCheckboxes.filterValues { it.isChecked }.keys
                store.setLearnedCategories(entry.word, selectedCategories)
                val lemmaSelection = lemmaSpinner.selectedItemPosition
                store.setLearnedLemma(entry.word, if (lemmaSelection <= 0) null else lemmaChoices[lemmaSelection])
                // D-639: an explicit Save is exactly the "user deliberately corrected this entry" moment
                // the stock purge's exemption keys on - stamp it after the writes above (recase runs a
                // full-row REPLACE that would carry an old flag anyway, but a first-time Save needs this
                // to set it at all).
                store.markLearnedUserEdited(entry.word)
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.learned_words_remove_confirm_action) { _, _ ->
                // D-177 (behaviour kept for genuinely self-taught words): mirrors AdaptKeyService
                // .onBlacklistWord()'s own learned-word branch - forget the word outright and mark it
                // provisionally pending, so a genuine recurrence within the window escalates.
                //
                // D-488: the mark is now ONLY set for a word with no bundled entry in ANY casing
                // (bundledCasingOf resolves case-insensitively). The comment this replaces claimed
                // "learnedWords() itself never returns a bundled one" so no bundled check was needed -
                // wrong: the list DOES contain learned casing VARIANTS of bundled words (W-04's whole
                // purpose), and for those the old unconditional mark produced the verified silent
                // escalation - the word, typed again normally within the window, landed permanently on
                // the blacklist with no UI ever shown (the reported "völlig normales Wort, unklar wann/
                // wie/warum"). For a bundled word the escalation is semantically wrong anyway: the
                // "recurrence" is just the bundled dictionary (or a legitimate W-04 variant) doing its
                // job, and plain forget() fully satisfies what the user asked for here.
                val isBundledInAnyCasing = store.bundledCasingOf(entry.word) != null
                store.forget(entry.word)
                if (isBundledInAnyCasing) {
                    Toast.makeText(this, getString(R.string.learned_words_removed, entry.word), Toast.LENGTH_SHORT).show()
                } else {
                    store.markPendingBlacklist(entry.word, System.currentTimeMillis())
                    // D-488: honest about what the mark means - the whole confusion class this round
                    // exists to close. A bundled-casing word gets the plain message above instead (its
                    // forget sets nothing that could ever ask later).
                    Toast.makeText(this, getString(R.string.learned_words_removed_pending, entry.word), Toast.LENGTH_SHORT).show()
                }
                refresh()
            }
            .create()
        fun updateSaveEnabled() {
            // D-292: case-insensitively identical to the original only - the whole point is that this can
            // fix casing alone, never sneak an entirely different word in under this entry's own
            // frequency/history. Does not gate the category/Grundform fields below - those are independent
            // corrections, not a casing edit.
            // D-404-followup/D-430: the positive button only exists once the dialog is actually showing
            // (getButton() returns null before then) - the null-safe call is a no-op until
            // setOnShowListener's own call below runs, which is also why that call exists at all (to set
            // the correct initial state).
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled =
                editText.text.toString().equals(entry.word, ignoreCase = true)
        }
        dialog.setOnShowListener { updateSaveEnabled() }
        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!adapting) {
                    spellingChosen = true
                }
                updateSaveEnabled()
            }
        })
        dialog.show()
    }
    
    /**
     * D-404: the localised label for [pos] in the category multi-select.
     * 
     * @param pos the tag to label
     * @return its string resource id
     */
    private fun categoryLabelRes(pos: PartOfSpeech): Int = when (pos) {
        PartOfSpeech.NOUN -> R.string.learned_words_category_noun
        PartOfSpeech.VERB -> R.string.learned_words_category_verb
        PartOfSpeech.ADJECTIVE -> R.string.learned_words_category_adjective
        PartOfSpeech.PREPOSITION -> R.string.learned_words_category_preposition
        PartOfSpeech.PROPER_NOUN -> R.string.learned_words_category_proper_noun
        PartOfSpeech.OTHER -> R.string.learned_words_category_other
    }
    
    private fun copyToClipboard(value: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.learned_words_title), value))
        Toast.makeText(this, getString(R.string.copy_to_clipboard_done, value), Toast.LENGTH_SHORT).show()
    }
    
    // D-296: dp()/squareIconButton() moved into DialogUiHelpers.kt once BlacklistActivity's own per-entry
    // dialog needed the identical word+copy-button layout shape (D-473-followup).
    
    /**
     * (Re)opens the SQLite store for [language], closing any previously open one. The store name matches
     * the one the running keyboard uses for that language ([DictionaryLoader]), so edits take effect there.
     * 
     * @param language the language whose learned words to edit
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
     * D-388: re-reads and re-sorts the list per [sortMode] - "Recent" (newest [LearnedWordEntry.lastTouched]
     * first) or "A-Z" (a [Collator] for the currently open [language], not raw [String] comparison, so
     * umlauts/accents sort at their natural alphabetic position rather than by raw UTF-8 byte value).
     * Frequency is deliberately not shown - it is internal bookkeeping (the promotion/reinforcement count),
     * not something a normal user reviewing this list needs to see.
     * 
     * D-404: [words] (what is actually shown) is filtered down to entries with no base-form link - see this
     * class's own KDoc; [allWords] keeps every entry, for the "Grundform" dropdown's own candidate list. An
     * entry with a still-undetermined category ("unbekannt") is shown with a trailing asterisk.
     */
    private fun refresh() {
        allWords.clear()
        allWords.addAll(store.learnedWordsWithTimestamp())
        words.clear()
        words.addAll(allWords.filter { it.lemma == null })
        val collator = Collator.getInstance(Locale(language.code))
        when (sortMode) {
            SortMode.RECENT -> words.sortByDescending { it.lastTouched }
            SortMode.ALPHA -> words.sortWith(compareBy(collator) { it.word })
            SortMode.STOCK_FIRST -> {
                val relations = words.associate { it.word to stockRelation(it) }
                words.sortWith(compareBy<LearnedWordEntry> { relations.getValue(it.word) }.thenBy(collator) { it.word })
            }
        }
        adapter.clear()
        adapter.addAll(words.map { displayText(it) })
        adapter.notifyDataSetChanged()
        emptyView.visibility = if (words.isEmpty()) TextView.VISIBLE else TextView.GONE
        val shared = WordDonation.shared(this, language)
        val asks = !WordDonation.isDeclined(this) && store.hasWordForms() && WordDonation.isWorthAsking(donationCandidates(shared))
        findViewById<View>(R.id.learned_words_donation_button).visibility = if (asks) View.VISIBLE else View.GONE
    }
    
    private fun donationCandidates(shared: Set<String>): List<WordDonation.Candidate> =
        WordDonation.candidates(words.filter { stockRelation(it) == StockRelation.NOT_IN_STOCK }, shared, language)
    
    /** D-693: explains what sharing words means; the words are chosen in the next step. */
    private fun askForWords() {
        val candidates = donationCandidates(WordDonation.shared(this, language))
        AlertDialog.Builder(this)
            .setTitle(R.string.d693_title)
            .setMessage(getString(R.string.d693_message, candidates.size))
            .setPositiveButton(R.string.d693_choose) { _, _ -> chooseWords(candidates) }
            .setNegativeButton(R.string.k01_offer_later, null)
            .setNeutralButton(R.string.d693_never) { _, _ ->
                WordDonation.decline(this)
                refresh()
            }
            .show()
    }
    
    private fun chooseWords(candidates: List<WordDonation.Candidate>) {
        val ticked = BooleanArray(candidates.size) { candidates[it].ticked }
        fun title() = getString(R.string.d693_public, ticked.count { it })
        lateinit var dialog: AlertDialog
        fun update() {
            dialog.setTitle(title())
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = ticked.any { it }
        }
        dialog = AlertDialog.Builder(this)
            .setTitle(title())
            .setMultiChoiceItems(candidates.map { it.entry.word }.toTypedArray(), ticked) { _, which, isChecked ->
                ticked[which] = isChecked
                update()
            }
            .setPositiveButton(GITHUB_GLYPH) { _, _ -> shareWords(candidates.filterIndexed { i, _ -> ticked[i] }.map { it.entry }) }
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.d693_untick, null)
            .show()
        update()
        // Set afterwards, because a button given to the builder closes the dialog.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            ticked.indices.forEach {
                ticked[it] = false
                dialog.listView.setItemChecked(it, false)
            }
            update()
        }
    }
    
    private fun shareWords(selection: List<LearnedWordEntry>) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val entries = WordDonation.fitting(selection)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.d693_title), WordDonation.text(entries)))
        val app = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        val bundled = language in DictionaryLoader.BUNDLED_LANGUAGES
        val dictionary = if (bundled) DictionaryLoader.BUNDLED_DICTIONARY_VERSION else InstalledLanguagesStore.installedVersion(this, language)
        val version = "AdaptKey $app, ${language.code} $dictionary"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, WordDonation.formAddress(language, version)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.d280_no_browser, Toast.LENGTH_LONG).show()
            return
        }
        // The mark stays until this screen is opened again, for the case that something goes wrong in the browser.
        WordDonation.addShared(this, language, entries)
        Toast.makeText(this, getString(R.string.d693_copied, entries.size), Toast.LENGTH_LONG).show()
    }
    
    /**
     * The list text of [entry]: the word, the D-404 asterisk when its categories are still undetermined ("unbekannt"), and the
     * D-691 mark when the word is in stock.
     *
     * @param entry the learned word
     *
     * @return the text, the mark in its own colour
     */
    private fun displayText(entry: LearnedWordEntry): CharSequence {
        val text = if (entry.partsOfSpeech.isEmpty()) entry.word + " *" else entry.word
        val relation = stockRelation(entry)
        val mark = stockMark(entry, relation) ?: return text
        return SpannableString("$text  $mark").apply {
            setSpan(ForegroundColorSpan(stockColor(relation)), text.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
    
    private fun stockRelation(entry: LearnedWordEntry): StockRelation {
        val stockPos = store.bundledPartsOfSpeechOf(entry.word).orEmpty()
        return StockRelation.of(entry.word, entry.partsOfSpeech, store.bundledCasingOf(entry.word), stockPos)
    }
    
    /**
     * D-691: the mark behind a word that is in stock.
     *
     * @param entry the learned word
     * @param relation its relation to the stock dictionary
     *
     * @return the mark, or null for a word that is not in stock
     */
    private fun stockMark(entry: LearnedWordEntry, relation: StockRelation): String? = when (relation) {
        StockRelation.SAME -> "="
        StockRelation.OTHER_CATEGORIES -> "!"
        StockRelation.OTHER_SPELLING -> "→ " + store.bundledCasingOf(entry.word)
        StockRelation.NOT_IN_STOCK -> null
    }
    
    private fun stockColor(relation: StockRelation): Int {
        val color = if (relation == StockRelation.SAME) R.color.learned_word_stock_same else R.color.learned_word_stock_differs
        return ContextCompat.getColor(this, color)
    }
    
    /**
     * D-691: the edit dialog's explanation of the stock mark.
     *
     * @param entry the learned word
     * @param relation its relation to the stock dictionary
     *
     * @return the explanation, or null for a word that is not in stock
     */
    private fun stockNoteText(entry: LearnedWordEntry, relation: StockRelation): String? {
        val stockPos = store.bundledPartsOfSpeechOf(entry.word).orEmpty()
        val categories = if (stockPos.isEmpty()) {
            getString(R.string.learned_words_lemma_unknown)
        } else {
            stockPos.joinToString { getString(categoryLabelRes(it)) }
        }
        return when (relation) {
            StockRelation.SAME -> getString(R.string.learned_words_stock_same_note)
            StockRelation.OTHER_CATEGORIES -> getString(R.string.learned_words_stock_note, categories)
            StockRelation.OTHER_SPELLING -> getString(R.string.learned_words_stock_spelling_note, store.bundledCasingOf(entry.word), categories)
            StockRelation.NOT_IN_STOCK -> null
        }
    }
    
    /**
     * D-691: marks a category whose tick differs from the stock entry, by colour and by a "≠" for those who cannot tell the
     * colours apart.
     *
     * @param box the category's check box
     * @param pos the category
     * @param stockPos the stock entry's categories
     */
    private fun markDifference(box: CheckBox, pos: PartOfSpeech, stockPos: Set<PartOfSpeech>) {
        val differs = box.isChecked != (pos in stockPos)
        val label = getString(categoryLabelRes(pos))
        val color = if (differs) stockColor(StockRelation.OTHER_CATEGORIES) else null
        box.text = if (differs) "$label ≠" else label
        box.setTextColor(color?.let { ColorStateList.valueOf(it) } ?: defaultCheckBoxColors)
        box.buttonTintList = color?.let { ColorStateList.valueOf(it) } ?: defaultCheckBoxTint
    }
    
    override fun onDestroy() {
        store.close()
        super.onDestroy()
    }
    
    private companion object {
        // D-404: every category offered in the edit dialog's multi-select, in a fixed, stable order.
        private val CATEGORY_CHOICES = listOf(
            PartOfSpeech.NOUN,
            PartOfSpeech.VERB,
            PartOfSpeech.ADJECTIVE,
            PartOfSpeech.PREPOSITION,
            PartOfSpeech.PROPER_NOUN,
            PartOfSpeech.OTHER
        )
        
        // D-692: the label of the button that switches the first letter's case.
        private const val CASE_GLYPH = "Aa"
        
        // D-693: short on purpose - with a longer label the dialog stacks its three buttons and cuts them off.
        private const val GITHUB_GLYPH = "GitHub →"
        
        // D-404: how many category checkboxes share one row in the multi-select.
        private const val CATEGORY_ROW_SIZE = 3
    }
}
