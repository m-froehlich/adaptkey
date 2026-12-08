// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.DirectDownloadJob
import de.froehlichmedia.adaptkey.download.DirectDownloads
import de.froehlichmedia.adaptkey.download.DownloadFileSupport
import de.froehlichmedia.adaptkey.download.DownloadRequest
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelInstaller
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import java.io.File

/**
 * Model-import screen for the optional tier-3 mini-LLM (§9 / C-06).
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
 * post-import cleanup is still shared by both screens).
 *
 * Online build ([DirectDownloads.downloader] non-null): a prominent "Download & install" fetches the pinned
 * model file ([MODEL_DIRECT_URL], verified against [MODEL_SIZE_BYTES] and [MODEL_SHA256]) into the cache
 * and hands it to the same [Tier3ModelInstaller.install] the manual import uses; the browser-download +
 * import buttons move into a "Manual install" disclosure, collapsed by default. The offline build keeps the
 * screen as it was.
 */
class Tier3ModelActivity : SettingsScreenActivity() {
    
    private lateinit var statusView: TextView
    private lateinit var downloadButton: Button
    private lateinit var importButton: Button
    private lateinit var removeButton: Button
    private var busy = false
    
    /** Non-null only in the online build. */
    private val downloader = DirectDownloads.downloader
    private var manualExpanded = false
    private lateinit var directInstallButton: Button
    private lateinit var cancelButton: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var manualToggle: TextView
    private lateinit var manualSection: View
    
    private val downloadListener = object : DirectDownloadJob.Listener<Long> {
        override fun onProgress(bytesRead: Long, totalBytes: Long) = updateProgressViews()
        override fun onInstalling() {
            statusView.setText(R.string.c06_model_importing)
            updateProgressViews()
        }
        override fun onFinished(result: Result<Long>) {
            runningJob = null
            setBusy(false)
            val message = when {
                result.isSuccess -> getString(R.string.c06_model_imported)
                else -> DirectDownloadUi.errorMessage(this@Tier3ModelActivity, result.exceptionOrNull())
                    ?: getString(R.string.c06_model_import_failed)
            }
            Toast.makeText(this@Tier3ModelActivity, message, Toast.LENGTH_LONG).show()
            refresh()
        }
    }
    
    private val openDocument = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            setBusy(true)
            statusView.setText(R.string.c06_model_importing)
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
        downloadButton = findViewById(R.id.tier3_download)
        importButton = findViewById(R.id.tier3_import)
        removeButton = findViewById(R.id.tier3_remove)
        SettingsButtons.applyDestructive(removeButton)
        
        downloadButton.setOnClickListener { openDownloadPage() }
        importButton.setOnClickListener { startImport() }
        removeButton.setOnClickListener { removeModel() }
        
        if (downloader != null) {
            manualExpanded = savedInstanceState?.getBoolean(STATE_MANUAL_EXPANDED) ?: false
            setUpDirectDownload()
        }
        
