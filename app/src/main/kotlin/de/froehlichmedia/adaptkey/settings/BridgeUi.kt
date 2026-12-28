// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ComponentName
import android.text.format.Formatter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.bridge.BridgeClient
import de.froehlichmedia.adaptkey.download.bridge.BridgeDownload
import de.froehlichmedia.adaptkey.language.Language

/** D-679: what the pages for language packs and for the mini-LLM have in common when a download bridge is installed. */
internal object BridgeUi {
    
    /**
     * @param activity the visible page
     * @return the line that tells through which app the downloads run, or null without a bridge
     */
    fun note(activity: AppCompatActivity): String? {
        val bridges = BridgeClient.findBridges(activity)
        return if (bridges.isEmpty()) null else activity.getString(R.string.d679_note, bridges.joinToString(", ") { name(activity, it) })
    }
    
    private fun name(activity: AppCompatActivity, bridge: ComponentName): CharSequence = runCatching {
        activity.packageManager.run { getApplicationLabel(getApplicationInfo(bridge.packageName, 0)) }
    }.getOrDefault(bridge.packageName)
    
    /**
     * Starts a download, after the choice of the bridge if there are several.
     *
     * @param activity the visible page
     * @param language the language of the pack, or null for the mini-LLM
     * @param browser the way without a bridge, taken if the last one has been uninstalled meanwhile
     */
    fun get(activity: AppCompatActivity, language: Language?, browser: () -> Unit) {
        if (BridgeDownload.job != null) {
            Toast.makeText(activity, R.string.d679_busy, Toast.LENGTH_LONG).show()
            return
        }
        val bridges = BridgeClient.findBridges(activity)
        when (bridges.size) {
            0 -> browser()
            1 -> BridgeDownload.start(activity, language, bridges.single())
            else -> AlertDialog.Builder(activity)
                .setTitle(R.string.d679_choose)
                .setItems(bridges.map { name(activity, it) }.toTypedArray()) { _, index ->
                    BridgeDownload.start(activity, language, bridges[index])
                }
                .show()
        }
    }
    
    /** Opens the question of the bridge if there is one. */
    fun openConfirmation(activity: AppCompatActivity) {
        val confirmation = BridgeDownload.takeConfirmation() ?: return
        if (!BridgeClient.open(activity, confirmation)) {
            BridgeDownload.cancel()
        }
    }
    
    /** @return the state of the running download in words */
    fun progress(activity: AppCompatActivity, job: BridgeDownload.Job): String = when (job.phase) {
        BridgeDownload.Phase.WAITING -> activity.getString(R.string.d679_waiting)
        BridgeDownload.Phase.INSTALLING -> activity.getString(R.string.d679_installing)
        BridgeDownload.Phase.LOADING -> {
            val size = Formatter.formatFileSize(activity, job.size)
            if (job.totalSize > 0) "$size / ${Formatter.formatFileSize(activity, job.totalSize)}" else size
        }
    }
    
    /**
     * Tells why a download has failed, and offers the way through the browser.
     *
     * @param activity the visible page
     * @param failure the reason
     * @param retry starts it again
     * @param browser the way without a bridge
     */
    fun showFailure(activity: AppCompatActivity, failure: BridgeDownload.Failure, retry: () -> Unit, browser: () -> Unit) {
        val message = when (failure) {
            BridgeDownload.Failure.DECLINED -> R.string.d679_declined
            BridgeDownload.Failure.BLOCKED -> R.string.d679_blocked
            BridgeDownload.Failure.BUSY -> R.string.d679_busy
            BridgeDownload.Failure.INTERRUPTED -> R.string.d679_interrupted
            BridgeDownload.Failure.WRONG_CHECKSUM -> R.string.d679_wrong_checksum
            BridgeDownload.Failure.NOT_INSTALLED -> R.string.d280_import_failed
        }
        AlertDialog.Builder(activity)
            .setMessage(message)
            .setPositiveButton(R.string.d679_retry) { _, _ -> retry() }
            .setNeutralButton(R.string.d679_browser) { _, _ -> browser() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
