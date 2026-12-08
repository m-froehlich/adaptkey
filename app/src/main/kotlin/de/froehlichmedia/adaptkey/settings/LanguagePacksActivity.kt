// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.dictionary.LanguagePackInstaller
import de.froehlichmedia.adaptkey.dictionary.LanguagePackStorage
import de.froehlichmedia.adaptkey.dictionary.PackDownloadSource
import de.froehlichmedia.adaptkey.download.DirectDownloadJob
import de.froehlichmedia.adaptkey.download.DirectDownloads
import de.froehlichmedia.adaptkey.download.DownloadFileSupport
import de.froehlichmedia.adaptkey.download.DownloadRequest
import de.froehlichmedia.adaptkey.download.DownloadResult
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.SpaceInstallFlashStore
import java.io.File
import java.text.Collator
import java.util.Locale

/**
 * D-280: install/remove screen for the languages beyond English (always bundled) - reachable from Settings
 * at any time, and also opened directly from the onboarding language-selection step.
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
 * Online build ([DirectDownloads.downloader] non-null): every row gets a prominent "Download & install"
 * button that fetches the pack over HTTPS ([DirectDownloadJob]) and installs it through the very same
 * [applyStagedPack] step the manual import uses; the browser-download + import buttons move into a
 * per-row "Manual install" disclosure, collapsed by default. The offline build keeps the screen as it was.
 */
class LanguagePacksActivity : SettingsScreenActivity() {
    
    private lateinit var scrollRoot: ScrollView
    private lateinit var container: LinearLayout
    private var pendingImportEntry: LanguagePackCatalog.Entry? = null
    private var busy = false
    
    /** Non-null only in the online build - switches the rows to "Download & install" + manual disclosure. */
    private val downloader = DirectDownloads.downloader
    
    /** Online build: the languages whose "Manual install" disclosure is expanded (all collapsed at first). */
    private val manualExpanded = mutableSetOf<Language>()
    
    /** Online build: the running download row's progress views, refreshed in place between rebuilds. */
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null
    
    private val downloadListener = object : DirectDownloadJob.Listener<PackInstallOutcome> {
        override fun onProgress(bytesRead: Long, totalBytes: Long) = updateProgressViews()
        override fun onInstalling() = rebuild()
        override fun onFinished(result: Result<PackInstallOutcome>) {
            val entry = runningEntry
            runningJob = null
            runningEntry = null
            setBusy(false)
            if (entry != null) {
                showPackResult(result.map { it.check }, entry, result.getOrNull()?.wasInstalled ?: false)
            }
        }
    }
    
    /**
     * D-385-followup: the language named by [EXTRA_HIGHLIGHT_LANGUAGE_CODE] on the launching [Intent], if
     * any - onboarding's own language-selection step passes its top device-locale suggestion here so this
     * screen can jump straight to that one row instead of opening on the full alphabetical list. An
     * unresolvable/absent code (a plain "open the language list" launch, e.g. from Settings) leaves this
     * null and the screen behaves exactly as it always has.
     */
    private var highlightLanguage: Language? = null
    
    /** The one row [buildRow] built for [highlightLanguage], captured so [onCreate] can scroll to it. */
    private var highlightedRow: View? = null
    
    /**
     * The row order, fixed when the screen opens (see [sortedLanguages]) and kept while it stays open (also
     * across a re-creation) - an install or removal must not make the tapped row jump away.
     */
    private var rowOrder: List<Language> = emptyList()
    
