// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL
import java.security.MessageDigest

/**
 * The online build's [Downloader]: plain [HttpURLConnection] (no extra dependency), https only - the start
 * URL and every redirect target must be https and on one of the request's [DownloadRequest.allowedHosts];
 * redirects are followed by hand (at most [maxRedirects]) so a downgrade to http or a detour to a foreign
 * host can never happen silently. A cancel closes the open connection, so it takes effect immediately. The body is streamed into `<destination>.part` while a
 * SHA-256 is computed on the fly; size limit, pinned size and pinned checksum are enforced before the
 * `.part` file is renamed into place.
 *
 * A request with [DownloadRequest.conditional] validators sends them as `If-None-Match` / `If-Modified-Since`
 * on every hop (the same https and host checks apply); a 304 - or a 200 whose strong `ETag` and length equal
 * the remembered ones (a server ignoring the condition) - ends in [DownloadResult.NotModified] without
 * reading the body.
 *
 * @param openConnection opens a connection for a URL - replaced by a fake in unit tests
 */
class HttpsDownloader(
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 30_000,
    private val maxRedirects: Int = 5
) : Downloader {
    
    override fun download(
        request: DownloadRequest,
        destination: File,
        cancellation: DownloadCancellation,
        progress: DownloadProgress
    ): DownloadResult {
        val conditional = request.conditional?.takeIf { it.isUsable }
        var url = requireAllowed(request.url, request.allowedHosts)
        var redirects = 0
        while (true) {
            checkCancelled(cancellation)
            val connection = try {
                openConnection(url)
            } catch (e: IOException) {
                throw networkFailure(e, cancellation)
            }
            cancellation.setAbortHook { connection.disconnect() }
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = connectTimeoutMillis
                connection.readTimeout = readTimeoutMillis
                connection.useCaches = false
                // No transparent gzip: the declared length must be the real file length.
                connection.setRequestProperty("Accept-Encoding", "identity")
                connection.setRequestProperty("User-Agent", "AdaptKey")
                if (conditional != null) {
                    conditional.etag?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("If-None-Match", it) }
                    conditional.lastModified?.takeIf { it.isNotBlank() }?.let {
                        connection.setRequestProperty("If-Modified-Since", it)
                    }
                }
                val status = try {
                    connection.responseCode
                } catch (e: IOException) {
                    throw networkFailure(e, cancellation)
                }
                when (status) {
                    in REDIRECT_STATUSES -> {
                        val location = connection.getHeaderField("Location")
                            ?: throw DownloadException(DownloadException.Reason.HTTP, "redirect without Location", status)
                        if (++redirects > maxRedirects) {
                            throw DownloadException(DownloadException.Reason.HTTP, "too many redirects", status)
                        }
                        url = requireAllowed(
                            try {
                                URL(url, location).toString()
                            } catch (e: MalformedURLException) {
                                throw DownloadException(DownloadException.Reason.INSECURE_URL, "bad redirect: $location", cause = e)
                            },
                            request.allowedHosts
                        )
                    }
                    HttpURLConnection.HTTP_NOT_MODIFIED -> {
                        if (conditional == null) {
                            throw DownloadException(DownloadException.Reason.HTTP, "HTTP $status", status)
                        }
                        return DownloadResult.NotModified
                    }
                    HttpURLConnection.HTTP_OK -> {
                        val validators = DownloadValidators(
                            etag = connection.getHeaderField("ETag"),
                            lastModified = connection.getHeaderField("Last-Modified"),
                            contentLength = connection.contentLengthLong
                        )
                        if (conditional != null && isSameFile(conditional, validators)) {
                            return DownloadResult.NotModified
                        }
                        receive(connection, request, destination, cancellation, progress)
                        return DownloadResult.Downloaded(validators)
                    }
                    else -> throw DownloadException(DownloadException.Reason.HTTP, "HTTP $status", status)
                }
            } finally {
                cancellation.setAbortHook(null)
                connection.disconnect()
            }
        }
    }
    
    private fun receive(
        connection: HttpURLConnection,
        request: DownloadRequest,
        destination: File,
        cancellation: DownloadCancellation,
        progress: DownloadProgress
    ) {
        val declared = connection.contentLengthLong
        if (declared > request.maxBytes) {
            throw DownloadException(DownloadException.Reason.TOO_LARGE, "declared $declared > ${request.maxBytes}")
        }
        val expectedSize = request.expectedSize
        if (expectedSize != null && declared >= 0 && declared != expectedSize) {
            throw DownloadException(DownloadException.Reason.CORRUPT, "declared size $declared, expected $expectedSize")
        }
        val total = if (declared >= 0) declared else expectedSize ?: -1L
        val part = File(destination.path + DOWNLOAD_PART_SUFFIX)
        destination.parentFile?.mkdirs()
        try {
            val input: InputStream = try {
                connection.inputStream
            } catch (e: IOException) {
                throw networkFailure(e, cancellation)
            }
            val sha256 = input.use { copyChecked(it, part, request.maxBytes, total, cancellation, progress) }
            // A cancel that closed the connection can also surface as a plain end of stream.
            checkCancelled(cancellation)
            val received = part.length()
            if (declared >= 0 && received != declared) {
                throw DownloadException(DownloadException.Reason.NETWORK, "connection closed after $received of $declared bytes")
            }
            if (expectedSize != null && received != expectedSize) {
                throw DownloadException(DownloadException.Reason.CORRUPT, "received $received bytes, expected $expectedSize")
            }
            val expectedSha256 = request.expectedSha256
            if (expectedSha256 != null && !sha256.equals(expectedSha256, ignoreCase = true)) {
                throw DownloadException(DownloadException.Reason.CORRUPT, "SHA-256 mismatch: $sha256")
            }
            destination.delete()
            if (!part.renameTo(destination)) {
                throw DownloadException(DownloadException.Reason.STORAGE, "cannot move download into place: $destination")
            }
        } catch (e: Throwable) {
            part.delete()
            throw e
        }
    }
    
    /** Streams [input] into [target], enforcing [maxBytes]; returns the lowercase hex SHA-256. */
    private fun copyChecked(
        input: InputStream,
        target: File,
        maxBytes: Long,
        total: Long,
        cancellation: DownloadCancellation,
        progress: DownloadProgress
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var read = 0L
        val output = try {
            FileOutputStream(target)
        } catch (e: IOException) {
            throw DownloadException(DownloadException.Reason.STORAGE, "cannot write $target", cause = e)
        }
        output.use { out ->
            while (true) {
                checkCancelled(cancellation)
                val n = try {
                    input.read(buffer)
                } catch (e: IOException) {
                    throw networkFailure(e, cancellation)
                }
                if (n < 0) {
                    break
                }
                read += n
                if (read > maxBytes) {
                    throw DownloadException(DownloadException.Reason.TOO_LARGE, "more than $maxBytes bytes")
                }
                digest.update(buffer, 0, n)
                try {
                    out.write(buffer, 0, n)
                } catch (e: IOException) {
                    throw DownloadException(DownloadException.Reason.STORAGE, "cannot write $target", cause = e)
                }
                progress.onProgress(read, total)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    
    private fun checkCancelled(cancellation: DownloadCancellation) {
        if (cancellation.isCancelled) {
            throw DownloadException(DownloadException.Reason.CANCELLED, "cancelled")
        }
    }
    
    /** An I/O failure - or, when the user cancelled (the abort hook closed the connection), the cancel. */
    private fun networkFailure(e: IOException, cancellation: DownloadCancellation): IOException = when {
        e is DownloadException -> e
        cancellation.isCancelled -> DownloadException(DownloadException.Reason.CANCELLED, "cancelled", cause = e)
        else -> DownloadException(DownloadException.Reason.NETWORK, e.toString(), cause = e)
    }
    
    companion object {
        
        private const val BUFFER_SIZE = 64 * 1024
        private val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
        
        /**
         * True when [current] describes the same file as the remembered [previous] although the server
         * answered 200 - only on a strong `ETag` match plus an equal, known length (a weak ETag or a mere
         * `Last-Modified` date is not enough to skip a download).
         */
        internal fun isSameFile(previous: DownloadValidators, current: DownloadValidators): Boolean {
            val etag = current.etag ?: return false
            return !etag.startsWith("W/") && etag == previous.etag &&
                current.contentLength >= 0 && current.contentLength == previous.contentLength
        }
        
        /** True when [url] parses as an absolute https URL with a host - the only kind ever fetched. */
        fun isAllowedUrl(url: String): Boolean = try {
            val parsed = URL(url)
            parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrEmpty()
        } catch (_: MalformedURLException) {
            false
        }
        
        /** True when [host] is one of [allowedHosts] or a subdomain of one (case-insensitive). */
        fun isAllowedHost(host: String, allowedHosts: Set<String>): Boolean {
            val normalized = host.lowercase().trimEnd('.')
            return allowedHosts.any { allowed ->
                val suffix = allowed.lowercase()
                normalized == suffix || normalized.endsWith(".$suffix")
            }
        }
        
        private fun requireAllowed(url: String, allowedHosts: Set<String>): URL {
            if (!isAllowedUrl(url)) {
                throw DownloadException(DownloadException.Reason.INSECURE_URL, "refusing non-https URL: $url")
            }
            val parsed = URL(url)
            if (!isAllowedHost(parsed.host, allowedHosts)) {
                throw DownloadException(DownloadException.Reason.INSECURE_URL, "refusing host ${parsed.host}")
            }
            return parsed
        }
    }
}
