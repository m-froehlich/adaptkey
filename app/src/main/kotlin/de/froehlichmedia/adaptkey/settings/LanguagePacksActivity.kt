// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.backup.BackupExporter
import de.froehlichmedia.adaptkey.backup.BackupJsonCodec
import de.froehlichmedia.adaptkey.backup.LanguageSection
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.dictionary.LanguagePackImport
import de.froehlichmedia.adaptkey.dictionary.LanguagePackInstaller
import de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage
import de.froehlichmedia.adaptkey.download.DownloadFileSupport
import de.froehlichmedia.adaptkey.download.bridge.BridgeDownload
import de.froehlichmedia.adaptkey.download.copyWithSha256
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import java.io.File
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * D-280: install/remove screen for the languages beyond English (always bundled) - reachable from Settings
 * at any time, and also opened directly as a step of the setup wizard.
 * 
 * Mirrors [Tier3ModelActivity]'s own browser-download + SAF-import flow exactly (the app has no internet
 * permission, so the network step is delegated to the browser: "download" opens the pack's URL, "import"
 * then locates the downloaded file and unzips it via [LanguagePackInstaller]), just for a list of languages
 * ([LanguagePackCatalog]) instead of a single model file. A successful install/removal writes
 * [InstalledLanguagesStore], whose own listener in `AdaptKeyService` reloads the dictionary stores
 * immediately - no manual keyboard restart needed. Android-view glue, covered by instrumented rather than
 * unit tests, like every other settings screen here.
 * 
 * D-413: "import" opens a plain `ACTION_OPEN_DOCUMENT` single-file picker again - reverting D-386's
 * folder-grant automation, which turned out to be unusable on a real device (Samsung One UI, a recent
 * Android version refuses to grant the Downloads folder itself via `ACTION_OPEN_DOCUMENT_TREE` at all:
 * "Dieser Ordner kann nicht verwendet werden..."). The user picks the exact archive again, every time, the
 * way the app worked before D-386; [DownloadFileSupport.deleteIfRecentlyCreated] still cleans up the picked
 * file afterward when it is no older than [DownloadFileSupport.DELETE_MAX_AGE_MILLIS], and the D-386-followup
 * staleness/language checks in [LanguagePackInstaller] remain in place as a safety net.
 *
 * D-640: the picker launches WITHOUT the former Downloads navigation hint (`EXTRA_INITIAL_URI`) - on the
 * device, a hint-driven Downloads entry showed the list alphabetically (the folder's own remembered
 * "newest first" sort does not apply on that entry), burying the just-downloaded archive. Without any
 * hint the picker starts on its own "Recent" root - newest first by construction, the fresh file on top -
 * and Downloads stays reachable through the picker's own side menu. See [startImport].
 */
class LanguagePacksActivity : SettingsScreenActivity() {
    
    private lateinit var scrollRoot: ScrollView
    private lateinit var container: LinearLayout
    private var pendingImportEntry: LanguagePackCatalog.Entry? = null
    private var busy = false
    private var bridgeName: String? = null
    private val bridgeObserver = { onBridgeChanged() }
    
    /** The state of the bridge the rows were built for, and the views in them that show the progress. */
    private var shownState: Pair<BridgeDownload.Job?, BridgeDownload.Phase?> = null to null
    private var progressView: TextView? = null
    private var progressBar: ProgressBar? = null
    
    /**
     * D-385-followup: the language named by [EXTRA_HIGHLIGHT_LANGUAGE_CODE] on the launching [Intent], if
     * any - the setup wizard's language step passes its top device-locale suggestion here so this
     * screen can jump straight to that one row instead of opening on the full alphabetical list. An
     * unresolvable/absent code (a plain "open the language list" launch, e.g. from Settings) leaves this
     * null and the screen behaves exactly as it always has.
     */
    private var highlightLanguage: Language? = null
    
    /** The one row [buildRow] built for [highlightLanguage], captured so [onCreate] can scroll to it. */
    private var highlightedRow: View? = null
    
