// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executor

/**
 * D-676: holds the clipboard history and keeps it in a file. Its place is [Context.getNoBackupFilesDir], because Android's own backup takes
 * shared preferences and ordinary files along, and copied texts must not leave the device. Neither does AdaptKey's own export know it.
 *
 * To be used from one thread; only the writing is handed to [writer].
 *
 * @param file where the history is kept
 * @param writer runs the file accesses one after the other
 * @param clock the current time in epoch milliseconds
 */
class ClipboardHistoryStore(private val file: File, private val writer: Executor, private val clock: () -> Long = System::currentTimeMillis) {
    
    private var retention: ClipboardRetention? = null
    private var isConfigured = false
    
    /** The remembered clips in display order. */
    var entries: List<ClipEntry> = emptyList()
        private set
    
    val isEnabled: Boolean
        get() = retention != null
    
    /**
     * Adopts the setting. Switching off forgets everything at once, also what is on disk; keeping clips for the session only takes the
     * file away and leaves the clips in memory.
     *
     * @param next how long to keep clips, or null if the history is switched off
     */
    fun configure(next: ClipboardRetention?) {
        val previous = retention
        if (isConfigured && next == previous) {
            purge()
            return
        }
        isConfigured = true
        retention = next
        if (next == null) {
            entries = emptyList()
            // Also at the first call: the history may have been switched off while no keyboard was running.
            writer.execute { delete(file) }
            return
        }
        if (next.durationMs == null) {
            writer.execute { delete(file) }
            return
        }
        if (previous == null) {
            entries = read()
            purge()
        } else {
            entries = ClipboardHistory.purge(entries, next, clock())
            write()
        }
    }
    
    /** Drops what has expired. */
    fun purge() {
        retention?.let { change(ClipboardHistory.purge(entries, it, clock())) }
    }
    
    /** Remembers a copied text, unless the history is switched off. */
    fun capture(text: String) {
        val kept = retention ?: return
        val now = clock()
        change(ClipboardHistory.capture(ClipboardHistory.purge(entries, kept, now), text, now))
    }
    
    /** @return false if no further clip can be pinned */
    fun pin(text: String): Boolean {
        change(ClipboardHistory.pin(entries, text, clock()) ?: return false)
        return true
    }
    
    fun unpin(text: String) = change(ClipboardHistory.unpin(entries, text, clock()))
    
    fun remove(text: String) = change(ClipboardHistory.remove(entries, text))
    
    /** Forgets all clips except the pinned ones. */
    fun clearUnpinned() = change(ClipboardHistory.clearUnpinned(entries))
    
    private fun change(next: List<ClipEntry>) {
        if (next != entries) {
            entries = next
            write()
        }
    }
    
    private fun write() {
        if (retention?.durationMs == null) {
            return
        }
        val snapshot = entries
        writer.execute {
            if (snapshot.isEmpty()) {
                delete(file)
            } else {
                // The old file stays until the new one is complete.
                runCatching {
                    val next = temporary(file)
                    FileOutputStream(next).use { stream ->
                        stream.write(encode(snapshot).toByteArray())
                        stream.fd.sync()
                    }
                    Files.move(next.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                }
            }
        }
    }
    
    /** An unreadable file counts as empty. */
    private fun read(): List<ClipEntry> = runCatching { decode(file.readText()) }.getOrDefault(emptyList())
    
    companion object {
        
        private const val FILE_NAME = "clipboard_history.json"
        private const val TEXT = "text"
        private const val CAPTURED_AT = "capturedAt"
        private const val PINNED_AT = "pinnedAt"
        
        fun file(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)
        
        /** Deletes the stored history. The settings use it, because the keyboard need not be running when the history is switched off. */
        fun deleteFile(context: Context) = delete(file(context))
        
        private fun temporary(file: File) = File(file.path + ".new")
        
        private fun delete(file: File) {
            file.delete()
            temporary(file).delete()
        }
        
        private fun encode(entries: List<ClipEntry>): String {
            val array = JSONArray()
            for (entry in entries) {
                array.put(JSONObject().put(TEXT, entry.text).put(CAPTURED_AT, entry.capturedAt).putOpt(PINNED_AT, entry.pinnedAt))
            }
            return array.toString()
        }
        
        private fun decode(json: String): List<ClipEntry> {
            val array = JSONArray(json)
            return ClipboardHistory.normalise((0 until array.length()).mapNotNull { index ->
                val entry = array.optJSONObject(index) ?: return@mapNotNull null
                val text = entry.optString(TEXT).ifEmpty { return@mapNotNull null }
                ClipEntry(text, entry.optLong(CAPTURED_AT), if (entry.has(PINNED_AT)) entry.optLong(PINNED_AT) else null)
            })
        }
    }
}
