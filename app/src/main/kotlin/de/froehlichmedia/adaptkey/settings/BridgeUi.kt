// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.text.format.Formatter
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.DownloadSources
import de.froehlichmedia.adaptkey.download.bridge.BridgeClient
import de.froehlichmedia.adaptkey.download.bridge.BridgeDownload
import de.froehlichmedia.adaptkey.language.Language

/** D-679: what the pages for language packs and for the mini-LLM have in common when a download bridge is installed or could be. */
internal object BridgeUi {
    
    private const val PREFS = "download_bridge"
    private const val KEY_HINT_DECLINED = "hint_declined"
    
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    
    /**
     * Opens the page of Fetchling in F-Droid or in the browser.
     *
     * @param context the visible page
     */
    fun openFetchlingPage(context: Context) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DownloadSources.FETCHLING_PAGE)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.d280_no_browser, Toast.LENGTH_LONG).show()
        }
    }
    
    /**
     * Shows the card that fits: with a bridge the one that tells who downloads (D-701), otherwise the one that points to Fetchling,
     * unless the user has declined that on either page.
     *
     * @param activity the visible page, whose layout includes `view_bridge_hint` and `view_bridge_info`
     * @param bridgeName the result of [installedName]
     */
    fun updateCards(activity: AppCompatActivity, bridgeName: String?) {
        activity.findViewById<View>(R.id.bridge_info).isVisible = bridgeName != null
        if (bridgeName != null) {
            activity.findViewById<TextView>(R.id.bridge_info_title).text = activity.getString(R.string.d701_info_title, bridgeName)
        }
        val hint = activity.findViewById<View>(R.id.bridge_hint)
        hint.isVisible = bridgeName == null && !prefs(activity).getBoolean(KEY_HINT_DECLINED, false)
        activity.findViewById<View>(R.id.bridge_hint_view).setOnClickListener { openFetchlingPage(activity) }
        activity.findViewById<View>(R.id.bridge_hint_decline).setOnClickListener {
            prefs(activity).edit().putBoolean(KEY_HINT_DECLINED, true).apply()
            hint.isVisible = false
        }
    }
    
    /**
     * @param activity the visible page
     * @return the name of the app the downloads run through, several names if there is a choice, or null without a bridge
     */
    fun installedName(activity: AppCompatActivity): String? {
        val bridges = BridgeClient.findBridges(activity)
        return if (bridges.isEmpty()) null else bridges.joinToString(" / ") { name(activity, it) }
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
     * Shows the progress of the running download in a bar, without an end while it is unknown.
     *
     * @param bar the bar below the words of [progress]
     * @param job the running download
     */
    fun showProgress(bar: ProgressBar, job: BridgeDownload.Job) {
        val color = ColorStateList.valueOf(bar.context.getColor(R.color.install_icon))
        bar.progressTintList = color
        bar.indeterminateTintList = color
        bar.isIndeterminate = job.phase != BridgeDownload.Phase.LOADING || job.totalSize <= 0
        if (!bar.isIndeterminate) {
            bar.max = 1000
            bar.progress = (job.size * 1000 / job.totalSize).toInt()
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
