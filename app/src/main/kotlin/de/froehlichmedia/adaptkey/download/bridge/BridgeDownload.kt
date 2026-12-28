// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download.bridge

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.util.Log
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.dictionary.LanguagePackImport
import de.froehlichmedia.adaptkey.download.DownloadSources
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelImport
import de.froehlichmedia.downloadbridge.IDownloadBridge
import java.io.File

/**
 * D-679: gets a language pack or the mini-LLM through a download bridge and installs it. One download at a time.
 *
 * It belongs to the process and not to a page, so rotating or leaving the page does not end it. The visible page registers as
 * [observer] and reads the state from here. Everything is to be called on the main thread.
 *
 * The bridge is not trusted: only a file with the checksum from [DownloadSources] is installed.
 */
object BridgeDownload {
    
    enum class Phase { WAITING, LOADING, INSTALLING }
    
    enum class Failure { DECLINED, BLOCKED, BUSY, INTERRUPTED, WRONG_CHECKSUM, NOT_INSTALLED }
    
    /**
     * A running download.
     *
     * @property language the language of the pack, or null for the mini-LLM
     * @property size the number of bytes that have arrived
     * @property totalSize the size of the whole file, or -1 if unknown
     */
    class Job internal constructor(val language: Language?, internal val bridge: ComponentName) {
        internal val source = if (language == null) DownloadSources.MODEL else DownloadSources.PACKS.getValue(language)
        internal var client: BridgeClient? = null
        internal var restarted = false
        var phase = Phase.WAITING
            internal set
        var size = 0L
            internal set
        var totalSize = -1L
            internal set
    }
    
    /**
     * How a download has ended.
     *
     * @property failure null if the file was installed
     * @property pack what was done with the language pack
     * @property freedBytes the size of the old model file that was removed
     */
    class Outcome internal constructor(
        val language: Language?,
        val failure: Failure?,
        val pack: LanguagePackImport.Outcome? = null,
        val freedBytes: Long = 0
    )
    
    /** The visible page. It is called after every change. */
    var observer: (() -> Unit)? = null
    
    var job: Job? = null
        private set
    
    private var confirmation: PendingIntent? = null
    private var outcome: Outcome? = null
    
    /** @return the question of the bridge that the visible page has to open now, or null; handed out once */
    fun takeConfirmation(): PendingIntent? = confirmation.also { confirmation = null }
    
    /**
     * @param forModel whether the page is the one of the mini-LLM
     * @return the result that the page has to show now, or null; handed out once
     */
    fun takeOutcome(forModel: Boolean): Outcome? {
        val result = outcome?.takeIf { (it.language == null) == forModel } ?: return null
        outcome = null
        return result
    }
    
    /**
     * Starts or resumes a download, unless one is running. An activity has to be visible.
     *
     * @param context any valid context
     * @param language the language of the pack, or null for the mini-LLM
     * @param bridge one of the results of [BridgeClient.findBridges]
     */
    fun start(context: Context, language: Language?, bridge: ComponentName) {
        if (job != null) {
            return
        }
        deleteOldParts(context)
        outcome = null
        val started = Job(language, bridge)
        job = started
        request(context.applicationContext, started)
        observer?.invoke()
    }
    
    /** Ends the download. What has arrived is kept for the next attempt. */
    fun cancel() {
        job?.client?.cancel()
    }
    
    /** The parts are named after the checksum, so a new app version never resumes the part of another file. */
    private fun part(context: Context, source: DownloadSources.Download): File =
        File(directory(context).apply { mkdirs() }, requireNotNull(source.sha256))
    
    private fun directory(context: Context) = File(context.noBackupFilesDir, "downloads")
    
    /**
     * Deletes parts that no download needs any more or that nobody has resumed for a week.
     *
     * @param context any valid context
     */
    fun deleteOldParts(context: Context) {
        if (job != null) {
            return
        }
        val wanted = (DownloadSources.PACKS.values + DownloadSources.MODEL).mapNotNull { it.sha256 }.toSet()
        val limit = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L
        directory(context).listFiles().orEmpty().filter { it.name !in wanted || it.lastModified() < limit }.forEach { it.delete() }
    }
    
    private fun request(context: Context, current: Job) {
        val file = part(context, current.source)
        current.phase = Phase.WAITING
        val client = BridgeClient(context, PartialFile(file), object : BridgeClient.Listener {
            override fun onConfirmation(confirmation: PendingIntent) {
                this@BridgeDownload.confirmation = confirmation
                observer?.invoke()
            }
            
            override fun onProgress(size: Long, totalSize: Long) {
                current.phase = Phase.LOADING
                current.size = size
                current.totalSize = totalSize
                observer?.invoke()
            }
            
            override fun onFinished(status: Int) {
                confirmation = null
                Log.i(TAG, "bridge status=$status bytes=${file.length()} of ${current.source.url}")
                finished(context, current, file, status)
            }
        })
        current.client = client
        client.start(current.bridge, current.source.url)
    }
    
    private fun finished(context: Context, current: Job, file: File, status: Int) {
        when (status) {
            IDownloadBridge.STATUS_CANCELLED -> end(null)
            IDownloadBridge.STATUS_DECLINED -> fail(current, Failure.DECLINED)
            IDownloadBridge.STATUS_BLOCKED -> fail(current, Failure.BLOCKED)
            IDownloadBridge.STATUS_BUSY -> fail(current, Failure.BUSY)
            // With an invalid offset, the file may be complete already: the process ended before it was installed.
            IDownloadBridge.STATUS_OK, IDownloadBridge.STATUS_INVALID_OFFSET -> {
                current.phase = Phase.INSTALLING
                observer?.invoke()
                Thread { install(context, current, file, status == IDownloadBridge.STATUS_INVALID_OFFSET) }.start()
            }
            else -> fail(current, Failure.INTERRUPTED)
        }
    }
    
    /** Runs on a background thread. */
    private fun install(context: Context, current: Job, file: File, invalidOffset: Boolean) {
        val main = Handler(context.mainLooper)
        val expected = runCatching { current.source.sha256 == PartialFile(file).sha256() }.getOrDefault(false)
        if (!expected) {
            file.delete()
            main.post {
                if (invalidOffset && !current.restarted) {
                    current.restarted = true
                    request(context, current)
                    observer?.invoke()
                } else {
                    fail(current, Failure.WRONG_CHECKSUM)
                }
            }
            return
        }
        val result = runCatching {
            if (current.language == null) {
                Outcome(null, null, freedBytes = Tier3ModelImport.install(context, file))
            } else {
                val entry = requireNotNull(LanguagePackCatalog.entryFor(current.language))
                Outcome(current.language, null, LanguagePackImport.run(context, file, entry))
            }
        }
        result.exceptionOrNull()?.let { Log.w(TAG, "installing failed", it) }
        file.delete()
        main.post { end(result.getOrDefault(Outcome(current.language, Failure.NOT_INSTALLED))) }
    }
    
    private fun fail(current: Job, failure: Failure) = end(Outcome(current.language, failure))
    
    private fun end(result: Outcome?) {
        job = null
        outcome = result
        observer?.invoke()
    }
    
    private const val TAG = "AdaptKeyBridge"
}
