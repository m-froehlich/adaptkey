// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.download.DownloadValidators
import java.io.File
import java.io.IOException
import java.util.Properties

/**
 * Online build: where an installed language pack came from - the download URL and the server's validators
 * (`ETag`, `Last-Modified`, length) of the archive it was installed from - so that "Download & update" can
 * ask the server "changed since?" and answer "already up to date" without downloading the whole archive.
 *
 * Stored as a small file inside the language's own pack folder, next to the pack files it describes: every
 * install ([LanguagePackInstaller.write], also a manual import) and every removal ([LanguagePackInstaller.clear])
 * deletes it, so it can never outlive or misdescribe the installed files. Only the direct download writes
 * it again after its install. It is not part of the app's settings backup export.
 */
object PackDownloadSource {
    
    /** The file name inside the language's pack folder. */
    const val FILE_NAME = "download-source.properties"
    
    private const val KEY_URL = "url"
    private const val KEY_ETAG = "etag"
    private const val KEY_LAST_MODIFIED = "last_modified"
    private const val KEY_LENGTH = "length"
    
    /**
     * The remembered validators of the archive [languageDir]'s pack was installed from, or null when there
     * are none (installed manually, before this existed, or from a different [url]).
     */
    fun read(languageDir: File, url: String): DownloadValidators? {
        val file = File(languageDir, FILE_NAME)
        if (!file.isFile) {
            return null
        }
        val properties = Properties()
        try {
            file.inputStream().use { properties.load(it) }
        } catch (_: IOException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (properties.getProperty(KEY_URL) != url) {
            return null
        }
        val validators = DownloadValidators(
            etag = properties.getProperty(KEY_ETAG),
            lastModified = properties.getProperty(KEY_LAST_MODIFIED),
            contentLength = properties.getProperty(KEY_LENGTH)?.toLongOrNull() ?: -1L
        )
        return validators.takeIf { it.isUsable }
    }
    
    /**
     * Remembers [validators] for the pack just installed into [languageDir] from [url]; validators a
     * conditional request cannot use are not stored (and a stale file is removed). Best-effort - a failure
     * only means the next update downloads in full.
     */
    fun write(languageDir: File, url: String, validators: DownloadValidators) {
        delete(languageDir)
        if (!validators.isUsable || !languageDir.isDirectory) {
            return
        }
        val properties = Properties()
        properties.setProperty(KEY_URL, url)
        validators.etag?.let { properties.setProperty(KEY_ETAG, it) }
        validators.lastModified?.let { properties.setProperty(KEY_LAST_MODIFIED, it) }
        properties.setProperty(KEY_LENGTH, validators.contentLength.toString())
        val file = File(languageDir, FILE_NAME)
        try {
            file.outputStream().use { properties.store(it, null) }
        } catch (_: IOException) {
            file.delete()
        }
    }
    
    /** Forgets the remembered source of [languageDir]'s pack. */
    fun delete(languageDir: File) {
        File(languageDir, FILE_NAME).delete()
    }
}