        refresh()
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (downloader != null) {
            outState.putBoolean(STATE_MANUAL_EXPANDED, manualExpanded)
        }
    }
    
    /** Online build: shows the direct-download section and collapses the manual path behind its disclosure. */
    private fun setUpDirectDownload() {
        findViewById<TextView>(R.id.tier3_intro).setText(R.string.c06_model_intro_online)
        findViewById<TextView>(R.id.tier3_privacy).setText(R.string.c06_model_privacy_online)
        findViewById<View>(R.id.tier3_manual_hint).visibility = View.VISIBLE
        findViewById<View>(R.id.tier3_direct_section).visibility = View.VISIBLE
        directInstallButton = findViewById(R.id.tier3_direct_install)
        cancelButton = findViewById(R.id.tier3_cancel)
        progressBar = findViewById(R.id.tier3_progress)
        progressText = findViewById(R.id.tier3_progress_text)
        manualSection = findViewById(R.id.tier3_manual_section)
        val toggleTemplate = findViewById<TextView>(R.id.tier3_manual_toggle)
        // Replace the placeholder with the shared disclosure row (same look as the language-pack rows).
        val parent = toggleTemplate.parent as android.view.ViewGroup
        val index = parent.indexOfChild(toggleTemplate)
        parent.removeViewAt(index)
        manualToggle = DirectDownloadUi.manualToggle(this, manualExpanded) {
            manualExpanded = !manualExpanded
            applyManualExpanded()
        }
        parent.addView(manualToggle, index, toggleTemplate.layoutParams)
        applyManualExpanded()
        directInstallButton.setOnClickListener { startDirectDownload() }
        cancelButton.setOnClickListener {
            cancelButton.isEnabled = false
            runningJob?.cancel()
        }
        val job = runningJob
        if (job != null) {
            // A download started before a configuration change keeps running - re-attach to it.
            setBusy(true)
            job.attach(downloadListener)
        } else if (!DirectDownloadJob.isAnyRunning()) {
            // A download killed with the process leaves up to the model's full size in the cache.
            DirectDownloadJob.deleteLeftovers(File(cacheDir, DOWNLOADED_MODEL_FILE_NAME))
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val running = runningJob
                if (running != null && !running.installing && !running.isCancelled) {
                    // Leaving stops the download - ask first, the model is several minutes of download.
                    DirectDownloadUi.confirmLeaveDownload(this@Tier3ModelActivity) { finish() }
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
    }
    
    private fun applyManualExpanded() {
        DirectDownloadUi.bindManualToggle(manualToggle, manualExpanded)
        manualSection.visibility = if (manualExpanded) View.VISIBLE else View.GONE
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
            }
        }
    }
    
    /**
     * Online build: downloads the pinned model file over HTTPS (exact size + SHA-256 checked) into the
     * cache and installs it via [Tier3ModelInstaller.install] - the manual import's own installer.
     */
    private fun startDirectDownload() {
        val activeDownloader = downloader ?: return
        if (busy) {
            return
        }
        // The download lands in the cache and is then copied into the model directory, so both copies
        // briefly coexist.
        if (cacheDir.usableSpace < MODEL_SIZE_BYTES * 2 + STORAGE_RESERVE_BYTES) {
            Toast.makeText(this, R.string.net_error_storage, Toast.LENGTH_LONG).show()
            return
        }
        val modelDir = Tier3ModelStorage.modelDir(this)
        val job = DirectDownloadJob(
            activeDownloader,
            DownloadRequest(MODEL_DIRECT_URL, MODEL_SIZE_BYTES, MODEL_SIZE_BYTES, MODEL_SHA256, MODEL_DOWNLOAD_HOSTS),
            File(cacheDir, DOWNLOADED_MODEL_FILE_NAME)
        ) { _, file -> file.inputStream().use { Tier3ModelInstaller.install(it, modelDir) } }
        if (!job.start()) {
            // A language-pack download is still running (one download at a time).
            Toast.makeText(this, R.string.net_busy_other, Toast.LENGTH_LONG).show()
            return
        }
        runningJob = job
        job.attach(downloadListener)
        setBusy(true)
    }
    
    private fun updateProgressViews() {
        val job = runningJob ?: return
        if (job.installing) {
            progressBar.isIndeterminate = true
            progressText.setText(R.string.net_installing)
            cancelButton.isEnabled = false
            return
        }
        val percent = DirectDownloadUi.percent(job.bytesRead, job.totalBytes)
        progressBar.isIndeterminate = percent < 0
        if (percent >= 0) {
            progressBar.progress = percent
        }
        progressText.text = DirectDownloadUi.progressText(this, job.bytesRead, job.totalBytes)
    }
    
    private fun openDownloadPage() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(MODEL_URL))
        try {
            startActivity(intent)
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
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, DownloadFileSupport.downloadsInitialUriHint())
        }
        openDocument.launch(intent)
    }
    
    /**
     * D-386/D-413: now called already on the picker callback's own background thread (never spawns its
     * own), and deletes the picked model file afterward when it is recent enough ([DownloadFileSupport.
     * deleteIfRecentlyCreated]).
     *
     * @param uri the picked model file to import
     */
    private fun importModel(uri: Uri) {
        val result = runCatching {
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "cannot open $uri" }
                Tier3ModelInstaller.install(input, Tier3ModelStorage.modelDir(this))
            }
        }
        if (result.isSuccess) {
            DownloadFileSupport.deleteIfRecentlyCreated(this, uri, DownloadFileSupport.DELETE_MAX_AGE_MILLIS)
        }
        runOnUiThread {
            setBusy(false)
            val message = if (result.isSuccess) R.string.c06_model_imported else R.string.c06_model_import_failed
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            refresh()
        }
    }
    
    private fun removeModel() {
        Tier3ModelInstaller.clear(Tier3ModelStorage.modelDir(this))
        Toast.makeText(this, R.string.c06_model_removed, Toast.LENGTH_SHORT).show()
        refresh()
    }
    
    private fun setBusy(value: Boolean) {
        busy = value
        downloadButton.isEnabled = !value
        importButton.isEnabled = !value
        removeButton.isEnabled = !value
        if (downloader != null) {
            val downloading = value && runningJob != null
            directInstallButton.isEnabled = !value
            directInstallButton.visibility = if (downloading) View.GONE else View.VISIBLE
            progressBar.visibility = if (downloading) View.VISIBLE else View.GONE
            progressText.visibility = if (downloading) View.VISIBLE else View.GONE
            cancelButton.visibility = if (downloading) View.VISIBLE else View.GONE
            cancelButton.isEnabled = downloading && runningJob?.isCancelled != true
            if (downloading) {
                updateProgressViews()
            }
        }
    }
    
    private fun refresh() {
        val installed = Tier3ModelStorage.isModelInstalled(this)
        statusView.text = getString(if (installed) R.string.c06_model_present else R.string.c06_model_absent)
        removeButton.isEnabled = installed && !busy
        if (downloader != null) {
            if (runningJob?.installing == true) {
                statusView.setText(R.string.c06_model_importing)
            }
            directInstallButton.setText(if (installed) R.string.net_direct_reinstall else R.string.net_direct_install)
        }
    }
    
    companion object {
        
        // Public, stable Hugging Face URL of the quantised SmolLM2-360M model graph (Apache-2.0).
        private const val MODEL_URL =
            "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct/resolve/main/onnx/model_q4f16.onnx?download=true"
        
        /**
         * Online build: the same model file as [MODEL_URL], but pinned to one repository revision, so the
         * size and checksum below stay valid even if the upstream `main` branch changes.
         */
        internal const val MODEL_DIRECT_URL =
            "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct/resolve/" +
                "a10cc1512eabd3dde888204e902eca88bddb4951/onnx/model_q4f16.onnx"
        
        /** Exact size of the pinned model file (verified 2026-12-08). */
        internal const val MODEL_SIZE_BYTES = 272_737_275L
        
        /** SHA-256 of the pinned model file (verified 2026-12-08; equals Hugging Face's LFS object id). */
        internal const val MODEL_SHA256 = "cc63370efc2aca6d5307518b85162777132cc5b8d68eeb8154ea9b5fce09ad46"
        
        /**
         * Online build: the hosts the model download (start URL and every redirect) may use - Hugging Face
         * itself and its CDN (`us.aws.cdn.hf.co`, `cas-bridge.xethub.hf.co`, ...).
         */
        internal val MODEL_DOWNLOAD_HOSTS = setOf("huggingface.co", "hf.co")
        
        /** Online build: the saved-state key of the "Manual install" disclosure. */
        private const val STATE_MANUAL_EXPANDED = "manual_expanded"
        
        /** Free space kept on top of the two model copies before a direct download may start. */
        private const val STORAGE_RESERVE_BYTES = 50L * 1024 * 1024
        
        /** Online build: the cache file the direct download lands in before it is installed. */
        private const val DOWNLOADED_MODEL_FILE_NAME = "model-download.onnx"
        
        /**
         * Online build: the one running direct download, kept in the companion so a screen re-created by a
         * configuration change re-attaches instead of losing the progress.
         */
        private var runningJob: DirectDownloadJob<Long>? = null
        
        /**
         * D-433-followup: the mini-LLM's full value-proposition explanation, shown as a plain dialog rather
         * than a navigation to another screen (this is one self-contained block of text, not [FeatureCatalog]'s
         * own repeating list) - callable from [Tier3ModelPreference]'s own "Mehr erfahren" button directly in
         * the settings list, without ever opening this activity at all.
         */
        fun showDetailsDialog(context: Context) {
            AlertDialog.Builder(context)
                .setTitle(R.string.c06_model_details_title)
                .setMessage(R.string.c06_model_details)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }
}
