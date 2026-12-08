// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.settings.LanguagePacksActivity
import de.froehlichmedia.adaptkey.settings.Tier3ModelActivity
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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
        private val failure: IOException? = null,
        private val stream: ((FakeConnection) -> InputStream)? = null
    ) : HttpURLConnection(url) {
        @Volatile
        var disconnected = false
        val disconnectedSignal = CountDownLatch(1)
        override fun connect() = Unit
        override fun disconnect() {
            disconnected = true
            disconnectedSignal.countDown()
        }
        override fun usingProxy() = false
        override fun getResponseCode(): Int {
            failure?.let { throw it }
            return status
        }
        override fun getHeaderField(name: String?): String? = headers[name]
        override fun getContentLengthLong(): Long = declaredLength
        override fun getInputStream(): InputStream = stream?.invoke(this) ?: ByteArrayInputStream(payload)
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
    
    /** The hosts every test request may use (start URL and redirects). */
    private val testHosts = setOf("example.org", "example.net")
    
    private fun request(
        url: String,
        maxBytes: Long,
        expectedSize: Long? = null,
        expectedSha256: String? = null,
        allowedHosts: Set<String> = testHosts
    ) = DownloadRequest(url, maxBytes, expectedSize, expectedSha256, allowedHosts)
    
    private fun download(script: Script, request: DownloadRequest, cancellation: DownloadCancellation = DownloadCancellation()): File {
        val target = File(dir, "out.bin")
        HttpsDownloader(openConnection = script::open).download(request, target, cancellation) { _, _ -> }
        return target
    }
    
    private fun failure(script: Script, request: DownloadRequest, cancellation: DownloadCancellation = DownloadCancellation()): DownloadException {
        val error = assertThrows(DownloadException::class.java) { download(script, request, cancellation) }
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
        val error = failure(script, request("http://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertTrue(script.opened.isEmpty())
    }
    
    @Test
    fun `a plain 200 response lands in the destination`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val file = download(script, request("https://example.org/a.zip", 1_000_000))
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
        val file = download(script, request("https://example.org/a.zip", 1_000_000))
        assertArrayEquals(body, file.readBytes())
        assertEquals(
            listOf("https://example.org/a.zip", "https://cdn.example.net/x/a.zip", "https://cdn.example.net/y/a.zip"),
            script.opened
        )
    }
    
    @Test
    fun `a redirect to http is refused`() {
        val script = Script({ FakeConnection(it, 301, mapOf("Location" to "http://example.org/a.zip")) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertEquals(1, script.opened.size)
    }
    
    @Test
    fun `endless redirects end with an HTTP failure`() {
        val hops = Array(10) { { url: URL -> FakeConnection(url, 302, mapOf("Location" to "https://example.org/next")) } }
        val error = failure(Script(*hops), request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
    }
    
    @Test
    fun `an HTTP error status is reported with its code`() {
        val error = failure(Script({ FakeConnection(it, 404) }), request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
        assertEquals(404, error.httpStatus)
    }
    
    @Test
    fun `no connection is a network failure`() {
        val script = Script({ FakeConnection(it, 200, failure = UnknownHostException("example.org")) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.NETWORK, error.reason)
    }
    
    @Test
    fun `a declared size above the limit is refused before reading`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val error = failure(script, request("https://example.org/a.zip", maxBytes = 9_999))
        assertEquals(DownloadException.Reason.TOO_LARGE, error.reason)
    }
    
    @Test
    fun `an undeclared body above the limit is cut off`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = -1) })
        val error = failure(script, request("https://example.org/a.zip", maxBytes = 5_000))
        assertEquals(DownloadException.Reason.TOO_LARGE, error.reason)
    }
    
    @Test
    fun `a body shorter than declared is an interrupted transfer`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = 20_000) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.NETWORK, error.reason)
    }
    
    @Test
    fun `a matching pinned size and checksum pass`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val request = request("https://example.org/m.onnx", body.size.toLong(), body.size.toLong(), bodySha256.uppercase())
        assertArrayEquals(body, download(script, request).readBytes())
    }
    
    @Test
    fun `a checksum mismatch is corrupt and leaves nothing behind`() {
        val tampered = body.copyOf().also { it[42] = (it[42] + 1).toByte() }
        val script = Script({ FakeConnection(it, 200, payload = tampered) })
        val request = request("https://example.org/m.onnx", 1_000_000, expectedSha256 = bodySha256)
        assertEquals(DownloadException.Reason.CORRUPT, failure(script, request).reason)
    }
    
    @Test
    fun `a size mismatch against the pinned size is corrupt`() {
        val script = Script({ FakeConnection(it, 200, payload = body, declaredLength = -1) })
        val request = request("https://example.org/m.onnx", 1_000_000, expectedSize = 12_345)
        assertEquals(DownloadException.Reason.CORRUPT, failure(script, request).reason)
    }
    
    @Test
    fun `cancelling aborts the transfer`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000), DownloadCancellation().apply { cancel() })
        assertEquals(DownloadException.Reason.CANCELLED, error.reason)
    }
    
    @Test
    fun `progress reports the running count against the declared total`() {
        val script = Script({ FakeConnection(it, 200, payload = body) })
        val seen = mutableListOf<Pair<Long, Long>>()
        HttpsDownloader(openConnection = script::open).download(
            request("https://example.org/a.zip", 1_000_000),
            File(dir, "out.bin"),
            DownloadCancellation()
        ) { read, total -> seen += read to total }
        assertEquals(body.size.toLong() to body.size.toLong(), seen.last())
    }
    
    @Test
    fun `hosts match exactly or as a subdomain, case-insensitively`() {
        val hosts = setOf("hf.co", "huggingface.co")
        assertTrue(HttpsDownloader.isAllowedHost("huggingface.co", hosts))
        assertTrue(HttpsDownloader.isAllowedHost("us.aws.cdn.hf.co", hosts))
        assertTrue(HttpsDownloader.isAllowedHost("CAS-BRIDGE.XETHUB.HF.CO", hosts))
        assertFalse(HttpsDownloader.isAllowedHost("evilhf.co", hosts))
        assertFalse(HttpsDownloader.isAllowedHost("huggingface.co.evil.net", hosts))
        assertFalse(HttpsDownloader.isAllowedHost("example.org", hosts))
        assertFalse(HttpsDownloader.isAllowedHost("example.org", emptySet()))
    }
    
    @Test
    fun `every shipped download URL is on its own host allowlist`() {
        for (entry in LanguagePackCatalog.ENTRIES) {
            assertTrue(
                HttpsDownloader.isAllowedHost(URL(entry.downloadUrl).host, LanguagePacksActivity.PACK_DOWNLOAD_HOSTS),
                entry.downloadUrl
            )
        }
        assertTrue(
            HttpsDownloader.isAllowedHost(URL(Tier3ModelActivity.MODEL_DIRECT_URL).host, Tier3ModelActivity.MODEL_DOWNLOAD_HOSTS)
        )
    }
    
    @Test
    fun `a start URL on a foreign host is refused before any connection`() {
        val script = Script()
        val error = failure(script, request("https://elsewhere.example.com/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertTrue(script.opened.isEmpty())
    }
    
    @Test
    fun `an https redirect to a foreign host is refused`() {
        val script = Script({ FakeConnection(it, 302, mapOf("Location" to "https://mirror.attacker.test/a.zip")) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.INSECURE_URL, error.reason)
        assertEquals(listOf("https://example.org/a.zip"), script.opened)
    }
    
    @Test
    fun `cancelling during a blocked read closes the connection and ends at once`() {
        val cancellation = DownloadCancellation()
        val readStarted = CountDownLatch(1)
        // A read that blocks until the connection is closed - like a socket read on a stalled network.
        val script = Script({ url ->
            FakeConnection(url, 200, declaredLength = 1_000, stream = { connection ->
                object : InputStream() {
                    override fun read(): Int = throw UnsupportedOperationException()
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        readStarted.countDown()
                        connection.disconnectedSignal.await(10, TimeUnit.SECONDS)
                        throw IOException("socket closed")
                    }
                }
            })
        })
        val canceller = Thread {
            readStarted.await(10, TimeUnit.SECONDS)
            cancellation.cancel()
        }.apply { start() }
        val started = System.nanoTime()
        val error = failure(script, request("https://example.org/a.zip", 1_000_000), cancellation)
        canceller.join()
        assertEquals(DownloadException.Reason.CANCELLED, error.reason)
        assertTrue(script.connections.single().disconnected)
        assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(5), "cancel must not wait for a timeout")
    }
    
    private val previous = DownloadValidators("\"abc\"", "Tue, 01 Dec 2026 10:00:00 GMT", 10_000)
    
    private fun conditionalRequest(url: String = "https://example.org/a.zip", validators: DownloadValidators = previous) =
        DownloadRequest(url, 1_000_000, allowedHosts = testHosts, conditional = validators)
    
    private fun run(script: Script, request: DownloadRequest): DownloadResult =
        HttpsDownloader(openConnection = script::open).download(request, File(dir, "out.bin"), DownloadCancellation()) { _, _ -> }
    
    @Test
    fun `a conditional request sends the validators and a 304 downloads nothing`() {
        val script = Script({ FakeConnection(it, 304) })
        val result = run(script, conditionalRequest())
        assertSame(DownloadResult.NotModified, result)
        val connection = script.connections.single()
        assertEquals("\"abc\"", connection.getRequestProperty("If-None-Match"))
        assertEquals("Tue, 01 Dec 2026 10:00:00 GMT", connection.getRequestProperty("If-Modified-Since"))
        assertTrue(dir.listFiles()!!.isEmpty())
        assertTrue(connection.disconnected)
    }
    
    @Test
    fun `an unconditional request sends no validators and treats a 304 as an HTTP failure`() {
        val script = Script({ FakeConnection(it, 304) })
        val error = failure(script, request("https://example.org/a.zip", 1_000_000))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
        assertEquals(304, error.httpStatus)
        assertNull(script.connections.single().getRequestProperty("If-None-Match"))
        assertNull(script.connections.single().getRequestProperty("If-Modified-Since"))
    }
    
    @Test
    fun `validators without ETag or date make no conditional request`() {
        val script = Script({ FakeConnection(it, 304) })
        val error = failure(script, conditionalRequest(validators = DownloadValidators(null, null, 10_000)))
        assertEquals(DownloadException.Reason.HTTP, error.reason)
        assertNull(script.connections.single().getRequestProperty("If-None-Match"))
    }
    
    @Test
    fun `a changed file is downloaded and its new validators returned`() {
        val headers = mapOf("ETag" to "\"def\"", "Last-Modified" to "Mon, 07 Dec 2026 09:00:00 GMT")
        val script = Script({ FakeConnection(it, 200, headers, payload = body) })
        val result = run(script, conditionalRequest())
        assertTrue(result is DownloadResult.Downloaded)
        assertEquals(
            DownloadValidators("\"def\"", "Mon, 07 Dec 2026 09:00:00 GMT", body.size.toLong()),
            (result as DownloadResult.Downloaded).validators
        )
        assertArrayEquals(body, File(dir, "out.bin").readBytes())
    }
    
    @Test
    fun `a 200 with the same strong ETag and length is not downloaded again`() {
        var bodyRead = false
        val script = Script({
            FakeConnection(it, 200, mapOf("ETag" to "\"abc\""), payload = body, stream = { _ ->
                bodyRead = true
                ByteArrayInputStream(body)
            })
        })
        assertSame(DownloadResult.NotModified, run(script, conditionalRequest()))
        assertFalse(bodyRead)
        assertTrue(dir.listFiles()!!.isEmpty())
    }
    
    @Test
    fun `a weak ETag match or a different length still downloads`() {
        val weak = DownloadValidators("W/\"abc\"", null, 10_000)
        assertFalse(HttpsDownloader.isSameFile(weak, weak))
        assertFalse(HttpsDownloader.isSameFile(previous, previous.copy(contentLength = 9_999)))
        assertFalse(HttpsDownloader.isSameFile(previous, previous.copy(contentLength = -1)))
        assertTrue(HttpsDownloader.isSameFile(previous, previous.copy(lastModified = null)))
        val script = Script({ FakeConnection(it, 200, mapOf("ETag" to "W/\"abc\""), payload = body) })
        assertTrue(run(script, conditionalRequest(validators = weak)) is DownloadResult.Downloaded)
    }
    
    @Test
    fun `a conditional request follows redirects with the validators on every hop`() {
        val script = Script(
            { FakeConnection(it, 302, mapOf("Location" to "https://cdn.example.net/a.zip")) },
            { FakeConnection(it, 304) }
        )
        assertSame(DownloadResult.NotModified, run(script, conditionalRequest()))
        assertEquals(listOf("https://example.org/a.zip", "https://cdn.example.net/a.zip"), script.opened)
        script.connections.forEach { assertEquals("\"abc\"", it.getRequestProperty("If-None-Match")) }
    }
    
    @Test
    fun `a conditional request keeps the host allowlist and https-only redirects`() {
        val foreign = Script({ FakeConnection(it, 302, mapOf("Location" to "https://evil.example.com/a.zip")) })
        assertEquals(DownloadException.Reason.INSECURE_URL, failure(foreign, conditionalRequest()).reason)
        assertEquals(1, foreign.opened.size)
        val downgrade = Script({ FakeConnection(it, 302, mapOf("Location" to "http://example.org/a.zip")) })
        assertEquals(DownloadException.Reason.INSECURE_URL, failure(downgrade, conditionalRequest()).reason)
        assertEquals(1, downgrade.opened.size)
        val start = Script()
        assertEquals(
            DownloadException.Reason.INSECURE_URL,
            failure(start, conditionalRequest(url = "https://evil.example.com/a.zip")).reason
        )
        assertTrue(start.opened.isEmpty())
    }
}
