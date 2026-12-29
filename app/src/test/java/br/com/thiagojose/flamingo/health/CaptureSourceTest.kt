package br.com.thiagojose.flamingo.health

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureSourceTest {
    @Test fun successfulReadClosesTheStreamAndKeepsTheOriginalBytes() = runBlocking {
        val expected = ByteArray(23_111) { it.toByte() }
        var closed = false
        val bytes = readCaptureSource(cancelOpen = { error("Unexpected cancellation") }) {
            object : ByteArrayInputStream(expected) {
                override fun close() { closed = true }
            }
        }
        assertArrayEquals(expected, bytes)
        assertTrue(closed)
    }

    @Test fun providerErrorsNeverExposeThePrivateUri() {
        val error = assertThrows(IOException::class.java) {
            runBlocking {
                readCaptureSource(cancelOpen = {}) { throw SecurityException("content://private/path") }
            }
        }
        assertFalse(error.stackTraceToString().contains("content://private"))
    }

    @Test fun deadlineClosesAStalledStreamAndFailsWithoutAnImage() {
        val started = CountDownLatch(1)
        val closed = CountDownLatch(1)
        assertThrows(IOException::class.java) {
            runBlocking {
                readCaptureSource(timeoutMillis = 500, cancelOpen = {}) {
                    object : InputStream() {
                        override fun read(): Int {
                            started.countDown()
                            check(closed.await(5, TimeUnit.SECONDS))
                            return -1
                        }
                        override fun close() = closed.countDown()
                    }
                }
            }
        }
        assertEquals(0L, started.count)
        assertTrue(closed.await(2, TimeUnit.SECONDS))
    }

    @Test fun callerDeadlineRemainsCancellationAndSignalsTheProviderDuringOpen() {
        val cancelled = CountDownLatch(1)
        assertThrows(TimeoutCancellationException::class.java) {
            runBlocking {
                withTimeout(500) {
                    readCaptureSource(cancelOpen = cancelled::countDown) {
                        check(cancelled.await(5, TimeUnit.SECONDS))
                        throw IOException("Cancelled provider")
                    }
                }
            }
        }
        assertTrue(cancelled.await(2, TimeUnit.SECONDS))
    }

    @Test fun cancellingAnUncooperativeOpenClosesTheLateStreamWithoutReadingIt() = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val closed = CountDownLatch(1)
        var read = false
        val task = launch(start = CoroutineStart.UNDISPATCHED) {
            readCaptureSource(cancelOpen = {}) {
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                object : InputStream() {
                    override fun read(): Int {
                        read = true
                        return -1
                    }
                    override fun close() = closed.countDown()
                }
            }
            throw AssertionError("A cancelled image must never reach the decoder")
        }
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS))
            task.cancel()
            withTimeout(2_000) { task.join() }
            assertTrue(task.isCancelled)
        } finally {
            release.countDown()
        }
        assertTrue(closed.await(2, TimeUnit.SECONDS))
        assertFalse(read)
    }
}
