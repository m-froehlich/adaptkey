// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Annotation
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.DownloadFileSupport
import de.froehlichmedia.adaptkey.download.DownloadSources
import de.froehlichmedia.adaptkey.download.bridge.BridgeDownload
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.prediction.GgufInfo
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelImport
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelInstaller
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState
import de.froehlichmedia.adaptkey.proofread.ProofreadLanguages
import java.io.File
import java.util.Locale

/**
 * Model-import screen for the optional tier-3 mini-LLM (§9 / C-06; the qwen3-model-transfer plan,
 * M4: the Qwen3-0.6B-Base Q4_K_M GGUF).
 *
 * The app has no internet permission, so the network step is delegated to the browser: "download" opens
 * the model URL, the user's browser fetches the file, and "import" then locates it and copies it into
 * app-private storage via [Tier3ModelInstaller]. The large copy runs off the UI thread. Like the other
 * Android-facing layers it is covered by instrumented rather than unit tests; the copy/validation logic it
 * delegates to is unit-tested.
 *
 * D-413: "import" opens a plain `ACTION_OPEN_DOCUMENT` single-file picker again - see
 * [de.froehlichmedia.adaptkey.settings.LanguagePacksActivity]'s own identical KDoc for the full reasoning
 * (D-386's folder-grant automation turned out to be unusable on a real device; [DownloadFileSupport]'s
 * post-import cleanup is still shared by both screens). D-640: no extras on the picker intent - the
 * former Downloads hint is gone there too, the picker starts on its own Recent root (newest first).
 *
 * The plan's single download button (call 1): one model tier - the pinned Q4_K_M GGUF of the 0.6B;
 * the quality-tier evaluation happens after the first Qwen3 F-Droid release. The import validates the
 * picked file's GGUF magic and size floor BEFORE the long copy (one cheap extra stream open), and on
 * success removes the legacy ONNX slot file automatically - the plan's user requirement: the old
 * ~273 MB / ~1.1 GB file never lingers beside the new one; the freed bytes travel in the success toast
 * and the log line.
 */
class Tier3ModelActivity : SettingsScreenActivity() {
    
    private lateinit var statusView: TextView
    private lateinit var statusColors: ColorStateList
    private lateinit var progressBar: ProgressBar
    private lateinit var getButton: MaterialButton
    private lateinit var menuButton: MaterialButton
    private lateinit var modelView: TextView
    private lateinit var memoryView: TextView
    
    /** The installed file [modelInfo] belongs to; the file can be replaced while the screen is open. */
    private var modelStamp = 0L to 0L
    private var modelInfo: GgufInfo? = null
    private var busy = false
    private var bridgeName: String? = null
    private val bridgeObserver = { onBridgeChanged() }
    private var unexpectedModelDialog: AlertDialog? = null
    
