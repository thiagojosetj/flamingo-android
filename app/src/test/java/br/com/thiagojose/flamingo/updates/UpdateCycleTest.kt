package br.com.thiagojose.flamingo.updates

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateCycleTest {
    private val release = Release("1.10.0", 32_000_000L, "f".repeat(64))
    private var allowed = true
    private var calls = 0
    private val sent = mutableListOf<Release>()

    private fun execute(
        installed: String = "1.9.0",
        deferred: String? = null,
        load: suspend () -> Release = { release },
        submit: suspend (Release) -> Unit = { sent += it },
    ) = runBlocking {
        updateCycle(installed, deferred, { allowed }, { calls++; load() }, submit)
    }

    @Test fun noConsentMeansNoNetworkCall() {
        allowed = false
        assertEquals(Cycle.IDLE, execute())
        assertEquals(0, calls)
    }

    @Test fun revocationWhileReadingMetadataSkipsTheApk() {
        assertEquals(Cycle.IDLE, execute(load = { allowed = false; release }))
        assertEquals(1, calls)
        assertEquals(emptyList<Release>(), sent)
    }

    @Test fun currentAndDowngradeNeverReachTheInstaller() {
        assertEquals(Cycle.CURRENT, execute(installed = "1.10.0"))
        assertEquals(Cycle.CURRENT, execute(installed = "2.0.0"))
        assertEquals(emptyList<Release>(), sent)
    }

    @Test fun deferredVersionDoesNotDownloadAgainButNextReleaseMayProceed() {
        assertEquals(Cycle.MANUAL, execute(deferred = "1.10.0"))
        assertEquals(Cycle.SUBMITTED, execute(deferred = "1.9.1"))
        assertEquals(listOf(release), sent)
    }

    @Test fun aPublishedDigestIsMandatory() {
        assertEquals(Cycle.FAILED, execute(load = { Release("1.10.0", 500, null) }))
        assertEquals(emptyList<Release>(), sent)
    }

    @Test fun networkAndInstallFailuresAllowRetryAndCancellationPropagates() {
        assertEquals(Cycle.FAILED, execute(load = { throw IOException() }))
        assertEquals(Cycle.FAILED, execute(submit = { throw SecurityException() }))
        assertThrows(CancellationException::class.java) {
            execute(submit = { throw CancellationException() })
        }
        assertEquals(Cycle.SUBMITTED, execute())
    }
}
