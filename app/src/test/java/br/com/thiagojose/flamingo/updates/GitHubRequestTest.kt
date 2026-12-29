package br.com.thiagojose.flamingo.updates

import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubRequestTest {
    private class Response(url: URL, val code: Int, bytes: ByteArray) : HttpURLConnection(url) {
        var closed = false
        val body = ByteArrayInputStream(bytes)
        override fun connect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getInputStream() = body
        override fun disconnect() { closed = true }
    }

    @Test
    fun cancellingWhileWaitingForHeadersDisconnectsWithoutWaitingForAServerReply() = runBlocking {
        val started = CountDownLatch(1)
        val disconnected = CountDownLatch(1)
        val request = launch(Dispatchers.IO) {
            latestReleaseJson { url ->
                object : HttpURLConnection(url) {
                    override fun connect() = Unit
                    override fun usingProxy() = false
                    override fun disconnect() = disconnected.countDown()
                    override fun getResponseCode(): Int {
                        started.countDown()
                        disconnected.await(5, TimeUnit.SECONDS)
                        return 200
                    }

                    override fun getInputStream() = ByteArrayInputStream(byteArrayOf())
                }
            }
        }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        request.cancel()
        assertTrue(disconnected.await(2, TimeUnit.SECONDS))
        request.join()
    }

    @Test
    fun checksOnlyThePublicEndpointWithoutPersonalizedHeadersOrRedirects() = runBlocking {
        lateinit var request: Response
        val body = latestReleaseJson { url ->
            Response(url, 200, """{"tag_name":"v1.2.3"}""".toByteArray()).also { request = it }
        }
        assertEquals("""{"tag_name":"v1.2.3"}""", body)
        assertEquals("https://api.github.com/repos/thiagojosetj/flamingo-android/releases/latest", request.url.toString())
        assertEquals("GET", request.requestMethod)
        assertFalse(request.doOutput)
        assertFalse(request.instanceFollowRedirects)
        assertEquals(setOf("User-Agent", "Accept"), request.requestProperties.keys)
        assertEquals("Flamingo-Android", request.getRequestProperty("User-Agent"))
        assertTrue(request.readTimeout in 1..15_000)
        assertTrue(request.connectTimeout in 1..15_000)
        assertTrue(request.closed)
    }

    @Test
    fun neverConsumesRedirectsRateLimitPagesOrServerErrors() {
        for (code in listOf(204, 301, 302, 403, 404, 429, 500)) {
            lateinit var response: Response
            assertThrows(ReleaseUnavailable::class.java) {
                runBlocking { latestReleaseJson { Response(it, code, ByteArray(32)).also { r -> response = r } } }
            }
            assertEquals(32, response.body.available())
            assertTrue(response.closed)
        }
    }

    @Test
    fun capsDecodedBodyEvenWhenContentLengthIsUnknown() {
        val payload = ByteArray(300_000) { ' '.code.toByte() }
        lateinit var response: Response
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { latestReleaseJson { Response(it, 200, payload).also { r -> response = r } } }
        }
        assertTrue(response.body.available() > 0)
        assertTrue(response.closed)
    }
}
