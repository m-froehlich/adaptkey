// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One "Download & install" run: downloads [request] into [destination] on a background thread, then hands
 * the verified file to [install] (still on that thread - the screen's own existing import code path) and
 * deletes [destination] again. Progress, the start of the install phase and the outcome are delivered on
 * the main thread to the currently attached [Listener]; a screen re-created mid-download (rotation)
 * re-attaches to the same job, and an outcome that arrives while no listener is attached is kept until the
 * next [attach]. Cancelling works during the download phase; the install phase always runs to completion.
 *
 * @param T the install step's result
 */
class DirectDownloadJob<T>(
    private val downloader: Downloader,
    private val request: DownloadRequest,
    private val destination: File,
    private val install: (File) -> T
) {
    
    /** Main-thread callbacks of a running job. */
    interface Listener<T> {
        fun onProgress(bytesRead: Long, totalBytes: Long)
        fun onInstalling()
        fun onFinished(result: Result<T>)
    }
    
    private val handler = Handler(Looper.getMainLooper())
    private val cancelled = AtomicBoolean(false)
    private var listener: Listener<T>? = null
    private var pendingResult: Result<T>? = null
    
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
    
    fun start() {
        EXECUTOR.execute { run() }
    }
    
    /** Requests cancellation; takes effect between chunks of the download phase. */
    fun cancel() {
        cancelled.set(true)
    }
    
    /** Sets (or with null, clears) the main-thread listener; delivers a result that arrived meanwhile. */
    fun attach(newListener: Listener<T>?) {
        listener = newListener
        val pending = pendingResult
        if (newListener != null && pending != null) {
            pendingResult = null
            newListener.onFinished(pending)
        }
    }
    
    private fun run() {
        val outcome = runCatching {
            downloader.download(request, destination, cancelled) { read, total ->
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
            if (cancelled.get()) {
                throw DownloadException(DownloadException.Reason.CANCELLED, "cancelled")
            }
            handler.post {
                installing = true
                listener?.onInstalling()
            }
            install(destination)
        }
        destination.delete()
        handler.post {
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
        
        /** One download at a time app-wide - the screens only ever start one anyway. */
        private val EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "AdaptKey-download").apply { isDaemon = true }
        }
    }
}
