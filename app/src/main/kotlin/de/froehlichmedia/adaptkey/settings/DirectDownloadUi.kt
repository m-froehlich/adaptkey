// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.text.format.Formatter
import android.util.TypedValue
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.download.DownloadException
import java.util.zip.ZipException

/**
 * Shared UI pieces of the online build's "Download & install" flow (language packs and the mini-LLM
 * screen): the user-facing error text per failure, the progress line, and the collapsible "Manual install"
 * disclosure row that holds the browser-download + import workaround. Unused in the offline build (its
 * [de.froehlichmedia.adaptkey.download.DirectDownloads.downloader] is null).
 */
object DirectDownloadUi {
    
    /**
     * The message for a failed direct download, or null when [error] is not a download/archive failure
     * (the caller then falls back to its own import-failure messages).
     */
    fun errorMessage(context: Context, error: Throwable?): String? {
        if (error is ZipException) {
            return context.getString(R.string.net_error_corrupt)
        }
        val download = error as? DownloadException ?: return null
        return when (download.reason) {
            DownloadException.Reason.NETWORK -> context.getString(R.string.net_error_network)
            DownloadException.Reason.HTTP -> context.getString(R.string.net_error_http, download.httpStatus)
            DownloadException.Reason.TOO_LARGE -> context.getString(R.string.net_error_too_large)
            DownloadException.Reason.CORRUPT -> context.getString(R.string.net_error_corrupt)
            DownloadException.Reason.INSECURE_URL -> context.getString(R.string.net_error_insecure)
            DownloadException.Reason.STORAGE -> context.getString(R.string.net_error_storage)
            DownloadException.Reason.CANCELLED -> context.getString(R.string.net_cancelled)
        }
    }
    
    /**
     * "Downloading … 12 MB / 50 MB" (or without the total when the server declared none, and just
     * "Downloading …" until the first bytes or a declared size arrive - never a bare "0 B").
     */
    fun progressText(context: Context, bytesRead: Long, totalBytes: Long): String {
        if (bytesRead <= 0 && totalBytes <= 0) {
            // Every locale puts the size placeholder last, so this is the plain "Downloading …".
            return context.getString(R.string.net_progress_unknown, "").trimEnd()
        }
        val read = Formatter.formatShortFileSize(context, bytesRead)
        return if (totalBytes > 0) {
            context.getString(R.string.net_progress, read, Formatter.formatShortFileSize(context, totalBytes))
        } else {
            context.getString(R.string.net_progress_unknown, read)
        }
    }
    
    /** Progress in percent (0..100), or -1 when the total is unknown. */
    fun percent(bytesRead: Long, totalBytes: Long): Int =
        if (totalBytes > 0) ((bytesRead * 100) / totalBytes).toInt().coerceIn(0, 100) else -1
    
    /**
     * The "Manual install" disclosure row (chevron + label, collapsed by default like a spoiler); tapping
     * it calls [onToggle]. The caller shows or hides the manual section itself.
     */
    fun manualToggle(context: Context, expanded: Boolean, onToggle: () -> Unit): TextView =
        TextView(context).apply {
            bindManualToggle(this, expanded)
            val padding = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, padding, 0, padding)
            val outValue = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
            setBackgroundResource(outValue.resourceId)
            isClickable = true
            isFocusable = true
            setOnClickListener { onToggle() }
        }
    
    /**
     * Asks before leaving a screen whose download is still running - leaving stops it. [onLeave] runs only
     * when the user confirms; "keep downloading" simply closes the dialog.
     */
    fun confirmLeaveDownload(context: Context, onLeave: () -> Unit) {
        AlertDialog.Builder(context)
            .setTitle(R.string.net_leave_title)
            .setMessage(R.string.net_leave_message)
            .setPositiveButton(R.string.net_leave_confirm) { _, _ -> onLeave() }
            .setNegativeButton(R.string.net_leave_keep, null)
            .show()
    }
    
    /** Updates an existing disclosure row's chevron and accessibility state. */
    fun bindManualToggle(view: TextView, expanded: Boolean) {
        val chevron = if (expanded) "▾" else "▸"
        val label = view.context.getString(R.string.net_manual_install)
        view.text = "$chevron  $label"
        // The chevron glyph is decoration; screen readers get the label plus the expanded/collapsed state.
        view.contentDescription = label
        ViewCompat.setStateDescription(
            view,
            view.context.getString(if (expanded) R.string.net_manual_expanded else R.string.net_manual_collapsed)
        )
    }
}
