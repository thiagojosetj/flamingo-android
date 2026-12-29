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

internal class UpdateChecks(
    initial: UpdateState,
    private val scope: CoroutineScope,
    private val save: (UpdateState) -> Unit,
    private val now: () -> Long,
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
        if (last == null || now() - last !in 0L until intervalMillis) start(automatic = true)
    }

    fun check() = start(automatic = false)

    private fun start(automatic: Boolean) {
        if (current.checking) return
        automaticRequest = automatic
        set(current.copy(checking = true, lastAttempt = now(), latest = null, error = null))
        request = scope.launch {
            val result = try {
                val release = fetch()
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

    fun clear() {
        request?.cancel()
        set(UpdateState(current.installed))
    }
}
