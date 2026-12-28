// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download.bridge

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * The part of a file that has arrived so far. The bridge stores nothing, so the client keeps it for resuming. Every download uses an
 * instance of its own, also for the same file.
 *
 * @param file where it is stored
 */
class PartialFile(private val file: File) {
    /** The number of bytes that are there already: the offset for the next request. */
    val size: Long get() = file.length()
    
    private var stopped = false
    
    /** Ends writing for good. When this returns, a late stream can no longer damage what the next download writes. */
    @Synchronized
    fun stop() {
        stopped = true
    }
    
    /** Runs [action] unless writing has been stopped. */
    @Synchronized
    private fun <T> unlessStopped(action: () -> T): T = if (stopped) throw IOException("stopped") else action()
    
    /**
     * Appends the stream of the bridge.
     *
     * @param stream the contents
     * @param offset the position at which they begin according to the bridge: either [size] or 0
     * @param onProgress receives the new size from time to time
     *
     * @return the number of bytes read
     *
     * @throws IOException if reading or writing fails, or if the offset fits neither
     */
    fun append(stream: InputStream, offset: Long, onProgress: (Long) -> Unit): Long {
        val output = unlessStopped {
            if (offset != 0L && offset != size) {
                throw IOException("unexpected offset $offset")
            }
            // With 0, the server sends the whole file again, and the old part is worthless.
            FileOutputStream(file, offset != 0L)
        }
        var count = 0L
        output.use {
            val buffer = ByteArray(64 * 1024)
            var read = stream.read(buffer)
            while (read >= 0) {
                unlessStopped { it.write(buffer, 0, read) }
                count += read
                onProgress(offset + count)
                read = stream.read(buffer)
            }
        }
        return count
    }
    
    /** @return the SHA-256 of the contents in hexadecimal digits */
    fun sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            generateSequence { input.read(buffer).takeIf { it >= 0 } }.forEach { digest.update(buffer, 0, it) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    
    fun delete() {
        file.delete()
    }
}