    private val openDocument = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val entry = pendingImportEntry
        if (result.resultCode == RESULT_OK && uri != null && entry != null) {
            setBusy(true)
            Thread { importPack(uri, entry) }.start()
        }
    }
    
    private var pendingBackupLanguage: Language? = null
    
    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val language = pendingBackupLanguage
        pendingBackupLanguage = null
        if (uri != null && language != null) {
            backUp(language, uri)
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_language_packs)
        title = getString(R.string.d280_title)
        
        // D-188: same edge-to-edge inset fix as BlacklistActivity's own K-01-derived fix (§13).
        scrollRoot = findViewById(R.id.language_packs_root)
        val basePadding = scrollRoot.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(scrollRoot) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            v.setPadding(
                v.paddingLeft,
                basePadding,
                v.paddingRight,
                basePadding + maxOf(navBars.bottom, gestures.bottom)
            )
            insets
        }
        
        highlightLanguage = intent.getStringExtra(EXTRA_HIGHLIGHT_LANGUAGE_CODE)?.let { Language.fromCode(it) }
        // D-663: restore the language the Import button was tapped for across the recreation that a
        // process death (or the system tearing this activity down, e.g. "Don't keep activities") inflicts
        // while the SAF picker sits in the foreground. The old code lost it: the recreated instance's
        // picker callback fired with pendingImportEntry == null and the RESULT_OK guard silently dropped
        // the freshly-picked archive - the reported "picker closes without anything happening" (GitHub
        // issue #40, Motorola E14's aggressive cached-process killing made it reproducible there). The
        // restore is guaranteed to precede the callback: the framework delivers an activity result only
        // between onStart and onResume, and the lifecycle-aware registration defers anything that arrives
        // earlier into the next ON_START - both strictly after this onCreate body has run.
        pendingImportEntry = savedInstanceState?.getString(STATE_PENDING_IMPORT_LANGUAGE)
            ?.let { Language.fromCode(it) }
            ?.let { LanguagePackCatalog.entryFor(it) }
        pendingBackupLanguage = savedInstanceState?.getString(STATE_PENDING_BACKUP_LANGUAGE)?.let { Language.fromCode(it) }
        container = findViewById(R.id.language_packs_container)
        rebuild()
        // D-385-followup: scroll straight to the suggested row once it has been laid out - only on this
        // initial build, never on a later rebuild() triggered by an in-progress install (setBusy), which
        // would otherwise yank the scroll position out from under the user mid-interaction.
        // Read only when it runs, as onResume may build the rows once more for a bridge.
        // D-679: far enough to show the whole row, however much stands above the list.
        scrollRoot.post {
            highlightedRow?.let {
                val visibleHeight = scrollRoot.height - scrollRoot.paddingTop - scrollRoot.paddingBottom
                scrollRoot.smoothScrollTo(0, maxOf(it.top, container.top + it.bottom - visibleHeight))
            }
        }
    }
    
    /**
     * D-454: English (always built-in, never in [LanguagePackCatalog.ENTRIES]) is folded into the same
     * sorted list as every downloadable pack rather than described separately above it - see
     * [buildBuiltInRow].
     *
     * D-710: the languages available for typing right now (English, or an installed pack) stand below a heading
     * of their own, those with an update first, all others below a second one. Within that the order is
     * alphabetical by [Language.endonym] via a locale-independent [Collator] (this list mixes many
     * languages/scripts at once, so no single language's own collation rules would be more "correct" here than
     * any other's).
     */
    private fun rebuild() {
        container.removeAllViews()
        progressView = null
        progressBar = null
        val installed = InstalledLanguagesStore.load(this)
        val entries = (LanguagePackCatalog.ENTRIES.map { it.language to it } + (Language.ENGLISH to null))
            .sortedWith(
                compareByDescending<Pair<Language, LanguagePackCatalog.Entry?>> { (language, entry) ->
                    entry != null && language in installed && isBehind(entry)
                }.thenBy(Collator.getInstance()) { (language, _) -> language.endonym }
            )
        val (present, others) = entries.partition { (language, entry) -> entry == null || language in installed }
        addSection(R.string.d710_installed, present, true)
        addSection(R.string.d710_available, others, false)
    }
    
    private fun addSection(title: Int, entries: List<Pair<Language, LanguagePackCatalog.Entry?>>, installed: Boolean) {
        if (entries.isEmpty()) {
            return
        }
        container.addView(TextView(this).apply {
            setText(title)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(MaterialColors.getColor(container, com.google.android.material.R.attr.colorOnSurfaceVariant))
            setPadding(0, dp(24), 0, 0)
            ViewCompat.setAccessibilityHeading(this, true)
        })
        for ((language, entry) in entries) {
            container.addView(if (entry == null) buildBuiltInRow(language) else buildRow(entry, installed))
        }
    }
    
    /** D-679: whether the download would bring something newer than the installed pack. */
    private fun isBehind(entry: LanguagePackCatalog.Entry): Boolean =
        InstalledLanguagesStore.installedVersion(this, entry.language) < entry.version ||
            InstalledLanguagesStore.installedDataLevel(this, entry.language) < entry.dataLevel
    
    /**
     * D-598: the UI locale the row labels localize into - the app's own resolved locale (this app is
     * per-app-language across 32 maintained locales), not necessarily the device default.
     */
    private fun displayLocale(): Locale =
        resources.configuration.locales.get(0) ?: Locale.getDefault()
    
    /**
     * D-454: the built-in English row - the same heading and status line as [buildRow], with the bundled
     * dictionary's ledger quality ([LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY]). The version is
     * `de.froehlichmedia.adaptkey.dictionary.DictionaryLoader.BUNDLED_DICTIONARY_VERSION`; it is NOT an update
     * offer - English ships inside the APK and its content version moves with app releases only.
     * There is nothing to do for it, so it has neither a button nor a menu (D-701, D-710).
     */
    private fun buildBuiltInRow(language: Language): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(48)
        layoutParams = rowParams()
        addView(buildHeading(language))
        val availability = LanguagePackRowLabels.availabilityText(DictionaryLoader.BUNDLED_DICTIONARY_VERSION, LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY)
        addView(buildStatusLine("${getString(R.string.d280_builtin)} · $availability", 0, LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING.isNotEmpty()))
    }
    
    private fun rowParams() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(8)
    }
    
    private fun buildHeading(language: Language) = TextView(this).apply {
        text = "${flagFor(language)} ${LanguagePackRowLabels.headingText(language, displayLocale())}"
        setTypeface(typeface, Typeface.BOLD)
    }
    
    /**
     * The status line of a row, a single one since D-710.
     *
     * @param status the text
     * @param updateLength how many characters at its start tell of an update and are blue like the button for it
     * @param base D-600: whether to append the dezent base-quality label, because the pack still misses a core
     *        class the German reference has booked. It takes the muted bronze-amber [R.color.pack_base_label],
     *        deliberately as a coloured text and never as a fill: it is an information, not an action.
     */
    private fun buildStatusLine(status: String, updateLength: Int, base: Boolean) = TextView(this).apply {
        val styled = SpannableStringBuilder(status)
        if (updateLength > 0) {
            styled.setSpan(ForegroundColorSpan(getColor(R.color.link_text)), 0, updateLength, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (base) {
            val start = styled.length
            styled.append(" (").append(getString(R.string.d602_pack_base_label)).append(")")
            styled.setSpan(ForegroundColorSpan(getColor(R.color.pack_base_label)), start, styled.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text = styled
    }
    
    /**
     * D-454: the single, editorially-chosen flag glyph shown before a language's own label - not a claim
     * about where a language is spoken, just a recognisable visual anchor per row. Every language gets
     * exactly one flag, chosen for the country most closely associated with it (usually its own eponymous
     * country), except [Language.ENGLISH] - the user's own explicit call - which shows both the UK's and
     * the US's flags side by side rather than picking one.
     */
    private fun flagFor(language: Language): String = LANGUAGE_FLAGS[language].orEmpty()
    
    private fun iconButton(role: ButtonRole, description: String, enabled: Boolean, icon: Int? = null, onClick: (View) -> Unit) =
        MaterialButton(this, null, com.google.android.material.R.attr.materialIconButtonStyle).apply {
            if (icon == null) role.applyTo(this, description) else role.applyTo(this, description, icon)
            isEnabled = enabled
            setOnClickListener(onClick)
        }
    
    /**
     * D-307/D-308: the row of a language pack tells whether it is installed and current, or installed with a
     * newer [LanguagePackCatalog.Entry.version] than what [InstalledLanguagesStore.installedVersion] recorded
     * (a lightweight, no-download-needed hint; only moves when this app itself is updated, see that property's
     * own KDoc). Importing a file is always possible regardless of that hint - D-308's own point is that the
     * *authoritative* version lives inside the archive itself, not in this app's compiled-in catalog, so a
     * manual re-check must always be possible even when the hint says "current" (e.g. a community contributor
     * revised the hosted pack without a matching app release).
     * 
     * D-334: the hint is additionally suppressed when [InstalledLanguagesStore.suppressedCatalogVersion]
     * matches or exceeds the catalog's own version - the user already attempted an import that turned out
     * to be already current (the hosted archive was stale), and the hint must not reappear until a future
     * app release raises the catalog version past what was dismissed.
     *
     * D-710: on the right, a round button installs or updates, and the three dots hide what is needed less
     * often. Without a bridge, that button opens the download in the browser, and afterwards it imports the
     * file, which the status line then names as the next step. The menu always has both steps.
     */
    private fun buildRow(entry: LanguagePackCatalog.Entry, installed: Boolean): View {
        val language = entry.language
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = rowParams()
            // D-385-followup: the one row named by highlightLanguage (the setup wizard's own top device-locale
            // suggestion, see EXTRA_HIGHLIGHT_LANGUAGE_CODE) gets its own background tint and inner padding
            // so it visually stands out from the plain alphabetical list around it, plus is captured for the
            // caller's own post-layout scroll-to.
            if (language == highlightLanguage) {
                setBackgroundColor(ContextCompat.getColor(this@LanguagePacksActivity, R.color.language_pack_suggested_background))
                setPadding(dp(12), dp(8), dp(12), dp(8))
                // D-710: the tint reaches beyond the other rows, so that the contents stay in line with theirs.
                (layoutParams as LinearLayout.LayoutParams).setMargins(-dp(12), dp(8), -dp(12), 0)
                highlightedRow = this
            }
        }
        val job = BridgeDownload.job?.takeIf { it.language == language }
        // D-679: nothing gets through a bridge without a checksum, so such a pack keeps the way through the browser.
        val bridge = bridgeName != null && entry.download.sha256 != null
        // D-701: only a row with something to do has a filled button.
        val needed = !installed || isBehind(entry)
        val downloaded = !bridge && needed && BrowserDownloads.contains(this, entry.download.url)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(buildHeading(language))
            addView(when {
                job != null -> buildProgress(job)
                downloaded -> getString(R.string.d280_import).let { buildStatusLine(it, it.length, false) }
                else -> buildStatus(entry, installed)
            })
        }
        val line = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        row.addView(line)
        fun describe(action: String) = "$action: ${language.endonym}"
        if (job != null) {
            val cancel = describe(getString(android.R.string.cancel))
            line.addView(iconButton(ButtonRole.CANCEL, cancel, job.phase != BridgeDownload.Phase.INSTALLING) { BridgeDownload.cancel() })
            return row
        }
        val download = { openDownloadPage(entry.download.url) }
        val import = { startImport(entry) }
        if (needed) {
            val role = if (installed) ButtonRole.UPDATE else ButtonRole.INSTALL
            line.addView(when {
                downloaded -> iconButton(role, describe(getString(R.string.d280_import)), !busy, R.drawable.ic_action_import) { import() }
                !bridge -> iconButton(role, describe(getString(R.string.d280_download)), !busy, R.drawable.ic_action_download) { download() }
                installed -> iconButton(role, describe(getString(R.string.d701_update)), !busy) { get(entry) }
                else -> iconButton(role, describe(getString(R.string.d679_get, bridgeName)), !busy) { get(entry) }
            })
        }
        val more = describe(getString(androidx.appcompat.R.string.abc_action_menu_overflow_description))
        line.addView(iconButton(ButtonRole.MENU, more, !busy) { anchor ->
            val remove = { confirmRemove(language) }
            ActionMenu.show(anchor, download.takeUnless { bridge }, import, remove.takeIf { installed })
        })
        return row
    }
    
    private fun buildStatus(entry: LanguagePackCatalog.Entry, installed: Boolean): View {
        val base = entry.coreMissing.isNotEmpty()
        if (!installed) {
            return buildStatusLine(LanguagePackRowLabels.availabilityText(entry.version, entry.quality), 0, base)
        }
        val updateAvailable = InstalledLanguagesStore.updateAvailable(this, entry.language)
        val installedVersion = InstalledLanguagesStore.installedVersion(this, entry.language)
        val status = LanguagePackRowLabels.statusFor(entry.language, installedVersion, updateAvailable, entry.version)
        val text = getString(status.resId, *status.args.toTypedArray())
        return buildStatusLine("$text · ${LanguagePackRowLabels.qualityText(entry.quality)}", if (updateAvailable) text.length else 0, base)
    }
    
    private fun buildProgress(job: BridgeDownload.Job) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(context).apply {
            text = BridgeUi.progress(this@LanguagePacksActivity, job)
            progressView = this
        })
        addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            BridgeUi.showProgress(this, job)
            progressBar = this
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }
    
    private fun get(entry: LanguagePackCatalog.Entry) = BridgeUi.get(this, entry.language) { openDownloadPage(entry.download.url) }
    
    private fun onBridgeChanged() {
        BridgeUi.openConfirmation(this)
        val outcome = BridgeDownload.takeOutcome(forModel = false)
        val entry = outcome?.language?.let { LanguagePackCatalog.entryFor(it) }
        if (entry != null) {
            if (outcome.pack != null) {
                Toast.makeText(this, importedMessage(entry, outcome.pack), Toast.LENGTH_LONG).show()
            } else if (outcome.failure != null) {
                BridgeUi.showFailure(this, outcome.failure, { get(entry) }) { openDownloadPage(entry.download.url) }
            }
        }
        val job = BridgeDownload.job
        val state = job to job?.phase
        if (state != shownState) {
            shownState = state
            rebuild()
        } else if (job != null) {
            // Rebuilding the rows here would swallow taps, as this happens several times a second.
            progressView?.text = BridgeUi.progress(this, job)
            progressBar?.let { BridgeUi.showProgress(it, job) }
        }
    }
    
    override fun onResume() {
        super.onResume()
        // The bridge may have been installed or removed meanwhile.
        val name = BridgeUi.installedName(this)
        if (name != bridgeName) {
            bridgeName = name
            // It explains the way through the browser; with a bridge the card at the top tells what applies.
            findViewById<View>(R.id.language_packs_intro).isVisible = name == null
            rebuild()
        }
        BridgeUi.updateCards(this, name)
        BridgeDownload.deleteOldParts(this)
        BridgeDownload.observer = bridgeObserver
        onBridgeChanged()
    }
    
    override fun onStop() {
        if (BridgeDownload.observer === bridgeObserver) {
            BridgeDownload.observer = null
        }
        super.onStop()
    }
    
    private fun openDownloadPage(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
            BrowserDownloads.add(this, url)
            rebuild()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.d280_no_browser, Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * D-413: begins the import - launches a plain `ACTION_OPEN_DOCUMENT` single-file picker every time (no
     * more persisted folder grant to check first).
     * 
     * @param entry the row whose Import button was tapped
     */
    private fun startImport(entry: LanguagePackCatalog.Entry) {
        if (busy) {
            return
        }
        pendingImportEntry = entry
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            // D-413: write access is needed for DownloadFileSupport's own post-import cleanup below.
            flags = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            // D-640: deliberately NO extras at all - no navigation hint, no sort hint (the SDK has none
            // public, verified to API 35). The former EXTRA_INITIAL_URI Downloads hint landed the picker
            // in Downloads, whose hint-driven entry ignored the folder's own remembered date sort and
            // showed the list alphabetically, burying the just-downloaded archive (the user's own device
            // finding: Downloads navigated by hand shows newest first, the AdaptKey-launched entry did
            // not). Without the hint the picker starts on its own "Recent" root, newest first - the
            // fresh file sits on top - and Downloads stays reachable through the picker's own side menu.
            // Pinned bare by ImportPickerIntentRoboTest.
        }
        openDocument.launch(intent)
    }
    
    /**
     * D-308: the authoritative version is now the freshly-picked archive's own [LanguagePackInstaller.
     * ParsedPack.version] (its `version.txt` entry), never [LanguagePackCatalog.Entry.version] (that stays
     * only a compiled-in "you might want to check" hint, see [buildRow]). For a language already installed,
     * the archive is only actually applied when its version is strictly newer than
     * [InstalledLanguagesStore.installedVersion] - otherwise nothing on disk changes and the user is told
     * it is already current, so a re-check never silently downgrades or redundantly reseeds the dictionary
     * database. A language not yet installed at all always applies unconditionally - there is nothing to
     * compare against yet.
     * 
     * D-334: the old [android.content.Context.deleteDatabase] call that preceded the install is gone - it
     * wiped the entire SQLite database including every learned word, blacklist entry, and pending-blacklist
     * mark on every real pack update. The reseed itself now lives in [DictionaryLoader.loadStores], which
     * wipes only the seeded tables (the same [SqliteDictionaryStore.resetBundledWords] path the bundled
     * languages already use), leaving the learned overlay intact. When the picked archive turns out not to
     * be newer (the stale-hosted-archive case), [InstalledLanguagesStore.suppressCatalogVersion] records the
     * dismissed catalog version so the "update available" hint does not reappear until the catalog itself
     * moves past it in a future app release.
     * 
     * D-386/D-413: now called already on the picker callback's own background thread (never spawns its own),
     * and deletes the picked archive afterward when it is recent enough ([DownloadFileSupport.
     * deleteIfRecentlyCreated]) - on every outcome except a hard read/parse failure, so a stale archive that
     * genuinely failed to import is left behind for inspection rather than silently destroyed.
     * 
     * D-502: a genuine fresh install (the language was not installed at all) additionally selects the newly
     * installed language as the active keyboard language via [ActiveLanguageStore]; an update never does -
     * see the INSTALL branch below.
     * 
     * D-505: the picked archive is first staged into this activity's own cache directory
     * ([STAGED_ARCHIVE_FILE_NAME], streamed copy - the SAF stream is not seekable, but the installer's
     * random-access version check and per-entry streaming extraction need a real file). The version/
     * language check then runs against that staged file *before* anything is extracted, so the
     * "already current" / "older than installed" paths never touch the (potentially very large) dictionary
     * entries at all, and no entry of the archive is ever fully materialised in memory - the original
     * read-everything-into-`ByteArray`-first flow threw `OutOfMemoryError` on the largest packs (Russian:
     * 214 MB unpacked against a ~256 MiB app heap). The staged file is deleted again on every outcome.
     * 
     * @param uri the resolved archive to import
     * @param entry the row whose Import button was tapped - only [LanguagePackCatalog.Entry.language] is
     *        actually used for the install itself; [LanguagePackCatalog.Entry.version] is not consulted for
     *        the apply-or-skip decision, only recorded as the suppressed version on a skip
     * @param confirmed D-680: whether the user wants the staged archive although its checksum does not match
     */
    private fun importPack(uri: Uri, entry: LanguagePackCatalog.Entry, confirmed: Boolean = false) {
        val staged = File(cacheDir, STAGED_ARCHIVE_FILE_NAME)
        val result = runCatching {
            // D-505: stage the picked archive into the cache first (fixed name, so a leftover from an
            // interrupted earlier attempt is simply overwritten rather than accumulated).
            // D-680: after the user's confirmation, it is there already.
            val expected = confirmed || contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "cannot open $uri" }
                entry.download.matches(staged.outputStream().use { output -> input.copyWithSha256(output) })
            }
            if (!expected && LanguagePackImport.check(this, staged, entry) == LanguagePackInstaller.VersionCheck.INSTALL) {
                runOnUiThread { confirmUnexpectedPack(uri, entry, staged) }
                return
            }
            LanguagePackImport.run(this, staged, entry)
        }
        // D-505: the staged cache copy has served its purpose on every outcome - success, skip, or failure.
        staged.delete()
        if (!result.isFailure) {
            BrowserDownloads.remove(this, entry.download.url)
            DownloadFileSupport.deleteIfRecentlyCreated(this, uri, DownloadFileSupport.DELETE_MAX_AGE_MILLIS)
        }
        runOnUiThread {
            setBusy(false)
            val mismatch = result.exceptionOrNull() as? LanguagePackInstaller.LanguageMismatchException
            val outcome = result.getOrNull()
            val message = when {
                mismatch != null -> getString(R.string.d280_language_mismatch, mismatch.declaredCode, mismatch.expectedCode)
                outcome == null -> getString(R.string.d280_import_failed)
                else -> getString(importedMessage(entry, outcome))
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            rebuild()
        }
    }
    
    private fun importedMessage(entry: LanguagePackCatalog.Entry, outcome: LanguagePackImport.Outcome): Int = when (outcome.check) {
        LanguagePackInstaller.VersionCheck.OLDER_THAN_INSTALLED -> R.string.d280_older_than_installed
        LanguagePackInstaller.VersionCheck.ALREADY_CURRENT -> R.string.d280_already_current
        // D-600: a genuinely fresh install of a pack that still misses core classes the German
        // reference has booked gets the base-quality notice INSTEAD of the plain success line
        // (user call: fresh installers must not expect German-level correction behaviour).
        // Updates never notify - installing the update that closes a core gap is exactly the
        // moment the notice becomes obsolete. English is never installed, so it never toasts.
        LanguagePackInstaller.VersionCheck.INSTALL ->
            if (outcome.fresh && entry.coreMissing.isNotEmpty()) R.string.d601_imported_base_notice else R.string.d280_imported
    }
    
    /** D-680: the checksum does not match, which is fine for a pack the user has built, so the user decides. */
    private fun confirmUnexpectedPack(uri: Uri, entry: LanguagePackCatalog.Entry, staged: File) {
        if (isFinishing || isDestroyed) {
            staged.delete()
            return
        }
        AlertDialog.Builder(this)
            .setMessage(R.string.d680_checksum_mismatch)
            .setPositiveButton(R.string.d680_import_anyway) { _, _ -> Thread { importPack(uri, entry, confirmed = true) }.start() }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.cancel() }
            .setOnCancelListener {
                staged.delete()
                setBusy(false)
            }
            .show()
    }
    
    /**
     * D-663: the pending import language survives the recreation that happens while the SAF picker is in
     * the foreground (process death, "Don't keep activities", a config change under the picker) - see the
     * onCreate restore for the failure shape this closes. Saved as the [Language] code and resolved back
     * through [LanguagePackCatalog.entryFor], so the archived Entry itself never rides the Bundle.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PENDING_IMPORT_LANGUAGE, pendingImportEntry?.language?.code)
        outState.putString(STATE_PENDING_BACKUP_LANGUAGE, pendingBackupLanguage?.code)
    }

    /**
     * D-454: a simple confirmation before [removePack] actually runs - mirrors [BlacklistActivity]'s own
     * [AlertDialog] pattern for the identical "the button itself is the only warning otherwise" concern.
     *
     * D-689: names the learned words and blacklist entries that go with the language and offers to save them first.
     *
     * @param language the language to remove
     * @param note a line shown above, e.g. that the backup was saved, or null
     */
    private fun confirmRemove(language: Language, note: String? = null) {
        Thread {
            val personal = runCatching { BackupExporter.languageSection(this, language) }.getOrNull()
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    showRemoveDialog(language, note, personal)
                }
            }
        }.start()
    }
    
    private fun showRemoveDialog(language: Language, note: String?, personal: LanguageSection?) {
        val lost = listOf(
            R.string.d177_learned_words_title to (personal?.learnedWords?.size ?: 0),
            R.string.blacklist_title to (personal?.let { it.blacklist.size + it.casingBlacklist.size } ?: 0)
        ).filter { it.second > 0 }
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.d280_remove_confirm_title, language.endonym))
            .setPositiveButton(R.string.d280_remove) { _, _ -> removePack(language) }
            .setNegativeButton(android.R.string.cancel, null)
        val lostText = lost.joinToString(", ") { (label, count) -> "${getString(label)} ($count)" }
        val lines = listOfNotNull(note, if (lost.isEmpty()) null else getString(R.string.d689_also_deleted, lostText))
        if (lines.isNotEmpty()) {
            dialog.setMessage(lines.joinToString("\n\n"))
        }
        if (lost.isNotEmpty()) {
            dialog.setNeutralButton(R.string.d689_back_up_first) { _, _ ->
                pendingBackupLanguage = language
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(System.currentTimeMillis())
                createBackup.launch("adaptkey-backup-${language.code}-$stamp.json")
            }
        }
        dialog.show()
    }
    
    /** D-689: writes the backup of [language] and asks again; the language itself is never removed from here. */
    private fun backUp(language: Language, uri: Uri) {
        Thread {
            val result = runCatching {
                val json = BackupJsonCodec.encode(BackupExporter.exportLanguage(this, language))
                contentResolver.openOutputStream(uri).use { output ->
                    requireNotNull(output) { "cannot open $uri" }
                    output.write(json.toByteArray(Charsets.UTF_8))
                }
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    confirmRemove(language, getString(if (result.isSuccess) R.string.d278_export_success else R.string.d278_export_failed))
                }
            }
        }.start()
    }
    
    private fun removePack(language: Language) {
        LanguagePackInstaller.clear(LanguagePackStorage.packDir(this), language)
        deleteDatabase(DictionaryLoader.databaseName(language))
        InstalledLanguagesStore.remove(this, language)
        LanguagePackCatalog.entryFor(language)?.let { BrowserDownloads.remove(this, it.download.url) }
        Toast.makeText(this, R.string.d280_removed, Toast.LENGTH_SHORT).show()
        rebuild()
    }
    
    private fun setBusy(value: Boolean) {
        busy = value
        setWizardNextEnabled(!value)
        rebuild()
    }
    
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    
    companion object {
        
        /**
         * D-385-followup: the [Intent] extra key the setup wizard's language step uses to name its
         * top device-locale suggestion ([Language.code]) when launching this activity - see
         * [highlightLanguage].
         */
        const val EXTRA_HIGHLIGHT_LANGUAGE_CODE = "highlight_language_code"
        
        /**
         * D-663: the saved-instance-state key carrying [pendingImportEntry]'s [Language] code across the
         * recreation that happens while the import picker is in the foreground - see onCreate's own
         * restore for the whole mechanism.
         */
        private const val STATE_PENDING_IMPORT_LANGUAGE = "pending_import_language"
        
        /** D-689: the same for the language whose backup file is being picked. */
        private const val STATE_PENDING_BACKUP_LANGUAGE = "pending_backup_language"
        
        /**
         * D-505: the fixed cache-file name the picked archive is staged into before [importPack]'s
         * version check and [LanguagePackInstaller] extraction run over it. Deliberately fixed rather than
         * unique-per-import: a leftover from an interrupted earlier attempt is simply overwritten by the
         * next import instead of accumulating, and [importPack] deletes it again on every outcome.
         */
        private const val STAGED_ARCHIVE_FILE_NAME = "pack-import.zip"
        
        /**
         * D-454: one editorially-chosen flag per language (two for [Language.ENGLISH], the user's own
         * explicit exception - see [flagFor]'s own KDoc). Not present here means no flag is shown
         * ([flagFor] falls back to an empty string) - every [Language] this app currently ships a layout or
         * pack for is covered; a future new language needs its own entry added here too.
         */
        private val LANGUAGE_FLAGS: Map<Language, String> = mapOf(
            Language.GERMAN to "🇩🇪",
            Language.ENGLISH to "🇬🇧🇺🇸",
            Language.GREEK to "🇬🇷",
            Language.FRENCH to "🇫🇷",
            Language.SPANISH to "🇪🇸",
            Language.ITALIAN to "🇮🇹",
            Language.DUTCH to "🇳🇱",
            Language.PORTUGUESE to "🇵🇹",
            Language.POLISH to "🇵🇱",
            Language.TURKISH to "🇹🇷",
            Language.SWEDISH to "🇸🇪",
            Language.NORWEGIAN to "🇳🇴",
            Language.DANISH to "🇩🇰",
            Language.FINNISH to "🇫🇮",
            Language.CZECH to "🇨🇿",
            Language.SLOVAK to "🇸🇰",
            Language.HUNGARIAN to "🇭🇺",
            Language.ROMANIAN to "🇷🇴",
            Language.CROATIAN to "🇭🇷",
            Language.BOSNIAN to "🇧🇦",
            Language.SERBIAN to "🇷🇸",
            Language.ESTONIAN to "🇪🇪",
            Language.LATVIAN to "🇱🇻",
            Language.LITHUANIAN to "🇱🇹",
            Language.INDONESIAN to "🇮🇩",
            Language.MALAY to "🇲🇾",
            // Swahili is the sole official national language across the whole of Tanzania (unlike Kenya,
            // where it shares that role with English) - the more defensible single-country pick of the two.
            Language.SWAHILI to "🇹🇿",
            Language.TAGALOG to "🇵🇭",
            Language.RUSSIAN to "🇷🇺",
            Language.UKRAINIAN to "🇺🇦",
            Language.AZERBAIJANI to "🇦🇿",
            Language.UZBEK to "🇺🇿",
            Language.SLOVENIAN to "🇸🇮"
        )
    }
}
