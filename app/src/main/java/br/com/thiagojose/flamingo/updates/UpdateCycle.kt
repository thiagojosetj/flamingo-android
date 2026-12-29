package br.com.thiagojose.flamingo.updates

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class Cycle { IDLE, CURRENT, SUBMITTED, MANUAL, FAILED }

/** Submission is not installation. Only Android can report the result of a committed session. */
internal suspend fun updateCycle(
    installed: String,
    deferred: String?,
    allowed: () -> Boolean,
    fetch: suspend () -> Release,
    submit: suspend (Release) -> Unit,
): Cycle = try {
    currentCoroutineContext().ensureActive()
    if (!allowed()) Cycle.IDLE else {
        val release = fetch()
        currentCoroutineContext().ensureActive()
        when {
            !allowed() -> Cycle.IDLE
            !release.isNewerThan(installed) -> Cycle.CURRENT
            release.version == deferred -> Cycle.MANUAL
            release.sha256 == null -> Cycle.FAILED
            else -> {
                submit(release)
                Cycle.SUBMITTED
            }
        }
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    // Never expose the download URL or Android's installer diagnostics in a log or the UI.
    Cycle.FAILED
}
