package br.com.thiagojose.flamingo.health

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// Wait before allocating image buffers, even when an earlier native OCR call is still finishing.
private val imageLock = Mutex()
private val providerReads = Dispatchers.IO.limitedParallelism(2)

internal suspend fun loadCompositionImage(context: Context, uri: Uri): String {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT && !uri.authority.isNullOrBlank())
    val app = context.applicationContext
    return imageLock.withLock {
        withContext(Dispatchers.IO) {
            val signal = CancellationSignal()
            val bytes = readCaptureSource(cancelOpen = signal::cancel) {
                val descriptor = app.contentResolver.openAssetFileDescriptor(uri, "r", signal) ?: throw IOException()
                try {
                    descriptor.createInputStream() // The returned stream owns the descriptor.
                } catch (failure: Exception) {
                    descriptor.close()
                    throw failure
                }
            }
            try {
                ensureActive()
                readCompositionImage(app, bytes)
            } finally {
                bytes.fill(0)
            }
        }
    }
}

/** Some providers ignore cancellation. Bound their workers and stop waiting for a stalled pipe. */
internal suspend fun readCaptureSource(
    timeoutMillis: Long = 15_000,
    cancelOpen: () -> Unit,
    open: () -> InputStream,
): ByteArray = withTimeoutOrNull(timeoutMillis) {
    suspendCancellableCoroutine<ByteArray> { pending ->
        val stream = AtomicReference<InputStream?>()
        pending.invokeOnCancellation {
            Dispatchers.IO.dispatch(EmptyCoroutineContext) {
                try {
                    val input = stream.getAndSet(null)
                    if (input == null) cancelOpen() else input.close()
                } catch (_: Exception) {
                    // A provider may already have closed the descriptor. Never log a private URI.
                }
            }
        }
        providerReads.dispatch(pending.context) {
            if (!pending.isActive) return@dispatch
            try {
                val input = open()
                stream.set(input)
                val bytes = try {
                    readImageBytes(input) { pending.context.ensureActive() }
                } finally {
                    stream.getAndSet(null)?.close()
                }
                pending.resume(bytes) { _, discarded, _ -> discarded.fill(0) }
            } catch (_: Exception) {
                if (pending.isActive) pending.resumeWithException(IOException("Não foi possível ler a imagem."))
            }
        }
    }
} ?: throw IOException("Tempo de leitura da imagem esgotado.")
