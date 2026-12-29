package br.com.thiagojose.flamingo.updates

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val MAX_APK_BYTES = 96L * 1024 * 1024
private const val ASSET_HOST = "release-assets.githubusercontent.com"
// GitHub's numeric repository ID for thiagojosetj/flamingo-android, followed by the asset UUID.
private val assetPath = Regex("/github-production-release-asset/1516437117/[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")

private fun signedAsset(location: String?): URL {
    val uri = URI(requireNotNull(location))
    // Check raw fields so ports, user info, escaped path separators and dot segments cannot pass.
    require(uri.scheme == "https" && uri.rawAuthority == ASSET_HOST)
    require(assetPath.matches(uri.rawPath) && !uri.rawQuery.isNullOrBlank() && uri.rawFragment == null)
    return uri.toURL()
}

/** The caller owns a private cache directory. Only the verified APK is exposed, just for the callback. */
internal suspend fun <T> withReleaseApk(cacheDir: File, release: Release, use: suspend (File) -> T): T =
    ApkDownload().withFile(cacheDir, release, use)

internal class ApkDownload(
    private val timeoutMillis: Long = 120_000,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpsURLConnection },
) {
    suspend fun <T> withFile(cacheDir: File, release: Release, use: suspend (File) -> T): T = withContext(Dispatchers.IO) {
        require(release.sha256 != null && release.bytes in 1..MAX_APK_BYTES)
        val file = File.createTempFile("flamingo-", ".apk", cacheDir)
        try {
            withTimeoutOrNull(timeoutMillis) { download(release, file) } ?: throw SocketTimeoutException()
            ensureActive()
            use(file)
        } finally {
            Files.deleteIfExists(file.toPath())
        }
    }

    private suspend fun download(release: Release, file: File) {
        try {
            // Release constructs this exact URL from its validated version and fixed APK filename.
            val asset = request(URL(release.downloadUrl), release, file, allowRedirect = true)
            if (asset != null) request(asset, release, file, allowRedirect = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            currentCoroutineContext().ensureActive()
            // URL and HTTP exceptions may include a signed query. Never propagate their message or cause.
            throw when (failure) {
                is IllegalArgumentException, is URISyntaxException -> IllegalArgumentException("APK inválido")
                is SocketTimeoutException -> SocketTimeoutException()
                else -> IOException("Falha ao baixar o APK")
            }
        }
    }

    private suspend fun request(url: URL, release: Release, file: File, allowRedirect: Boolean): URL? = coroutineScope {
        ensureActive()
        val connection = open(url)
        // Cancellation must disconnect even a blocking header/body read. Join cleanup before deleting the file.
        val cleanup = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                connection.disconnect()
            }
        }
        try {
            connection.apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("User-Agent", "Flamingo-Android")
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("Accept-Encoding", "identity")
            }
            ensureActive()
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    connection.copyVerified(release, file)
                    null
                }
                HttpURLConnection.HTTP_MOVED_TEMP -> {
                    if (!allowRedirect) throw IOException()
                    signedAsset(connection.getHeaderField("Location"))
                }
                else -> throw IOException()
            }
        } finally {
            cleanup.cancel()
        }
    }
}

private suspend fun HttpURLConnection.copyVerified(release: Release, file: File) {
    val context = currentCoroutineContext()
    context.ensureActive()
    getHeaderField("Content-Length")?.let { require(it.toLongOrNull() == release.bytes) }
    getHeaderField("Content-Encoding")?.let { require(it.equals("identity", ignoreCase = true)) }
    val digest = MessageDigest.getInstance("SHA-256")
    var remaining = release.bytes
    inputStream.use { input ->
        file.outputStream().use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                context.ensureActive()
                // A server can omit or misstate Content-Length. Probe at most one byte beyond the limit.
                val count = input.read(buffer, 0, minOf(buffer.size, remaining.toInt() + 1))
                if (count == -1) break
                require(count > 0 && count <= remaining)
                output.write(buffer, 0, count)
                digest.update(buffer, 0, count)
                remaining -= count
            }
        }
    }
    require(remaining == 0L && digest.digest().toHexString() == release.sha256)
}
