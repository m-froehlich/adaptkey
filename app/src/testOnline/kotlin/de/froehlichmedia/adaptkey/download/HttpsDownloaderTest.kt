// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.settings.Tier3ModelActivity
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** The online build's HTTPS downloader against fake connections - no real network. */
class HttpsDownloaderTest {
    
    @TempDir
    lateinit var dir: File
    
    private val body = ByteArray(10_000) { (it % 251).toByte() }
    private val bodySha256 = MessageDigest.getInstance("SHA-256").digest(body).joinToString("") { "%02x".format(it) }
    
    /** A scripted [HttpURLConnection]: status, headers, body and an optionally different declared length. */
    private class FakeConnection(
        url: URL,
        private val status: Int,
        private val headers: Map<String, String> = emptyMap(),
        private val payload: ByteArray = ByteArray(0),
        private val declaredLength: Long = payload.size.toLong(),
        private val failure: IOException? = null
    ) : HttpURLConnection(url) {
        var disconnected = false
        override fun connect() = Unit
        override fun disconnect() {
            disconnected = true
        }
        override fun usingProxy() = false
        override fun getResponseCode(): Int {
            failure?.let { throw it }
            return status
        }
        override fun getHeaderField(name: String?): String? = headers[name]
        override fun getContentLengthLong(): Long = declaredLength
        override fun getInputStream(): InputStream = ByteArrayInputStream(payload)
    }
    
    /** Serves [responses] in order and records every URL opened. */
    private class Script(vararg responses: (URL) -> FakeConnection) {
        private val queue = ArrayDeque(responses.toList())
        val opened = mutableListOf<String>()
        val connections = mutableListOf<FakeConnection>()
        fun open(url: URL): HttpURLConnection {
            opened += url.toString()
            return queue.removeFirst()(url).also { connections += it }
        }
    }
    
    private fun download(script: Script, request: DownloadRequest, cancelled: AtomicBoolean = AtomicBoolean(false)): File {
        val target = File(dir, "out.bin")
        HttpsDownloader(openConnection = script::open).download(request, target, cancelled) { _, _ -> }
        return target
    }
    
    private fun failure(script: Script, request: DownloadRequest, cancelled: AtomicBoolean = AtomicBoolean(false)): DownloadException {
        val error = assertThrows(DownloadException::class.java) { download(script, request, cancelled) }
        val leftovers = dir.listFiles()!!.map { it.name }
        assertTrue(leftovers.isEmpty(), "nothing may be left behind on failure, found $leftovers")
        return error
    }
    
    @Test
    fun `only absolute https URLs with a host are allowed`() {
        assertTrue(HttpsDownloader.isAllowedUrl("https://example.org/a.zip"))
        assertTrue(HttpsDownloader.isAllowedUrl("HTTPS://example.org/a.zip"))
        assertFalse(HttpsDownloader.isAllowedUrl("http://example.org/a.zip"))
        assertFalse(HttpsDownloader.isAllowedUrl("ftp://example.org/a.zip"))
        assertFalse(HttpsDownloader.isAllowedUrl("file:///sdcard/a.zip"))
        assertFalse(HttpsDownloader.isAllowedUrl("https://"))
        assertFalse(HttpsDownloader.isAllowedUrl("not a url"))
        assertFalse(HttpsDownloader.isAllowedUrl(""))
    }
    
    @Test
    fun `every shipped download URL is https`() {
        for (entry in LanguagePackCatalog.ENTRIES) {
            assertTrue(HttpsDownloader.isAllowedUrl(entry.downloadUrl), entry.downloadUrl)
        }
        assertTrue(HttpsDownloader.isAllowedUrl(Tier3ModelActivity.MODEL_DIRECT_URL))
        assertEquals(64, Tier3ModelActivity.MODEL_SHA256.length)
    }
    
