// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * The direct "Download & install" contract of the online build. Only the interface lives in the shared
 * source set: the one implementation that actually touches the network exists solely in `src/online`, and
 * the offline build's [DirectDownloads.downloader] is null - so the offline APK contains no networking
 * code at all, and every screen falls back to its manual browser-download + file-picker import.
 */
interface Downloader {
    
    /**
     * Fetches [request] into [destination], blocking - always call it off the main thread. [destination]
     * only appears once the whole file has arrived and passed every check in [request] (the bytes are
     * streamed into a sibling `.part` file first and renamed at the end); on any failure nothing is left
     * behind.
     *
     * @param cancellation checked between chunks; the implementation also registers an abort hook on it so
     *        that a cancel ends a blocked connect or read at once ([DownloadException.Reason.CANCELLED])
     * @param progress called on the downloading thread after every chunk
     * @return [DownloadResult.Downloaded] with the server's validators of the file, or - only for a request
     *         with [DownloadRequest.conditional] validators - [DownloadResult.NotModified] when the server
     *         still serves that same file (nothing is downloaded, [destination] is not created)
     * @throws DownloadException for every expected failure (see [DownloadException.Reason])
     */
    fun download(request: DownloadRequest, destination: File, cancellation: DownloadCancellation, progress: DownloadProgress): DownloadResult
}

/** The outcome of a successful [Downloader.download]. */
sealed class DownloadResult {
    
    /** The file was fetched into the destination; [validators] are what the server sent with it. */
    class Downloaded(val validators: DownloadValidators) : DownloadResult()
    
    /** The server still serves the file described by [DownloadRequest.conditional] - nothing was downloaded. */
    object NotModified : DownloadResult()
}

/**
 * The HTTP validators a server sent with a file - remembered per installed file so that a later update check
 * can ask "changed since?" (`If-None-Match` / `If-Modified-Since`) instead of downloading the whole file again.
 *
 * @property etag the `ETag` header as sent (quotes and a `W/` prefix included), or null
 * @property lastModified the `Last-Modified` header as sent, or null
 * @property contentLength the declared length of the file, or -1 when unknown
 */
data class DownloadValidators(val etag: String?, val lastModified: String?, val contentLength: Long) {
    
    /** True when there is anything a conditional request can use. */
    val isUsable: Boolean
        get() = !etag.isNullOrBlank() || !lastModified.isNullOrBlank()
}

/**
 * The cancel signal of one download. [cancel] sets the flag the downloader checks between chunks and runs
 * the downloader's abort hook (closing the connection) on a short-lived thread of its own - so a connect or
 * read blocked on a slow network ends at once, and the main thread never touches the socket.
 */
class DownloadCancellation {
    
    private val cancelled = AtomicBoolean(false)
    private val abortHook = AtomicReference<(() -> Unit)?>(null)
    
    val isCancelled: Boolean
        get() = cancelled.get()
    
    fun cancel() {
        if (cancelled.compareAndSet(false, true)) {
            abortHook.get()?.let(::runAbort)
        }
    }
    
    /**
     * Sets (or with null, clears) the hook that aborts the transfer in progress. A hook set after [cancel]
     * already happened runs right away.
     */
    fun setAbortHook(hook: (() -> Unit)?) {
        abortHook.set(hook)
        if (hook != null && cancelled.get()) {
            runAbort(hook)
        }
    }
    
    private fun runAbort(hook: () -> Unit) {
        Thread({ runCatching(hook) }, "AdaptKey-download-abort").start()
    }
}

/** The suffix of the sibling file a [Downloader] streams into before the final rename. */
const val DOWNLOAD_PART_SUFFIX = ".part"

/**
 * One file to fetch and the integrity checks it must pass.
 *
 * @property url the https URL to start from (redirects are followed, but only to https)
 * @property maxBytes hard upper bound - a larger declared or received size aborts the download
 * @property expectedSize the exact size when known (pinned files), or null
 * @property expectedSha256 the lowercase hex SHA-256 when known (pinned files), or null
 * @property allowedHosts the hosts the start URL and every redirect may point to - an entry also admits its
 *           subdomains (`hf.co` admits `us.aws.cdn.hf.co`)
 * @property conditional the validators of the copy already installed, or null - makes the request
 *           conditional, so an unchanged file ends in [DownloadResult.NotModified] without a download
 */
class DownloadRequest(
    val url: String,
    val maxBytes: Long,
    val expectedSize: Long? = null,
    val expectedSha256: String? = null,
    val allowedHosts: Set<String>,
    val conditional: DownloadValidators? = null
)

/** Progress of a running download; [totalBytes] is -1 when the server did not declare a size. */
fun interface DownloadProgress {
    fun onProgress(bytesRead: Long, totalBytes: Long)
}

/**
 * A download failure the UI can explain - every case maps to its own user-facing message.
 *
 * @property reason what went wrong
 * @property httpStatus the HTTP status for [Reason.HTTP], else 0
 */
class DownloadException(
    val reason: Reason,
    message: String,
    val httpStatus: Int = 0,
    cause: Throwable? = null
) : IOException(message, cause) {
    
    enum class Reason {
        /** The start URL or a redirect target was not https, not an allowed host, or not a valid URL. */
        INSECURE_URL,
        /** No connection, DNS failure, timeout, TLS failure or a connection dropped mid-transfer. */
        NETWORK,
        /** The server answered with a non-success status (see [httpStatus]). */
        HTTP,
        /** The file is larger than [DownloadRequest.maxBytes]. */
        TOO_LARGE,
        /** Size or SHA-256 does not match the pinned value, or the archive is not readable. */
        CORRUPT,
        /** Not enough space, or the file could not be written. */
        STORAGE,
        /** The user cancelled. */
        CANCELLED
    }
}