    private val openDocument = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            setBusy(true)
            Thread { importModel(uri) }.start()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tier3_model)
        title = getString(R.string.c06_model_title)
        
        // D-433-followup: this screen was missing the edge-to-edge inset fix every other settings sub-screen
        // already has (BlacklistActivity's own K-01-derived fix, §13) - reported directly: its content sat
        // under the status bar/display cutout instead of being pushed down below it.
        val root = findViewById<View>(R.id.tier3_root)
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
        
        statusView = findViewById(R.id.tier3_status)
        statusColors = statusView.textColors
        val showsIntro = !intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false)
        findViewById<View>(R.id.tier3_intro).isVisible = showsIntro
        findViewById<View>(R.id.tier3_proofread).isVisible = showsIntro && ProofreadLanguages.isSupported(this, ActiveLanguageStore.load(this))
        modelView = findViewById(R.id.tier3_model)
        memoryView = findViewById(R.id.tier3_memory)
        progressBar = findViewById(R.id.tier3_progress)
        getButton = findViewById(R.id.tier3_get)
        menuButton = findViewById(R.id.tier3_menu)
        
        getButton.setOnClickListener { if (isDownloaded()) startImport() else download() }
        menuButton.setOnClickListener { showMenu() }
        ButtonRole.MENU.applyTo(menuButton, getString(androidx.appcompat.R.string.abc_action_menu_overflow_description))
        
        refresh()
    }
    
    /** D-679: through a bridge if there is one, otherwise in the browser. While a bridge is loading the model, the button cancels. */
    private fun download() {
        when {
            modelJob() != null -> BridgeDownload.cancel()
            bridgeName != null -> BridgeUi.get(this, null) { openDownloadPage(DownloadSources.MODEL.url) }
            else -> openDownloadPage(DownloadSources.MODEL.url)
        }
    }
    
    /** D-710: whether the browser has the file, so that importing it is the next step. */
    private fun isDownloaded(): Boolean = bridgeName == null && BrowserDownloads.contains(this, DownloadSources.MODEL.url)
    
    private fun modelJob(): BridgeDownload.Job? = BridgeDownload.job?.takeIf { it.language == null }
    
    private fun onBridgeChanged() {
        BridgeUi.openConfirmation(this)
        BridgeDownload.takeOutcome(forModel = true)?.let { outcome ->
            if (outcome.failure == null) {
                showInstalled(outcome.freedBytes)
            } else {
                BridgeUi.showFailure(this, outcome.failure, ::download) { openDownloadPage(DownloadSources.MODEL.url) }
            }
        }
        refresh()
    }
    
    private fun openDownloadPage(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
            BrowserDownloads.add(this, url)
            refreshButtons()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.c06_model_no_browser, Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * D-413: begins the import - launches a plain `ACTION_OPEN_DOCUMENT` single-file picker every time. See
     * [de.froehlichmedia.adaptkey.settings.LanguagePacksActivity]'s own identical method for the full
     * reasoning.
     */
    private fun startImport() {
        if (busy) {
            return
        }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            // D-413: write access is needed for DownloadFileSupport's own post-import cleanup below.
            flags = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            // D-640: no EXTRA_INITIAL_URI hint - see LanguagePacksActivity.startImport for the full
            // reasoning; the picker starts on its own Recent root (newest first), no extras pinned.
        }
        openDocument.launch(intent)
    }
    
    /**
     * The M4 import flow: validate GGUF magic and size floor on one cheap stream pass BEFORE the long
     * copy, install atomically, then remove the legacy ONNX slot file automatically and report the freed
     * bytes (the plan's user requirement - the old file never lingers). D-386/D-413: called already on the
     * picker callback's own background thread (never spawns its own), and deletes the picked model file
     * afterward when it is recent enough ([DownloadFileSupport.deleteIfRecentlyCreated]).
     *
     * @param uri the picked model file to import
     */
    private fun importModel(uri: Uri) {
        val validation = validatePickedFile(uri)
        if (!validation.first) {
            runOnUiThread {
                setBusy(false)
                Toast.makeText(this, R.string.c06_model_import_wrong_file, Toast.LENGTH_LONG).show()
                refresh()
            }
            return
        }
        val sha256 = runCatching {
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "cannot open $uri" }
                Tier3ModelInstaller.stage(input, Tier3ModelStorage.modelDir(this))
            }
        }
        if (sha256.isSuccess && !DownloadSources.MODEL.matches(sha256.getOrThrow())) {
            runOnUiThread { confirmUnexpectedModel(uri) }
        } else {
            installModel(uri, sha256)
        }
    }
    
    /** D-680: the checksum does not match, which is fine for another quantisation of the model, so the user decides. */
    private fun confirmUnexpectedModel(uri: Uri) {
        if (isFinishing || isDestroyed) {
            Tier3ModelInstaller.discardStaged(Tier3ModelStorage.modelDir(this))
            return
        }
        unexpectedModelDialog = AlertDialog.Builder(this)
            .setMessage(R.string.d680_checksum_mismatch)
            .setPositiveButton(R.string.d680_import_anyway) { _, _ -> Thread { installModel(uri, Result.success(Unit)) }.start() }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.cancel() }
            .setOnCancelListener {
                Tier3ModelInstaller.discardStaged(Tier3ModelStorage.modelDir(this))
                setBusy(false)
                refresh()
            }
            .show()
    }
    
    /** An unanswered question goes with the activity, and so must the large file it is about. */
    override fun onDestroy() {
        unexpectedModelDialog?.takeIf { it.isShowing }?.cancel()
        super.onDestroy()
    }
    
    /**
     * The second half of [importModel], on a background thread.
     *
     * @param uri the picked model file
     * @param staged whether its copy has succeeded
     */
    private fun installModel(uri: Uri, staged: Result<*>) {
        val result = staged.mapCatching { Tier3ModelImport.install(this, Tier3ModelInstaller.stagedFile(Tier3ModelStorage.modelDir(this))) }
        if (result.isSuccess) {
            BrowserDownloads.remove(this, DownloadSources.MODEL.url)
            DownloadFileSupport.deleteIfRecentlyCreated(this, uri, DownloadFileSupport.DELETE_MAX_AGE_MILLIS)
        }
        runOnUiThread {
            setBusy(false)
            result.fold({ showInstalled(it) }, { Toast.makeText(this, R.string.c06_model_import_failed, Toast.LENGTH_LONG).show() })
            refresh()
        }
    }
    
    private fun showInstalled(freedLegacyBytes: Long) {
        val message = if (freedLegacyBytes > 0) {
            getString(R.string.c06_model_imported_freed, formatMb(freedLegacyBytes))
        } else {
            getString(R.string.c06_model_imported)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
    
    /**
     * Validates the picked file before the long copy: the GGUF magic on the first bytes, and the
     * size sanity floor against the picker-reported size when the provider reports one (a missing
     * size report never blocks - the floor's job is rejecting garbage, not policing providers).
     *
     * @return (valid, reportedSizeBytes) - the size is the picker's own report, or null when none
     */
    private fun validatePickedFile(uri: Uri): Pair<Boolean, Long?> {
        return runCatching {
            var magicOk = false
            var reportedSize: Long? = null
            contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(Tier3ModelFiles.GGUF_MAGIC.length)
                var read = 0
                while (read < header.size) {
                    val n = input.read(header, read, header.size - read)
                    if (n < 0) {
                        break
                    }
                    read += n
                }
                magicOk = Tier3ModelFiles.isGguf(header.copyOf(read))
            } ?: return@runCatching false to null
            contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (index >= 0 && !cursor.isNull(index)) {
                        reportedSize = cursor.getLong(index)
                    }
                }
            }
            val sizeOk = reportedSize == null || Tier3ModelFiles.passesSizeSanity(reportedSize!!)
            (magicOk && sizeOk) to reportedSize
        }.getOrDefault(false to null)
    }
    
    private fun formatMb(bytes: Long): String {
        return String.format(Locale.getDefault(), "%.0f MB", bytes / (1024.0 * 1024.0))
    }
    
    /** D-701: the download is large, so a stray tap must not delete it. */
    private fun confirmRemove() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.d280_remove_confirm_title, getString(R.string.c06_model_title)))
            .setPositiveButton(R.string.d280_remove) { _, _ -> removeModel() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    
    private fun showMenu() {
        val download = ::download
        val remove = ::confirmRemove
        ActionMenu.show(menuButton, download.takeIf { bridgeName == null }, ::startImport, remove.takeIf { Tier3ModelStorage.isModelInstalled(this) })
    }
    
    private fun removeModel() {
        Tier3ModelInstaller.clear(Tier3ModelStorage.modelDir(this))
        BrowserDownloads.remove(this, DownloadSources.MODEL.url)
        Toast.makeText(this, R.string.c06_model_removed, Toast.LENGTH_SHORT).show()
        refresh()
    }
    
    private fun setBusy(value: Boolean) {
        busy = value
        setWizardNextEnabled(!value)
        refreshButtons()
    }
    
    override fun onResume() {
        super.onResume()
        // The bridge may have been installed or removed meanwhile.
        bridgeName = BridgeUi.installedName(this)
        BridgeUi.updateCards(this, bridgeName)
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
    
    private fun refresh() {
        val installed = Tier3ModelStorage.isModelInstalled(this)
        // D-641 finding 3: the file alone is not the truth - a model whose runtime build failed reads as
        // failed here (with the short error), never as a ready-looking "installed".
        val failure = if (installed) Tier3RuntimeState.failure(this) else null
        val legacyPresent = Tier3ModelFiles.isLegacyModelPresent(Tier3ModelStorage.modelDir(this))
        statusView.text = when {
            !installed && legacyPresent -> getString(R.string.c06_model_legacy_hint)
            !installed -> getString(R.string.c06_model_absent)
            failure != null -> getString(R.string.c06_model_runtime_failed) + "\n" + failure
            Tier3RuntimeState.isTooSlow(this) -> getString(R.string.d694_llm_too_slow)
            else -> getString(R.string.c06_model_present)
        }
        refreshButtons()
    }
    
    /** Has the installed model file read in the background if it is another one than before. */
    private fun readModelInfo(file: File) {
        val stamp = file.length() to file.lastModified()
        if (stamp == modelStamp) {
            return
        }
        modelStamp = stamp
        modelInfo = null
        Thread {
            val info = GgufInfo.read(file)
            runOnUiThread {
                if (stamp == modelStamp && !isDestroyed) {
                    modelInfo = info
                    refreshButtons()
                }
            }
        }.start()
    }
    
    /** D-714: name, size and memory use of the installed model, or of the one the app offers. */
    private fun showModel(installed: Boolean) {
        val file = Tier3ModelStorage.modelFile(this)
        if (installed) {
            readModelInfo(file)
        }
        val bytes = if (installed) file.length() else Tier3ModelFiles.EXPECTED_Q4_K_M_BYTES
        modelView.text = listOfNotNull(if (installed) modelInfo?.label else OFFERED_MODEL, formatMb(bytes)).joinToString(" · ")
        val gigabytes = String.format(Locale.getDefault(), "%.1f", bytes * MEMORY_FACTOR / (1024.0 * 1024.0 * 1024.0))
        memoryView.text = getString(R.string.d714_model_memory, gigabytes)
    }
    
    private fun refreshButtons() {
        val job = modelJob()
        if (busy) {
            statusView.setText(R.string.c06_model_importing)
        } else if (job != null) {
            statusView.text = BridgeUi.progress(this, job)
            BridgeUi.showProgress(progressBar, job)
        }
        val installed = Tier3ModelStorage.isModelInstalled(this)
        val failed = installed && Tier3RuntimeState.failure(this) != null
        if (failed && !busy && job == null) {
            statusView.setTextColor(getColor(R.color.suggestion_blacklist_confirm_text))
        } else {
            statusView.setTextColor(statusColors)
        }
        progressBar.isVisible = job != null
        modelView.isVisible = job == null
        val bridge = bridgeName != null
        // The bridge would only bring the same file again, unless the installed one does not work.
        val needed = !installed || failed
        val replaces = failed || Tier3ModelFiles.isLegacyModelPresent(Tier3ModelStorage.modelDir(this))
        val role = if (replaces) ButtonRole.UPDATE else ButtonRole.INSTALL
        val downloaded = needed && isDownloaded()
        getButton.isVisible = job != null || needed
        when {
            job != null -> ButtonRole.CANCEL.applyTo(getButton, getString(android.R.string.cancel))
            downloaded -> role.applyTo(getButton, getString(R.string.d280_import), R.drawable.ic_action_import)
            bridge -> role.applyTo(getButton, getString(R.string.d679_get, bridgeName))
            else -> role.applyTo(getButton, getString(R.string.d280_download), R.drawable.ic_action_download)
        }
        getButton.isEnabled = !busy && job?.phase != BridgeDownload.Phase.INSTALLING
        showModel(installed)
        if (downloaded) modelView.setText(R.string.d280_import)
        if (downloaded) modelView.setTextColor(getColor(R.color.link_text)) else modelView.setTextColor(statusColors)
        menuButton.isVisible = job == null
        menuButton.isEnabled = !busy
        // It speaks of the browser; with a bridge the card at the top tells what applies.
        findViewById<View>(R.id.tier3_privacy).isVisible = !bridge
    }
    
    companion object {
        
        /** The model at [DownloadSources.MODEL], named as its file names itself. */
        private const val OFFERED_MODEL = "Qwen3 0.6B Base Q4_K_M"
        
        /** The model file is mapped into memory; working memory of about 40 percent comes on top (165 MB measured, D-694). */
        private const val MEMORY_FACTOR = 1.4
        
        /** D-714: set by the settings page, which has just shown the introduction itself. */
        private const val EXTRA_FROM_SETTINGS = "de.froehlichmedia.adaptkey.settings.EXTRA_FROM_SETTINGS"
        
        /**
         * @param context any valid context
         *
         * @return the intent that opens this screen from the settings page of the mini-LLM
         */
        internal fun intentFromSettings(context: Context): Intent = Intent(context, Tier3ModelActivity::class.java).putExtra(EXTRA_FROM_SETTINGS, true)
        
        /**
         * @param context any valid context
         *
         * @return the explanation of the mini-LLM, with the word for amber in that colour (`<annotation style="amber">`)
         */
        internal fun details(context: Context): CharSequence {
            val text = SpannableString(context.getText(R.string.c06_model_details))
            for (mark in text.getSpans(0, text.length, Annotation::class.java).filter { it.value == "amber" }) {
                val start = text.getSpanStart(mark)
                val end = text.getSpanEnd(mark)
                text.setSpan(ForegroundColorSpan(context.getColor(R.color.suggestion_tier3_text)), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                text.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            return text
        }
        
        /**
         * D-433-followup: the mini-LLM's full value-proposition explanation, shown as a plain dialog rather
         * than a navigation to another screen (this is one self-contained block of text, not [FeatureCatalog]'s
         * own repeating list) - callable from [Tier3ModelPreference]'s own "Mehr erfahren" button directly in
         * the settings list, without ever opening this activity at all.
         */
        fun showDetailsDialog(context: Context) {
            AlertDialog.Builder(context)
                .setTitle(R.string.c06_model_details_title)
                .setMessage(details(context))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }
}
