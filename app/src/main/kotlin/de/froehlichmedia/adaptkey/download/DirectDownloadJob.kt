// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * One "Download & install" run: downloads [request] into [destination] on a background thread, then hands
 * the [DownloadResult] and the verified file to [install] (still on that thread - the screen's own existing
 * import code path) and deletes [destination] again. For [DownloadResult.NotModified] (a conditional request
 * whose file did not change) [destination] does not exist and [install] only records the outcome. Progress, the start of the install phase and the outcome are delivered on
 * the main thread to the currently attached [Listener]; a screen re-created mid-download (rotation)
 * re-attaches to the same job, and an outcome that arrives while no listener is attached is kept until the
 * next [attach] - unless the screen was left for good ([discard]). Cancelling works during the download
 * phase; the install phase always runs to completion.
 *
 * Only one job runs app-wide at a time ([isAnyRunning]): [start] refuses a second one, so a download on
 * one screen can never sit silently queued behind a download still running on the other.
 *
 * All public members are main-thread only.
 *
 * @param T the install step's result
 */
class DirectDownloadJob<T>(
    private val downloader: Downloader,
    private val request: DownloadRequest,
    private val destination: File,
    private val install: (DownloadResult, File) -> T
) {
    
    /** Main-thread callbacks of a running job. */
    interface Listener<T> {
        fun onProgress(bytesRead: Long, totalBytes: Long)
        fun onInstalling()
        fun onFinished(result: Result<T>)
    }
    
    private val handler = Handler(Looper.getMainLooper())
    private val cancellation = DownloadCancellation()
    private var listener: Listener<T>? = null
    private var pendingResult: Result<T>? = null
    private var discarded = false
    
    @Volatile
    private var lastProgressPost = 0L
    
    /** Bytes received so far (main-thread view). */
    var bytesRead: Long = 0L
        private set
    
    /** Declared total size, or -1 when unknown (main-thread view). */
    var totalBytes: Long = -1L
        private set
    
    /** True once the download is complete and the install step runs (cancel no longer possible). */
    var installing: Boolean = false
        private set
    
    /** True once [cancel] (or [discard]) was requested. */
    val isCancelled: Boolean
        get() = cancellation.isCancelled
    
    /**
     * Starts the job, unless another one is still running app-wide.
     *
     * @return false (and nothing started) when another job is still running
     */
    fun start(): Boolean {
        if (running != null) {
            return false
        }
        running = this
        EXECUTOR.execute { run() }
        return true
    }
    
    /** Requests cancellation; ends the download phase at once (the open connection is closed). */
    fun cancel() {
        cancellation.cancel()
    }
    
    /**
     * The screen was left for good: cancels the download phase and drops the outcome instead of keeping it
     * for a later [attach] (an install already under way still completes - just without a message).
     */
    fun discard() {
        discarded = true
        listener = null
        pendingResult = null
        cancellation.cancel()
    }
    
    /** Sets (or with null, clears) the main-thread listener; delivers a result that arrived meanwhile. */
    fun attach(newListener: Listener<T>?) {
        if (discarded) {
            return
        }
        listener = newListener
        val pending = pendingResult
        if (newListener != null && pending != null) {
            pendingResult = null
            newListener.onFinished(pending)
        }
    }
    
    private fun run() {
        // A download interrupted by a process death may have left its files behind.
        deleteLeftovers(destination)
        val outcome = runCatching {
            val downloaded = downloader.download(request, destination, cancellation) { read, total ->
                val now = SystemClock.uptimeMillis()
                if (now - lastProgressPost >= PROGRESS_INTERVAL_MILLIS || read == total) {
                    lastProgressPost = now
                    handler.post {
                        bytesRead = read
                        totalBytes = total
                        listener?.onProgress(read, total)
                    }
                }
            }
            if (cancellation.isCancelled) {
                throw DownloadException(DownloadException.Reason.CANCELLED, "cancelled")
            }
            if (downloaded is DownloadResult.Downloaded) {
                handler.post {
                    installing = true
                    listener?.onInstalling()
                }
            }
            install(downloaded, destination)
        }
        destination.delete()
        handler.post {
            if (running === this) {
                running = null
            }
            if (discarded) {
                return@post
            }
            val current = listener
            if (current != null) {
                current.onFinished(outcome)
            } else {
                pendingResult = outcome
            }
        }
    }
    
    companion object {
        
        private const val PROGRESS_INTERVAL_MILLIS = 200L
        
        private val EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "AdaptKey-download").apply { isDaemon = true }
        }
        
        /** The one job running app-wide (main-thread only). */
        private var running: DirectDownloadJob<*>? = null
        
        /** True while any direct download or its install step is still running (main-thread only). */
        fun isAnyRunning(): Boolean = running != null
        
        /**
         * Deletes [destination] and its `.part` sibling - what a download killed mid-way (process death)
         * leaves in the cache. Callers must make sure no job is running ([isAnyRunning]).
         */
        fun deleteLeftovers(destination: File) {
            destination.delete()
            File(destination.path + DOWNLOAD_PART_SUFFIX).delete()
        }
    }
}
