package br.com.thiagojose.flamingo.health

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImageInputTest {
    @Test fun keepsTheCompleteSelectedImageWithShortReads() {
        val bytes = ByteArray(17_391) { it.toByte() }
        val stream = object : ByteArrayInputStream(bytes) {
            override fun read(buffer: ByteArray, offset: Int, length: Int) = super.read(buffer, offset, minOf(310, length))
        }
        assertArrayEquals(bytes, readImageBytes(stream))
    }

    @Test fun refusesAnEmptyFile() {
        assertThrows(IOException::class.java) { readImageBytes(byteArrayOf().inputStream()) }
    }

    @Test fun stopsAtTheSizeLimitWithoutTrustingTheProviderLength() {
        val stream = object : InputStream() {
            var total = 0
            override fun available() = Int.MAX_VALUE
            override fun read(): Int = error("Bulk reads only")
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                total += length
                if (total > 12 * 1024 * 1024 + 1) error("Too much content read")
                return length
            }
        }
        assertThrows(IOException::class.java) { readImageBytes(stream) }
        assertEquals(12 * 1024 * 1024 + 1, stream.total)
    }
}
