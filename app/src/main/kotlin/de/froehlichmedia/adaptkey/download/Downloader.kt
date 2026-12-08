// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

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
     * @param cancelled polled between chunks; setting it aborts with [DownloadException.Reason.CANCELLED]
     * @param progress called on the downloading thread after every chunk
     * @throws DownloadException for every expected failure (see [DownloadException.Reason])
     */
    fun download(request: DownloadRequest, destination: File, cancelled: AtomicBoolean, progress: DownloadProgress)
}

/**
 * One file to fetch and the integrity checks it must pass.
 *
 * @property url the https URL to start from (redirects are followed, but only to https)
 * @property maxBytes hard upper bound - a larger declared or received size aborts the download
 * @property expectedSize the exact size when known (pinned files), or null
 * @property expectedSha256 the lowercase hex SHA-256 when known (pinned files), or null
 */
class DownloadRequest(
    val url: String,
    val maxBytes: Long,
    val expectedSize: Long? = null,
    val expectedSha256: String? = null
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
        /** The start URL or a redirect target was not https (or not a valid URL at all). */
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
