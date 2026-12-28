// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download.bridge

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import de.froehlichmedia.downloadbridge.IDownload
import de.froehlichmedia.downloadbridge.IDownloadBridge
import de.froehlichmedia.downloadbridge.IDownloadCallback
import java.io.IOException
import java.util.concurrent.CountDownLatch

/**
 * D-679: one download through a download bridge, see contract/SPEC.md of Fetchling. Adapted from Fetchling's demo app.
 *
 * To be used once, on the main thread. The listener is called on the main thread as well.
 *
 * @param context a context for binding to the bridge
 * @param target where the file goes; what it contains already is not downloaded again
 * @param listener learns what happens
 */
class BridgeClient(private val context: Context, private val target: PartialFile, private val listener: Listener) {
    interface Listener {
        /** The bridge wants to ask the user. The activity has to open this now, see [open]. */
        fun onConfirmation(confirmation: PendingIntent)
        
        /**
         * @param size the number of bytes in the file by now
         * @param totalSize the size of the whole file, or -1 if unknown
         */
        fun onProgress(size: Long, totalSize: Long)
        
        /**
         * The last call.
         *
         * @param status STATUS_OK if the file is complete. Its contents still have to be checked: the bridge is not trusted.
         */
        fun onFinished(status: Int)
    }
    
    private val main = Handler(Looper.getMainLooper())
    private var download: IDownload? = null
    private var url = ""
    private var bound = false
    private var ended = false
    
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            // Android binds again by itself if the bridge crashed; the old request is lost then.
            if (ended || download != null) {
                return
            }
            try {
                download = IDownloadBridge.Stub.asInterface(service).fetch(url, target.size, callback)
            } catch (_: Exception) {
                // Not only RemoteException: Android passes some exceptions thrown by the bridge on, and it is not trusted.
                end(IDownloadBridge.STATUS_INTERNAL_ERROR)
            }
        }
        
        override fun onServiceDisconnected(name: ComponentName) = end(IDownloadBridge.STATUS_INTERNAL_ERROR)
        
        override fun onBindingDied(name: ComponentName) = end(IDownloadBridge.STATUS_INTERNAL_ERROR)
        
        override fun onNullBinding(name: ComponentName) = end(IDownloadBridge.STATUS_INTERNAL_ERROR)
    }
    
    /** Called by the bridge on Binder threads, one call after the other. */
    private val callback = object : IDownloadCallback.Stub() {
        /** Released when the stream has been read to its end. */
        private val drained = CountDownLatch(1)
        private var bytesRead = 0L
        private var started = false
        
        @Volatile
        private var failed = false
        
        override fun onConfirmationRequired(confirmation: PendingIntent) {
            main.post {
                if (!ended) {
                    listener.onConfirmation(confirmation)
                }
            }
        }
        
        override fun onStarted(stream: ParcelFileDescriptor, offset: Long, totalSize: Long) {
            if (started) {
                stream.close()
                return
            }
            started = true
            Thread {
                try {
                    ParcelFileDescriptor.AutoCloseInputStream(stream).use { input ->
                        bytesRead = target.append(input, offset) { size -> progress(size, totalSize) }
                    }
                } catch (_: IOException) {
                    failed = true
                }
                drained.countDown()
            }.start()
        }
        
        override fun onFinished(status: Int, bytesSent: Long) {
            // This may arrive before everything has been read. The end of the stream alone would not tell whether the file is
            // complete, and neither does the status without the number of bytes.
            Thread {
                if (started) {
                    drained.await()
                }
                val complete = started && !failed && bytesRead == bytesSent
                val result = if (status == IDownloadBridge.STATUS_OK && !complete) IDownloadBridge.STATUS_INTERNAL_ERROR else status
                main.post { end(result) }
            }.start()
        }
    }
    
    private var lastProgress = 0L
    
    private fun progress(size: Long, totalSize: Long) {
        val now = System.nanoTime()
        if (now - lastProgress > 100_000_000) {
            lastProgress = now
            main.post {
                if (!ended) {
                    listener.onProgress(size, totalSize)
                }
            }
        }
    }
    
    /**
     * Starts the download. To be called while an activity of the app is visible.
     *
     * @param bridge one of the results of [findBridges]
     * @param url the https address
     */
    fun start(bridge: ComponentName, url: String) {
        this.url = url
        bound = true
        val found = try {
            context.bindService(Intent(ACTION).setComponent(bridge), connection, Context.BIND_AUTO_CREATE)
        } catch (_: SecurityException) {
            false
        }
        if (!found) {
            end(IDownloadBridge.STATUS_INTERNAL_ERROR)
        }
    }
    
    /** Ends the download. What has arrived stays in the file, so that the next one can resume. */
    fun cancel() {
        try {
            download?.cancel()
        } catch (_: RemoteException) {
            // The bridge is gone, which is as good.
        }
        end(IDownloadBridge.STATUS_CANCELLED)
    }
    
    private fun end(status: Int) {
        if (ended) {
            return
        }
        ended = true
        target.stop()
        if (bound) {
            context.unbindService(connection)
            bound = false
        }
        listener.onFinished(status)
    }
    
    companion object {
        const val ACTION = "de.froehlichmedia.downloadbridge.action.FETCH"
        
        /**
         * Finds the installed bridges. If there are several, the user should choose. Needs the `queries` element in the manifest.
         *
         * @param context any context
         *
         * @return the services to bind to
         */
        @Suppress("DEPRECATION")
        fun findBridges(context: Context): List<ComponentName> {
            val intent = Intent(ACTION)
            val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                context.packageManager.queryIntentServices(intent, 0)
            }
            return services.map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        }
        
        /**
         * Opens the question of the bridge from a visible activity.
         *
         * From Android 14 on, the app has to agree explicitly that its own right to open windows is used for this. If Android blocks
         * the window nevertheless, there is no error, so the user must be able to cancel while waiting.
         *
         * @param activity the visible activity
         * @param confirmation what the bridge sent
         *
         * @return false if the question is outdated
         */
        fun open(activity: Activity, confirmation: PendingIntent): Boolean {
            val options = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // From SDK 36 on, MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE is the better choice.
                options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
            return try {
                activity.startIntentSender(confirmation.intentSender, null, 0, 0, 0, options.toBundle())
                true
            } catch (_: IntentSender.SendIntentException) {
                false
            }
        }
    }
}
