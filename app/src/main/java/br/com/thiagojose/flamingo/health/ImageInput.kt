package br.com.thiagojose.flamingo.health

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

private const val MAX_SCREENSHOT_BYTES = 12 * 1024 * 1024

/** A content provider can omit the size or return a pipe. Bound actual reads, not metadata. */
internal fun readImageBytes(input: InputStream): ByteArray {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val result = ByteArrayOutputStream()
    while (true) {
        val room = MAX_SCREENSHOT_BYTES - result.size()
        val count = input.read(buffer, 0, minOf(room + 1, buffer.size))
        if (count < 0) break
        if (count == 0 || count > room) throw IOException("Imagem inválida ou muito grande.")
        result.write(buffer, 0, count)
    }
    if (result.size() == 0) throw IOException("Imagem vazia.")
    return result.toByteArray()
}