    private val openDocument = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val entry = pendingImportEntry
        if (result.resultCode == RESULT_OK && uri != null && entry != null) {
            setBusy(true)
            Thread { importPack(uri, entry) }.start()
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
                basePadding,
                basePadding,
                basePadding,
                basePadding + maxOf(navBars.bottom, gestures.bottom)
            )
            insets
        }
        
        highlightLanguage = intent.getStringExtra(EXTRA_HIGHLIGHT_LANGUAGE_CODE)?.let { Language.fromCode(it) }
        container = findViewById(R.id.language_packs_container)
        rowOrder = savedInstanceState?.getStringArrayList(STATE_ROW_ORDER)
            ?.mapNotNull { Language.fromCode(it) }
            ?.takeIf { it.toSet() == sortedLanguages().toSet() }
            ?: sortedLanguages()
        if (downloader != null) {
            findViewById<TextView>(R.id.language_packs_intro).setText(R.string.d280_intro_online)
            savedInstanceState?.getStringArrayList(STATE_MANUAL_EXPANDED)?.forEach { code ->
                Language.fromCode(code)?.let { manualExpanded.add(it) }
            }
            val job = runningJob
            if (job != null) {
                // A download started before a configuration change keeps running - re-attach to it.
                busy = true
                job.attach(downloadListener)
            } else if (!DirectDownloadJob.isAnyRunning()) {
                // A download killed with the process leaves its (possibly large) files in the cache.
                DirectDownloadJob.deleteLeftovers(File(cacheDir, DOWNLOADED_ARCHIVE_FILE_NAME))
            }
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val running = runningJob
                    if (running != null && !running.installing && !running.isCancelled) {
                        // Leaving stops the download - ask first, a large pack may be minutes in.
                        DirectDownloadUi.confirmLeaveDownload(this@LanguagePacksActivity) { finish() }
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            })
        }
        rebuild()
        // D-385-followup: scroll straight to the suggested row once it has been laid out - only on this
        // initial build, never on a later rebuild() triggered by an in-progress install (setBusy), which
        // would otherwise yank the scroll position out from under the user mid-interaction.
        highlightedRow?.let { row -> scrollRoot.post { scrollRoot.smoothScrollTo(0, row.top) } }
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_ROW_ORDER, ArrayList(rowOrder.map { it.code }))
        if (downloader != null) {
            outState.putStringArrayList(STATE_MANUAL_EXPANDED, ArrayList(manualExpanded.map { it.code }))
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        runningJob?.let { job ->
            job.attach(null)
            // Leaving the screen ends the download and drops its outcome; a mere re-creation (rotation)
            // keeps it running and re-attaches.
            if (isFinishing) {
                job.discard()
                runningJob = null
                runningEntry = null
            }
        }
    }
    
    /**
     * D-454: English (always built-in, never in [LanguagePackCatalog.ENTRIES]) is folded into the same
     * sorted list as every downloadable pack rather than described separately above it - see
     * [buildBuiltInRow]. Sort order: available-for-typing-right-now (English, or an installed pack) before
     * everything else, each half then alphabetical by [Language.endonym] via a locale-independent
     * [Collator] (this list mixes many languages/scripts at once, so no single language's own collation
     * rules would be more "correct" here than any other's).
     * 
     * The order is computed once when the screen opens ([rowOrder]); a rebuild while the screen stays open
     * only refreshes the rows in place, so the row just installed or removed does not jump away.
     */
    private fun rebuild() {
        container.removeAllViews()
        val installed = InstalledLanguagesStore.load(this)
        val entries = LanguagePackCatalog.ENTRIES.associateBy { it.language }
        for (language in rowOrder) {
            val entry = entries[language]
            container.addView(if (entry == null) buildBuiltInRow(language) else buildRow(entry, language in installed))
        }
    }
    
    /** The screen-open sort order of [rebuild]: installed (and English) first, then by endonym. */
    private fun sortedLanguages(): List<Language> {
        val installed = InstalledLanguagesStore.load(this)
        val collator = Collator.getInstance()
        return (LanguagePackCatalog.ENTRIES.map { it.language } + Language.ENGLISH)
            .sortedWith(
                compareByDescending<Language> { language ->
                    language == Language.ENGLISH || language in installed
                }.thenBy(collator) { language -> language.endonym }
            )
    }
    
    /**
     * D-598: the UI locale the row labels localize into - the app's own resolved locale (this app is
     * per-app-language across 32 maintained locales), not necessarily the device default.
     */
    private fun displayLocale(): Locale =
        resources.configuration.locales.get(0) ?: Locale.getDefault()
    
    /**
     * D-454: the built-in English row - same heading + status-line treatment as [buildRow], and
     * since the device round's user call (2026-11-28: "beides müsste trotzdem verfügbar sein")
     * also the same right-aligned availability view as every pack row: the bundled English
     * dictionary's own content version
     * (`de.froehlichmedia.adaptkey.dictionary.DictionaryLoader.BUNDLED_DICTIONARY_VERSION`) and its
     * ledger quality ([LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY]). The permanently disabled
     * button deliberately STAYS alongside the "built-in" status line (user call: it carries the
     * row's visual structure - without it the English entry drowns between the button-bearing pack
     * rows - and the doubled information is accepted); the version is NOT an update offer - English
     * ships inside the APK and its content version moves with app releases only.
     */
    private fun buildBuiltInRow(language: Language): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            }
        }
        row.addView(TextView(this).apply {
            text = "${flagFor(language)} ${LanguagePackRowLabels.headingText(language, displayLocale())}"
            setTypeface(typeface, Typeface.BOLD)
        })
        row.addView(buildStatusRow(
            getString(R.string.d280_builtin),
            rightText = LanguagePackRowLabels.availabilityText(
                DictionaryLoader.BUNDLED_DICTIONARY_VERSION,
                LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY
            ),
            // D-600: English's base-notice state lives in the constant (never an install, never a
            // toast) - the dezent label renders exactly like every pack row's.
            baseLabel = if (LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING.isNotEmpty()) {
                getString(R.string.d602_pack_base_label)
            } else null
        ))
        row.addView(SettingsButtons.secondary(this).apply {
            setText(R.string.d280_builtin)
            isEnabled = false
        })
        return row
    }
    
    /**
     * D-598: the two-part status line shared by both row kinds - the install state on the left
     * (weight 1, the update info lives here per the user call), the availability view
     * ([LanguagePackRowLabels.availabilityText]: available version + quality of the *available*
     * pack, straight from the catalog, shown for every catalog language regardless of install
     * state) on the right. [rightText] null drops the right column (English's row).
     *
     * D-600: [baseLabel] non-null renders the dezent base-quality rating as a coloured SUFFIX of
     * the availability view itself - `v56 · Q12 (Basis)`, one TextView whose availability text
     * keeps the plain colour while the parenthesized localized short word takes the muted
     * bronze-amber [R.color.pack_base_label] via a [ForegroundColorSpan]. Device call (2026-11-28,
     * §589): the original placement between the two columns read "Basis v3 · Q12", and the rating
     * groups better with the Q value it explains. Deliberately a coloured TEXT, never a full fill
     * (the amber full fill stays the space-update-marker's own "update pending" signal, D-594).
     * The caller decides from the catalog's coreMissing data whether the label belongs; this
     * helper only renders.
     */
    private fun buildStatusRow(leftText: String, rightText: String?, baseLabel: String? = null): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        row.addView(TextView(this).apply {
            text = leftText
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (rightText != null || baseLabel != null) {
            row.addView(TextView(this).apply {
                val styled = SpannableStringBuilder()
                if (rightText != null) {
                    styled.append(rightText)
                }
                if (baseLabel != null) {
                    val start = styled.length
                    styled.append(" (")
                    styled.append(baseLabel)
                    styled.append(")")
                    styled.setSpan(
                        ForegroundColorSpan(
                            ContextCompat.getColor(this@LanguagePacksActivity, R.color.pack_base_label)
                        ),
                        start,
                        styled.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                text = styled
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
        }
        return row
    }
    
    /**
     * D-454: the single, editorially-chosen flag glyph shown before a language's own label - not a claim
     * about where a language is spoken, just a recognisable visual anchor per row. Every language gets
     * exactly one flag, chosen for the country most closely associated with it (usually its own eponymous
     * country), except [Language.ENGLISH] - the user's own explicit call - which shows both the UK's and
     * the US's flags side by side rather than picking one.
     */
    private fun flagFor(language: Language): String = LANGUAGE_FLAGS[language].orEmpty()
    
    /**
     * D-307/D-308: a language pack row shows three status texts - not installed, installed and current, or
     * installed with a newer [LanguagePackCatalog.Entry.version] than what
     * [InstalledLanguagesStore.installedVersion] recorded (a lightweight, no-download-needed hint; only
     * moves when this app itself is updated, see that property's own KDoc). Download+Import are always
     * shown regardless of that hint - D-308's own point is that the *authoritative* version lives inside
     * the archive itself, not in this app's compiled-in catalog, so a manual re-check must always be
     * possible even when the hint says "current" (e.g. a community contributor revised the hosted pack
     * without a matching app release).
     * 
     * D-334: the hint is additionally suppressed when [InstalledLanguagesStore.suppressedCatalogVersion]
     * matches or exceeds the catalog's own version - the user already attempted an import that turned out
     * to be already current (the hosted archive was stale), and the hint must not reappear until a future
     * app release raises the catalog version past what was dismissed.
     */
    private fun buildRow(entry: LanguagePackCatalog.Entry, installed: Boolean): View {
        val updateAvailable = installed &&
            InstalledLanguagesStore.installedVersion(this, entry.language) < entry.version &&
            InstalledLanguagesStore.suppressedCatalogVersion(this, entry.language) < entry.version
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            }
            // D-385-followup: the one row named by highlightLanguage (onboarding's own top device-locale
            // suggestion, see EXTRA_HIGHLIGHT_LANGUAGE_CODE) gets its own background tint and inner padding
            // so it visually stands out from the plain alphabetical list around it, plus is captured for the
            // caller's own post-layout scroll-to.
            if (entry.language == highlightLanguage) {
                setBackgroundColor(ContextCompat.getColor(this@LanguagePacksActivity, R.color.language_pack_suggested_background))
                setPadding(dp(12), dp(8), dp(12), dp(8))
                highlightedRow = this
            }
        }
        row.addView(TextView(this).apply {
            text = "${flagFor(entry.language)} ${LanguagePackRowLabels.headingText(entry.language, displayLocale())}"
            setTypeface(typeface, Typeface.BOLD)
        })
        // D-598: the status line is two-part now - the install state (with the version in it, and the
        // update info per the user call) on the left, the catalog's available version + quality right-aligned.
        val status = LanguagePackRowLabels.statusFor(
            language = entry.language,
            isInstalled = installed,
            installedVersion = InstalledLanguagesStore.installedVersion(this, entry.language),
            updateAvailable = updateAvailable,
            catalogVersion = entry.version
        )
        row.addView(
            buildStatusRow(
                getString(status.resId, *status.args.toTypedArray()),
                rightText = LanguagePackRowLabels.availabilityText(entry.version, entry.quality),
                // D-600: the dezent base-quality label whenever the pack still misses a core class
                // the German reference has booked - data straight from the catalog's coreMissing.
                baseLabel = if (entry.coreMissing.isNotEmpty()) {
                    getString(R.string.d602_pack_base_label)
                } else null
            )
        )
        if (downloader != null) {
            addOnlineControls(row, entry, installed)
            return row
        }
        if (installed) {
            row.addView(removeButton(entry))
        }
        row.addView(manualDownloadButton(entry))
        row.addView(importButton(entry))
        return row
    }
    
    private fun removeButton(entry: LanguagePackCatalog.Entry): MaterialButton = SettingsButtons.destructive(this).apply {
        setText(R.string.d280_remove)
        isEnabled = !busy
        setOnClickListener { confirmRemove(entry.language) }
    }
    
    private fun manualDownloadButton(entry: LanguagePackCatalog.Entry): MaterialButton = SettingsButtons.secondary(this).apply {
        setText(R.string.d280_download)
        isEnabled = !busy
        setOnClickListener { openDownloadPage(entry.downloadUrl) }
    }
    
    private fun importButton(entry: LanguagePackCatalog.Entry): MaterialButton = SettingsButtons.secondary(this).apply {
        setText(R.string.d280_import)
        isEnabled = !busy
        setOnClickListener { startImport(entry) }
    }
    
    /**
     * Online build: the prominent "Download & install" (or, while this row downloads, the progress bar,
     * progress line and Cancel), then Remove, then the collapsed "Manual install" disclosure holding the
     * unchanged browser-download + import buttons.
     */
    private fun addOnlineControls(row: LinearLayout, entry: LanguagePackCatalog.Entry, installed: Boolean) {
        val job = runningJob
        if (job != null && runningEntry?.language == entry.language) {
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            val text = TextView(this)
            progressBar = bar
            progressText = text
            row.addView(bar)
            row.addView(text)
            updateProgressViews()
            row.addView(SettingsButtons.secondary(this).apply {
                setText(android.R.string.cancel)
                isEnabled = !job.installing && !job.isCancelled
                setOnClickListener {
                    isEnabled = false
                    job.cancel()
                }
            })
        } else {
            row.addView(SettingsButtons.primary(this).apply {
                setText(if (installed) R.string.net_direct_update else R.string.net_direct_install)
                isEnabled = !busy
                setOnClickListener { startDirectDownload(entry) }
            })
        }
        if (installed) {
            row.addView(removeButton(entry))
        }
        val expanded = entry.language in manualExpanded
        row.addView(DirectDownloadUi.manualToggle(this, expanded) {
            if (!manualExpanded.add(entry.language)) {
                manualExpanded.remove(entry.language)
            }
            rebuild()
        })
        if (expanded) {
            row.addView(manualDownloadButton(entry))
            row.addView(importButton(entry))
        }
    }
    
    private fun updateProgressViews() {
        val job = runningJob ?: return
        val bar = progressBar ?: return
        val text = progressText ?: return
        if (job.installing) {
            bar.isIndeterminate = true
            text.setText(R.string.net_installing)
            return
        }
        val percent = DirectDownloadUi.percent(job.bytesRead, job.totalBytes)
        bar.isIndeterminate = percent < 0
        if (percent >= 0) {
            bar.progress = percent
        }
        text.text = DirectDownloadUi.progressText(this, job.bytesRead, job.totalBytes)
    }
    
    /**
     * Online build: downloads the row's pack straight from [LanguagePackCatalog.Entry.downloadUrl] (https,
     * size-limited to [MAX_PACK_DOWNLOAD_BYTES]) into the cache, then applies it with [applyStagedPack] -
     * the same version/language checks and installer as a manual import. The catalog carries no per-pack
     * checksum (the hosted packs may be revised without an app release, D-308), so integrity rests on the
     * TLS transfer, the size limit and the installer's own archive validation.
     * 
     * An update of a pack installed by an earlier direct download is a conditional request with the
     * validators remembered in [PackDownloadSource]: an unchanged archive ends as "already up to date"
     * without downloading it again. A pack installed manually has none and is downloaded in full.
     */
    private fun startDirectDownload(entry: LanguagePackCatalog.Entry) {
        val activeDownloader = downloader ?: return
        if (busy) {
            return
        }
        val appContext = applicationContext
        val wasInstalled = entry.language in InstalledLanguagesStore.load(this)
        val languageDir = LanguagePackStorage.languageDir(this, entry.language)
        val conditional = if (wasInstalled) PackDownloadSource.read(languageDir, entry.downloadUrl) else null
        val job = DirectDownloadJob(
            activeDownloader,
            DownloadRequest(
                entry.downloadUrl,
                MAX_PACK_DOWNLOAD_BYTES,
                allowedHosts = PACK_DOWNLOAD_HOSTS,
                conditional = conditional
            ),
            File(cacheDir, DOWNLOADED_ARCHIVE_FILE_NAME)
        ) { result, file -> PackInstallOutcome(installDownloaded(appContext, result, file, entry, wasInstalled), wasInstalled) }
        if (!job.start()) {
            // The mini-LLM screen's download is still running (one download at a time).
            Toast.makeText(this, R.string.net_busy_other, Toast.LENGTH_LONG).show()
            return
        }
        runningJob = job
        runningEntry = entry
        job.attach(downloadListener)
        setBusy(true)
    }
    
    private fun openDownloadPage(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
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
            // Best-effort hint to open directly in Downloads - silently ignored by providers that don't
            // recognise this exact document ID shape (e.g. some OEM pickers), never an error.
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, DownloadFileSupport.downloadsInitialUriHint())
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
     */
    private fun importPack(uri: Uri, entry: LanguagePackCatalog.Entry) {
        val alreadyInstalled = entry.language in InstalledLanguagesStore.load(this)
        val staged = File(cacheDir, STAGED_ARCHIVE_FILE_NAME)
        val result = runCatching {
            // D-505: stage the picked archive into the cache first (fixed name, so a leftover from an
            // interrupted earlier attempt is simply overwritten rather than accumulated).
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "cannot open $uri" }
                staged.outputStream().use { output -> input.copyTo(output) }
            }
            applyStagedPack(this, staged, entry, alreadyInstalled)
        }
        // D-505: the staged cache copy has served its purpose on every outcome - success, skip, or failure.
        staged.delete()
        if (!result.isFailure) {
            DownloadFileSupport.deleteIfRecentlyCreated(this, uri, DownloadFileSupport.DELETE_MAX_AGE_MILLIS)
        }
        runOnUiThread {
            setBusy(false)
            showPackResult(result, entry, alreadyInstalled)
        }
    }
    
    /** The outcome toast of a manual import or a direct download, then the list refresh. */
    private fun showPackResult(
        result: Result<LanguagePackInstaller.VersionCheck>,
        entry: LanguagePackCatalog.Entry,
        alreadyInstalled: Boolean
    ) {
        val mismatch = result.exceptionOrNull() as? LanguagePackInstaller.LanguageMismatchException
        // D-600: a genuinely fresh install of a pack that still misses core classes the German
        // reference has booked gets the base-quality notice INSTEAD of the plain success line
        // (user call: fresh installers must not expect German-level correction behaviour).
        // Updates never notify - installing the update that closes a core gap is exactly the
        // moment the notice becomes obsolete. English is never installed, so it never toasts.
        val importedMessage = if (
            result.getOrNull() == LanguagePackInstaller.VersionCheck.INSTALL &&
            !alreadyInstalled &&
            entry.coreMissing.isNotEmpty()
        ) {
            getString(R.string.d601_imported_base_notice)
        } else {
            getString(R.string.d280_imported)
        }
        val downloadFailure = DirectDownloadUi.errorMessage(this, result.exceptionOrNull())
        val message = when {
            mismatch != null -> getString(R.string.d280_language_mismatch, mismatch.declaredCode, mismatch.expectedCode)
            downloadFailure != null -> downloadFailure
            result.isFailure -> getString(R.string.d280_import_failed)
            result.getOrNull() == LanguagePackInstaller.VersionCheck.OLDER_THAN_INSTALLED -> getString(R.string.d280_older_than_installed)
            result.getOrNull() == LanguagePackInstaller.VersionCheck.ALREADY_CURRENT -> getString(R.string.d280_already_current)
            else -> importedMessage
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        rebuild()
    }
    
    /**
     * D-454: a simple confirmation before [removePack] actually runs - mirrors [BlacklistActivity]'s own
     * [AlertDialog] pattern for the identical "the button itself is the only warning otherwise" concern.
     */
    private fun confirmRemove(language: Language) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.d280_remove_confirm_title, language.endonym))
            .setPositiveButton(R.string.d280_remove) { _, _ -> removePack(language) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    
    private fun removePack(language: Language) {
        LanguagePackInstaller.clear(LanguagePackStorage.packDir(this), language)
        deleteDatabase(DictionaryLoader.databaseName(language))
        InstalledLanguagesStore.remove(this, language)
        Toast.makeText(this, R.string.d280_removed, Toast.LENGTH_SHORT).show()
        rebuild()
    }
    
    private fun setBusy(value: Boolean) {
        busy = value
        rebuild()
    }
    
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    
    companion object {
        
        /**
         * D-385-followup: the [Intent] extra key onboarding's own language-selection step uses to name its
         * top device-locale suggestion ([Language.code]) when launching this activity - see
         * [highlightLanguage].
         */
        const val EXTRA_HIGHLIGHT_LANGUAGE_CODE = "highlight_language_code"
        
        /**
         * D-505: the fixed cache-file name the picked archive is staged into before [importPack]'s
         * version check and [LanguagePackInstaller] extraction run over it. Deliberately fixed rather than
         * unique-per-import: a leftover from an interrupted earlier attempt is simply overwritten by the
         * next import instead of accumulating, and [importPack] deletes it again on every outcome.
         */
        private const val STAGED_ARCHIVE_FILE_NAME = "pack-import.zip"
        
        /** Online build: the cache file a direct download lands in before [applyStagedPack] runs over it. */
        private const val DOWNLOADED_ARCHIVE_FILE_NAME = "pack-download.zip"
        
        /**
         * Online build: the size limit of one pack download - well above today's largest archive (Russian,
         * ~50 MB) and far below anything that would endanger the device's storage.
         */
        private const val MAX_PACK_DOWNLOAD_BYTES = 200L * 1024 * 1024
        
        /**
         * Online build: the only host a pack download (start URL and every redirect) may use - where
         * [LanguagePackCatalog.Entry.downloadUrl] points. The packs carry no pinned checksum (D-308), so this
         * keeps a redirect from fetching them anywhere else.
         */
        internal val PACK_DOWNLOAD_HOSTS = setOf("raw.githubusercontent.com")
        
        /** The saved-state key of the row order fixed when the screen opened (language codes). */
        private const val STATE_ROW_ORDER = "row_order"
        
        /** Online build: the saved-state key of the expanded "Manual install" rows (language codes). */
        private const val STATE_MANUAL_EXPANDED = "manual_expanded"
        
        /**
         * Online build: the one running direct download and its row. Kept in the companion so a screen
         * re-created by a configuration change re-attaches instead of losing the progress.
         */
        private var runningJob: DirectDownloadJob<PackInstallOutcome>? = null
        private var runningEntry: LanguagePackCatalog.Entry? = null
        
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
            Language.UZBEK to "🇺🇿"
        )
        
        /**
         * The version/language check and install of an archive already staged as a local file - shared by
         * the manual import ([importPack]) and the online build's direct download ([startDirectDownload]).
         * Runs on a background thread. Lives in the companion so a running download's install step holds no
         * reference to the (possibly already destroyed) activity - [context] is the application context.
         */
        private fun applyStagedPack(
            context: Context,
            staged: File,
            entry: LanguagePackCatalog.Entry,
            alreadyInstalled: Boolean
        ): LanguagePackInstaller.VersionCheck {
            val language = entry.language
            val version = LanguagePackInstaller.readVersion(staged, language)
            val installedVersion = if (alreadyInstalled) InstalledLanguagesStore.installedVersion(context, language) else null
            val check = LanguagePackInstaller.compareVersions(version, installedVersion)
            when (check) {
                LanguagePackInstaller.VersionCheck.INSTALL -> {
                    LanguagePackInstaller.install(staged, LanguagePackStorage.packDir(context), language)
                    InstalledLanguagesStore.add(context, language, version)
                    // D-596: the keyboard owes one green space-bar confirmation flash now - the
                    // resident service consumes the flag at its next field focus (see
                    // SpaceInstallFlashStore's own KDoc for why it is a prefs flag, not a service field).
                    SpaceInstallFlashStore.markPending(context)
                    // D-502: a genuinely fresh install - the language had no pack before this archive
                    // was imported - selects the new language in the keyboard right away, so it is
                    // actually visible the next time the keyboard opens (the reason a user installs a
                    // pack in the first place). An update of an existing pack deliberately does NOT
                    // touch the active language: re-importing a newer dictionary must never yank the
                    // keyboard out from under whichever language the user is currently typing in.
                    // The resident AdaptKeyService picks the persisted switch up via installStores()'s
                    // own re-read of ActiveLanguageStore (no keyboard restart needed).
                    if (!alreadyInstalled) {
                        // D-615: a fresh install is an EXPLICIT switch (the user deliberately installed
                        // the pack - confirmed as the explicit direction for D-502), so it takes its own
                        // layout with it whenever layoutFollowsExplicitLanguageSwitch is on. The resident
                        // service adopts both halves via installStores()'s own re-read below.
                        ActiveLanguageStore.save(context, language, explicit = true)
                    }
                }
                LanguagePackInstaller.VersionCheck.ALREADY_CURRENT, LanguagePackInstaller.VersionCheck.OLDER_THAN_INSTALLED -> {
                    // D-334: the hosted archive is stale relative to the catalog's claimed version (or,
                    // D-386-followup, older than what's installed) - suppress the "update available"
                    // hint for this exact catalog version so it does not reappear on every rebuild()
                    // until a future app release raises the catalog further.
                    InstalledLanguagesStore.suppressCatalogVersion(context, language, entry.version)
                }
            }
            return check
        }
        
        /**
         * Online build: the install step of a direct download. A [DownloadResult.NotModified] answer means the
         * installed pack is exactly the hosted archive - handled like an import that found the same version
         * ([applyStagedPack]'s ALREADY_CURRENT path). A downloaded archive goes through [applyStagedPack];
         * unless it turned out older than the installed pack, its validators are remembered for the next
         * update check ([PackDownloadSource]).
         */
        private fun installDownloaded(
            context: Context,
            result: DownloadResult,
            file: File,
            entry: LanguagePackCatalog.Entry,
            alreadyInstalled: Boolean
        ): LanguagePackInstaller.VersionCheck {
            if (result !is DownloadResult.Downloaded) {
                InstalledLanguagesStore.suppressCatalogVersion(context, entry.language, entry.version)
                return LanguagePackInstaller.VersionCheck.ALREADY_CURRENT
            }
            val check = applyStagedPack(context, file, entry, alreadyInstalled)
            if (check != LanguagePackInstaller.VersionCheck.OLDER_THAN_INSTALLED) {
                PackDownloadSource.write(
                    LanguagePackStorage.languageDir(context, entry.language),
                    entry.downloadUrl,
                    result.validators
                )
            }
            return check
        }
        
        /** Online build: a direct download's install result plus whether the language was installed before. */
        private class PackInstallOutcome(val check: LanguagePackInstaller.VersionCheck, val wasInstalled: Boolean)
    }
}
