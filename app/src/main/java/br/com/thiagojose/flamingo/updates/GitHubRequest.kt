package br.com.thiagojose.flamingo.updates

import java.net.HttpURLConnection
import java.net.URL

private const val ENDPOINT = "https://api.github.com/repos/thiagojosetj/flamingo-android/releases/latest"
private const val MAX_BYTES = 256 * 1024

internal fun latestReleaseJson(
    open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
): String {
    val connection = open(URL(ENDPOINT))
    return try {
        connection.apply {
            connectTimeout = 7_000
            readTimeout = 10_000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("User-Agent", "Flamingo-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw ReleaseUnavailable()
        // Content-Length pode faltar ou descrever apenas os bytes comprimidos.
        connection.inputStream.use { input ->
            val bytes = ByteArray(MAX_BYTES + 1)
            var length = 0
            while (true) {
                val read = input.read(bytes, length, bytes.size - length)
                if (read == -1) break
                length += read
                require(read > 0 && length <= MAX_BYTES)
            }
            bytes.decodeToString(endIndex = length, throwOnInvalidSequence = true)
        }
    } finally {
        connection.disconnect()
    }
}