    @Test
    fun `an http start URL is refused before any connection`() {
        val script = Script()
        val error = failure(script, DownloadRequest("http://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertTrue(script.opened.isEmpty())
    }
    
    @Test
    fun `a plain 200 response lands in the destination`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val file = download(script, DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertArrayEquals(body, file.readBytes())
        assertFalse(File(dir, "out.bin.part").exists())
        assertTrue(script.connections.single().disconnected)
    }
    
    @Test
    fun `https redirects are followed, relative ones too`() {
        val script = Script(
            { FakeConnection(it, 302, mapOf("Location" to "https://cdn.example.net/x/a.zip")) },
            { FakeConnection(it, 307, mapOf("Location" to "/y/a.zip")) },
            { FakeConnection(it, 200, payload = body) }
        )
        val file = download(script, DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertArrayEquals(body, file.readBytes())
        assertEquals(
            listOf("https://example.org/a.zip", "https://cdn.example.net/x/a.zip", "https://cdn.example.net/y/a.zip"),
            script.opened
        )
    }
    
    @Test
    fun `a redirect to http is refused`() {
        val script = Script({ FakeConnection(it, 301, mapOf("Location" to "http://example.org/a.zip")) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertEquals(1, script.opened.size)
    }
    
    @Test
    fun `endless redirects end with an HTTP failure`() {
        val hops = Array(10) { { url: URL -> FakeConnection(url, 302, mapOf("Location" to "https://example.org/next")) } }
        val error = failure(Script(*hops), DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
    }
    
    @Test
    fun `an HTTP error status is reported with its code`() {
        val error = failure(Script({ FakeConnection(it, 404) }), DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
        assertEquals(404, error.httpStatus)
    }
    
    @Test
    fun `no connection is a network failure`() {
        val script = Script({ FakeConnection(it, 200, failure = UnknownHostException("example.org")) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.NETWORK, error.reason)
    }
    
    @Test
    fun `a declared size above the limit is refused before reading`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", maxBytes = 9_999))
        assertEquals(DownloadException.Reason.TOO_LARGE, error.reason)
    }
    
    @Test
    fun `an undeclared body above the limit is cut off`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = -1) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", maxBytes = 5_000))
        assertEquals(DownloadException.Reason.TOO_LARGE, error.reason)
    }
    
    @Test
    fun `a body shorter than declared is an interrupted transfer`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = 20_000) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.NETWORK, error.reason)
    }
    
    @Test
    fun `a matching pinned size and checksum pass`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val request = DownloadRequest("https://example.org/m.onnx", body.size.toLong(), body.size.toLong(), bodySha256.uppercase())
        assertArrayEquals(body, download(script, request).readBytes())
    }
    
    @Test
    fun `a checksum mismatch is corrupt and leaves nothing behind`() {
        val tampered = body.copyOf().also { it[42] = (it[42] + 1).toByte() }
        val script = Script({ FakeConnection(it, 200, payload = tampered) })
        val request = DownloadRequest("https://example.org/m.onnx", 1_000_000, expectedSha256 = bodySha256)
        assertEquals(DownloadException.Reason.CORRUPT, failure(script, request).reason)
    }
    
    @Test
    fun `a size mismatch against the pinned size is corrupt`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = -1) })
        val request = DownloadRequest("https://example.org/m.onnx", 1_000_000, expectedSize = 12_345)
        assertEquals(DownloadException.Reason.CORRUPT, failure(script, request).reason)
    }
    
    @Test
    fun `cancelling aborts the transfer`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val error = failure(script, DownloadRequest("https://example.org/a.zip", 1_000_000), AtomicBoolean(true))
        assertEquals(DownloadException.Reason.CANCELLED, error.reason)
    }
    
    @Test
    fun `progress reports the running count against the declared total`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val seen = mutableListOf<Pair<Long, Long>>()
        HttpsDownloader(openConnection = script::open).download(
            DownloadRequest("https://example.org/a.zip", 1_000_000),
            File(dir, "out.bin"),
            AtomicBoolean(false)
        ) { read, total -> seen += read to total }
        assertEquals(body.size.toLong() to body.size.toLong(), seen.last())
    }
}
