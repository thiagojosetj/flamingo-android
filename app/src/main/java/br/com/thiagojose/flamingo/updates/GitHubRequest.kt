package br.com.thiagojose.flamingo.updates

import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine

private const val ENDPOINT = "https://api.github.com/repos/thiagojosetj/flamingo-android/releases/latest"
private const val MAX_BYTES = 256 * 1024

internal suspend fun latestReleaseJson(
    open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
): String = suspendCancellableCoroutine { response ->
    // A blocking read cannot observe Job.cancel(). Disconnect it off the UI thread too.
    Dispatchers.IO.dispatch(response.context) {
        if (!response.isActive) return@dispatch
        try {
            val connection = open(URL(ENDPOINT))
            response.invokeOnCancellation {
                Dispatchers.IO.dispatch(EmptyCoroutineContext) { connection.disconnect() }
            }
            response.resume(readReleaseJson(connection, response.context))
        } catch (error: Exception) {
            response.resumeWithException(error)
        }
    }
}

private fun readReleaseJson(connection: HttpURLConnection, context: CoroutineContext): String {
    return try {
        connection.apply {
            connectTimeout = 7_000
            readTimeout = 10_000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("User-Agent", "Flamingo-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        context.ensureActive()
        if (connection.responseCode != HttpURLConnection.HTTP_OK) throw ReleaseUnavailable()
        context.ensureActive()
        // Content-Length pode faltar ou descrever apenas os bytes comprimidos.
        connection.inputStream.use { input ->
            val bytes = ByteArray(MAX_BYTES + 1)
            var length = 0
            while (true) {
                context.ensureActive()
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
