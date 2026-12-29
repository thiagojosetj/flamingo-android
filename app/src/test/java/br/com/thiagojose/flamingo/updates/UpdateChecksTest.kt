package br.com.thiagojose.flamingo.updates

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateChecksTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val latest = Release("1.10.0", 7_800_000, null)
    private var saved = UpdateState("1.1.0")
    private var now = 1_800_000_000_000L
    private var calls = 0

    private fun checks(fetch: suspend () -> Release = { latest }) = UpdateChecks(
        saved, scope, { saved = it }, { now },
    ) {
        calls++
        fetch()
    }

    @Test
    fun manualCheckDoesNotTurnOnFutureChecksAndUpgradeHidesCachedOffer() {
        val checks = checks()
        checks.onOpen()
        assertEquals(0, calls)
        assertFalse(checks.state.value.automatic)
        checks.check()
        assertEquals("1.10.0", checks.state.value.available?.version)
        now += 90_000_000
        checks().onOpen()
        assertEquals(1, calls)
        assertNull(saved.copy(installed = "1.10.0").available)
        assertNull(saved.copy(installed = "1.11.0").available)
    }

    @Test
    fun automaticChecksAreOptInAndSpacedBy24HoursEvenAcrossRestarts() {
        checks().automatic(true)
        assertTrue(saved.automatic)
        checks().onOpen()
        assertEquals(1, calls)
        now += 86_399_999
        checks().onOpen()
        assertEquals(1, calls)
        now++
        checks().onOpen()
        assertEquals(2, calls)
        checks().check()
        assertEquals(3, calls)
        checks().automatic(false)
        now += 86_400_000
        checks().onOpen()
        assertEquals(3, calls)
    }

    @Test
    fun networkFailuresAreThrottledButAllowManualRetryAndClockCorrection() {
        val checks = checks { throw IOException("private") }
        checks.automatic(true)
        checks.onOpen()
        assertEquals(1, calls)
        assertEquals(UpdateError.NETWORK, checks.state.value.error)
        assertNull(checks.state.value.available)
        checks().onOpen()
        assertEquals(1, calls)
        checks().check()
        assertNull(saved.error)
        assertEquals(latest, saved.available)
        now -= 100_000
        checks().onOpen()
        assertEquals(3, calls)
    }

    @Test
    fun invalidResponseNeverOffersAStaleOrUnvalidatedDownload() {
        checks().check()
        val broken = checks { throw IllegalArgumentException("bad tag") }
        broken.check()
        assertEquals(UpdateError.INVALID, broken.state.value.error)
        assertNull(broken.state.value.available)
        assertNull(checks().state.value.available)
    }

    @Test
    fun switchingOffDropsAnAutomaticResponseWithoutCancellingManualChecks() {
        val response = CompletableDeferred<Release>()
        val checks = checks { response.await() }
        checks.automatic(true)
        assertTrue(saved.checking)
        checks.automatic(false)
        assertFalse(saved.checking)
        response.complete(latest)
        assertNull(saved.available)
        val manual = CompletableDeferred<Release>()
        val retry = checks { manual.await() }
        retry.automatic(true)
        retry.check()
        retry.automatic(false)
        assertTrue(saved.checking)
        manual.complete(latest)
        assertEquals(latest, saved.available)
    }

    @Test
    fun rateLimitAndUnavailablePagesAreNotReportedAsAnOfflineDevice() {
        val checks = checks { throw ReleaseUnavailable() }
        checks.check()
        assertEquals(UpdateError.UNAVAILABLE, checks.state.value.error)
        assertNull(checks.state.value.available)
    }

    @Test
    fun inFlightChecksAreCoalescedAndCannotRestoreClearedPreferences() {
        val response = CompletableDeferred<Release>()
        val checks = checks { withContext(NonCancellable) { response.await() } }
        checks.automatic(true)
        checks.onOpen()
        checks.check()
        assertTrue(checks.state.value.checking)
        assertEquals(1, calls)
        checks.clear()
        response.complete(latest)
        assertEquals(UpdateState("1.1.0"), checks.state.value)
        assertEquals(UpdateState("1.1.0"), saved)
        checks().onOpen()
        assertEquals(1, calls)
    }
}
