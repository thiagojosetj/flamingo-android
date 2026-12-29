package br.com.thiagojose.flamingo.updates

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkDownloadTest {
    @get:Rule val cache = TemporaryFolder()
    private val data = ByteArray(70_123) { it.toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(data).toHexString()
    private val release = Release("1.2.3", data.size.toLong(), hash)
    private val asset = "https://release-assets.githubusercontent.com/github-production-release-asset/" +
        "1516437117/abcdef01-2345-6789-abcd-0123456789ab?sig=test%2Fonly%3D&sp=r"

    private open class Response(
        url: URL,
        val status: Int = 200,
        val body: InputStream = ByteArrayInputStream(byteArrayOf()),
        val headers: Map<String, String> = emptyMap(),
    ) : HttpURLConnection(url) {
        var closed = false
        var readBody = false
        override fun connect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getHeaderField(name: String) = headers[name]
        override fun getInputStream(): InputStream {
            readBody = true
            return body
        }
        override fun disconnect() { closed = true }
    }

    private fun assertEmptyCache() = assertTrue(cache.root.listFiles()!!.isEmpty())

    @Test
    fun followsOnlyTheRepositoriesSignedAssetAndExposesOneVerifiedTemporaryApk() = runBlocking {
        val requests = mutableListOf<Response>()
        val downloader = ApkDownload { url ->
            val response = if (requests.isEmpty()) {
                Response(url, 302, headers = mapOf("Location" to asset))
            } else {
                Response(url, body = data.inputStream(), headers = mapOf("Content-Length" to data.size.toString()))
            }
            response.also(requests::add)
        }
        val result = downloader.withFile(cache.root, release) { file ->
            assertEquals(cache.root, file.parentFile)
            assertEquals("apk", file.extension)
            assertArrayEquals(data, file.readBytes())
            assertTrue(requests.all { it.closed })
            42
        }
        assertEquals(42, result)
        assertEquals(
            listOf("https://github.com/thiagojosetj/flamingo-android/releases/download/v1.2.3/Flamingo.apk", asset),
            requests.map { it.url.toString() },
        )
        assertFalse(requests.first().readBody)
        for (request in requests) {
            assertFalse(request.instanceFollowRedirects)
            assertFalse(request.useCaches)
            assertFalse(request.doOutput)
            assertEquals("GET", request.requestMethod)
            assertTrue(request.connectTimeout in 1..15_000)
            assertTrue(request.readTimeout in 1..30_000)
            assertEquals(setOf("User-Agent", "Accept", "Accept-Encoding"), request.requestProperties.keys)
            assertEquals("identity", request.getRequestProperty("Accept-Encoding"))
        }
        assertEmptyCache()
    }

    @Test
    fun supportsTheOriginalFilenameAndUnknownResponseLengthAndKeepsOtherFiles() = runBlocking {
        val sibling = cache.newFile("other.apk")
        val original = Release("1.0.0", data.size.toLong(), hash)
        ApkDownload { url ->
            assertEquals("$REPOSITORY/releases/download/v1.0.0/Flamingo-1.0.0.apk", url.toString())
            Response(url, body = data.inputStream())
        }.withFile(cache.root, original) { file ->
            assertArrayEquals(data, file.readBytes())
        }
        assertEquals(listOf(sibling), cache.root.listFiles()!!.toList())
    }

    @Test
    fun missingHashAndOversizeMetadataFailBeforeOpeningAnyConnection() {
        val downloader = ApkDownload { throw AssertionError("Unexpected request") }
        for (bad in listOf(Release("1.0.0", 1, null), Release("1.2.3", 96L * 1024 * 1024 + 1, hash))) {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { downloader.withFile(cache.root, bad) { throw AssertionError() } }
            }
            assertEmptyCache()
        }
    }

    @Test
    fun neverFollowsArbitraryOrMalformedLocationsEvenAtTheCorrectHost() {
        val host = "release-assets.githubusercontent.com"
        for (bad in listOf(
            "", "/relative", asset.replace("https:", "http:"), asset.replace(host, "$host.example.com"),
            asset.replace(host, "name@$host"), asset.replace(host, "$host:443"), "$asset#fragment",
            asset.replace("1516437117", "15164371170"), asset.replace("1516437117", "1"),
            asset.replace("asset/", "asset/../asset/"), asset.replace("abcdef01", "%2Fabcdef01"),
            asset.substringBefore('?'), asset.replace("abcdef01", "file"), asset + "%invalid",
        )) {
            var requests = 0
            val failure = assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    ApkDownload { url ->
                        requests++
                        Response(url, 302, headers = mapOf("Location" to bad))
                    }.withFile(cache.root, release) { throw AssertionError() }
                }
            }
            assertEquals(1, requests)
            assertFalse(failure.stackTraceToString().contains("sig=test"))
            assertEmptyCache()
        }
    }

    @Test
    fun refusesAdditionalHopsPartialResponsesAndErrorsWithoutOpeningTheirBodies() {
        for (code in listOf(206, 302, 307, 403, 404, 500)) {
            val requests = mutableListOf<Response>()
            assertThrows(IOException::class.java) {
                runBlocking {
                    ApkDownload { url ->
                        Response(url, if (requests.isEmpty()) 302 else code, headers = mapOf("Location" to asset))
                            .also(requests::add)
                    }.withFile(cache.root, release) { throw AssertionError() }
                }
            }
            assertEquals(2, requests.size)
            assertTrue(requests.all { it.closed && !it.readBody })
            assertEmptyCache()
        }
    }

    @Test
    fun badHeadersShortLongAndTamperedBodiesAreRemovedBeforeUse() {
        val url = URL(release.downloadUrl)
        val longBody = ByteArray(data.size + 256_000).inputStream()
        val responses = listOf(
            Response(url, body = data.inputStream(), headers = mapOf("Content-Length" to "12")),
            Response(url, body = data.inputStream(), headers = mapOf("Content-Encoding" to "gzip")),
            Response(url, body = data.inputStream(0, data.size - 1)),
            Response(url, body = longBody),
            Response(url, body = data.reversedArray().inputStream()),
        )
        for (response in responses) {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { ApkDownload { response }.withFile(cache.root, release) { throw AssertionError() } }
            }
            assertTrue(response.closed)
            if (response.headers.isNotEmpty()) assertFalse(response.readBody)
            assertEmptyCache()
        }
        assertTrue(longBody.available() > 0)
    }

    @Test
    fun doesNotPropagateSignedUrlsInNetworkFailures() {
        val failure = assertThrows(IOException::class.java) {
            runBlocking {
                ApkDownload { url ->
                    if (url.host != "github.com") throw IOException(url.toString())
                    Response(url, 302, headers = mapOf("Location" to asset))
                }.withFile(cache.root, release) { throw AssertionError() }
            }
        }
        assertFalse(failure.stackTraceToString().contains("sig=test"))
        assertEmptyCache()
    }

    @Test
    fun removesVerifiedFileIfConsumerFailsOrIsCancelled() {
        val downloader = ApkDownload { Response(it, body = data.inputStream()) }
        assertThrows(IllegalStateException::class.java) {
            runBlocking { downloader.withFile(cache.root, release) { error("Consumer failed") } }
        }
        assertEmptyCache()
        runBlocking {
            val consuming = CountDownLatch(1)
            val task = launch(Dispatchers.IO) {
                downloader.withFile(cache.root, release) {
                    consuming.countDown()
                    awaitCancellation()
                }
            }
            assertTrue(consuming.await(3, TimeUnit.SECONDS))
            task.cancel()
            task.join()
            assertEmptyCache()
        }
    }

    private class Blocked(url: URL, val headersOnly: Boolean) : Response(url) {
        val started = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        override fun getResponseCode() = if (headersOnly) waitForDisconnect() else 200
        override fun getInputStream() = object : InputStream() {
            override fun read(): Int = waitForDisconnect()
        }
        private fun waitForDisconnect(): Int {
            started.countDown()
            check(stopped.await(5, TimeUnit.SECONDS))
            throw IOException("Closed")
        }
        override fun disconnect() = stopped.countDown()
    }

    @Test
    fun cancellationDisconnectsBlockedHeadersAndBodyAndRemovesPartialFile() = runBlocking {
        for (headersOnly in listOf(true, false)) {
            val blocked = Blocked(URL(release.downloadUrl), headersOnly)
            val task = launch(Dispatchers.IO) {
                ApkDownload { blocked }.withFile(cache.root, release) { throw AssertionError() }
            }
            assertTrue(blocked.started.await(3, TimeUnit.SECONDS))
            task.cancel()
            assertTrue(blocked.stopped.await(2, TimeUnit.SECONDS))
            task.join()
            assertTrue(task.isCancelled)
            assertEmptyCache()
        }
    }

    @Test
    fun totalDeadlineAlsoCoversAStalledBody() {
        val blocked = Blocked(URL(release.downloadUrl), headersOnly = false)
        assertThrows(SocketTimeoutException::class.java) {
            runBlocking { ApkDownload(500) { blocked }.withFile(cache.root, release) { throw AssertionError() } }
        }
        assertEquals(0L, blocked.stopped.count)
        assertEmptyCache()
    }
}
