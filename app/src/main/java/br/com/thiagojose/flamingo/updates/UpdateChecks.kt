package br.com.thiagojose.flamingo.updates

import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal enum class UpdateError { NETWORK, UNAVAILABLE, INVALID }

internal class ReleaseUnavailable : Exception()

private val intervalMillis = Duration.ofDays(1).toMillis()

internal data class UpdateState(
    val installed: String,
    val automatic: Boolean = false,
    val lastAttempt: Long? = null,
    val latest: Release? = null,
    val checking: Boolean = false,
    val error: UpdateError? = null,
) {
    val available: Release? get() = latest?.takeIf { it.isNewerThan(installed) }
}

/** All windows in this process share one consent decision and at most one request. Main thread only. */
internal class UpdateWindows {
    private var checks: UpdateChecks? = null
    private var resumed = 0

    fun get(create: () -> UpdateChecks) = checks ?: create().also { checks = it }

    fun resume() {
        resumed++
        checks?.onOpen()
    }

    fun pause() {
        if (--resumed == 0) checks?.cancelPending()
    }
}

internal class UpdateChecks(
    initial: UpdateState,
    private val scope: CoroutineScope,
    private val save: (UpdateState) -> Unit,
    private val now: () -> Long,
    private val timeoutMillis: Long = 20_000,
    private val fetch: suspend () -> Release,
) {
    private val mutable = MutableStateFlow(initial)
    private val current get() = mutable.value
    val state = mutable.asStateFlow()
    private var request: Job? = null
    private var automaticRequest = false

    private fun set(value: UpdateState) {
        mutable.value = value
        save(value)
    }

    fun automatic(enabled: Boolean) {
        val cancel = !enabled && current.checking && automaticRequest
        if (cancel) request?.cancel()
        set(current.copy(automatic = enabled, checking = current.checking && !cancel))
        if (enabled) onOpen()
    }

    fun onOpen() {
        if (!current.automatic) return
        val last = current.lastAttempt
        val time = now()
        when {
            last == null || time - last >= intervalMillis -> start(automatic = true)
            // A clock correction must neither trigger another request nor defer checks indefinitely.
            time < last -> set(current.copy(lastAttempt = time))
        }
    }

    fun check() = start(automatic = false)

    private fun start(automatic: Boolean) {
        if (current.checking) return
        automaticRequest = automatic
        set(current.copy(checking = true, lastAttempt = now(), latest = null, error = null))
        request = scope.launch {
            val result = try {
                val release = withTimeoutOrNull(timeoutMillis) { fetch() } ?: throw IOException()
                current.copy(latest = release)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: ReleaseUnavailable) {
                current.copy(error = UpdateError.UNAVAILABLE)
            } catch (_: IOException) {
                current.copy(error = UpdateError.NETWORK)
            } catch (_: Exception) {
                current.copy(error = UpdateError.INVALID)
            }
            ensureActive()
            set(result.copy(checking = false))
        }
    }

    fun cancelPending() {
        if (!current.checking) return
        request?.cancel()
        set(current.copy(checking = false))
    }

    fun clear() {
        request?.cancel()
        set(UpdateState(current.installed))
    }
}
