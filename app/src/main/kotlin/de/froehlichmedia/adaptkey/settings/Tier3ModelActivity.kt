// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.DownloadFileSupport
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelInstaller
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState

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
 * post-import cleanup is still shared by both screens). D-640: no extras on the picker intent - the
 * former Downloads hint is gone there too, the picker starts on its own Recent root (newest first).
 */
class Tier3ModelActivity : SettingsScreenActivity() {
    
    private lateinit var statusView: TextView
    private lateinit var downloadButton: Button
    private lateinit var downloadLargeButton: Button
    private lateinit var importButton: Button
    private lateinit var removeButton: Button
    private var busy = false
    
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
        downloadLargeButton = findViewById(R.id.tier3_download_large)
        importButton = findViewById(R.id.tier3_import)
        removeButton = findViewById(R.id.tier3_remove)
        
        downloadButton.setOnClickListener { openDownloadPage(MODEL_URL) }
        // D-641 finding 11: the larger SmolLM2-1.7B-Instruct variant - same interface, sharper model,
        // ~1.1 GB download and a slower decode; the import flow is shared unchanged.
        downloadLargeButton.setOnClickListener { openDownloadPage(MODEL_URL_LARGE) }
        importButton.setOnClickListener { startImport() }
        removeButton.setOnClickListener { removeModel() }
        
        refresh()
    }
    
    private fun openDownloadPage(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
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
            // D-640: no EXTRA_INITIAL_URI hint - see LanguagePacksActivity.startImport for the full
            // reasoning; the picker starts on its own Recent root (newest first), no extras pinned.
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
            // D-641 finding 5: a freshly imported model is the crash guard's own recovery path - the
            // generation history clears, granting one fresh trial regardless of past crashes.
            Tier3RuntimeState.clearGenerationHistory(this)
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
        downloadLargeButton.isEnabled = !value
        importButton.isEnabled = !value
        removeButton.isEnabled = !value
    }
    
    private fun refresh() {
        val installed = Tier3ModelStorage.isModelInstalled(this)
        // D-641 finding 3: the file alone is not the truth - a model whose runtime build failed reads as
        // failed here (with the short error), never as a ready-looking "installed".
        val failure = if (installed) Tier3RuntimeState.failure(this) else null
        statusView.text = when {
            !installed -> getString(R.string.c06_model_absent)
            failure != null -> getString(R.string.c06_model_runtime_failed) + "\n" + failure
            else -> getString(R.string.c06_model_present)
        }
        removeButton.isEnabled = installed && !busy
    }
    
    companion object {
        
        // Public, stable Hugging Face URL of the quantised SmolLM2-360M model graph (Apache-2.0).
        private const val MODEL_URL =
            "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct/resolve/main/onnx/model_q4f16.onnx?download=true"
        
        /**
         * D-641 finding 11: the larger sibling of the same export family (same tokenizer, same graph
         * interface) - ~4x the parameters for sharper continuations, ~1.1 GB download and a slower
         * decode. The session derives the architecture from the model itself, so the swap is just this
         * file.
         */
        private const val MODEL_URL_LARGE =
            "https://huggingface.co/HuggingFaceTB/SmolLM2-1.7B-Instruct/resolve/main/onnx/model_q4f16.onnx?download=true"
        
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
