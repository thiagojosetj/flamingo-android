package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.diary.Access
import br.com.thiagojose.flamingo.diary.checkHealthAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungAccessTest {
    private val hc = Access(HealthAvailability.AVAILABLE, setOf(Field.WEIGHT_KG))

    @Test
    fun healthConnectFailureCannotMaskDirectPermissionOrLeakProviderErrors() = runBlocking {
        val status = checkHealthAccess(sdk { true }) { error("sensitive") }
        assertEquals(DirectAccess.GRANTED, status.direct)
        assertTrue(status.connected)
        assertFalse(status.connectGranted)
        assertFalse(status.error.orEmpty().contains("sensitive"))
    }

    @Test
    fun readErrorFromDirectProviderDoesNotInvalidateIndependentConnectGrant() = runBlocking {
        val status = checkHealthAccess(sdk { throw SecurityException() }) { hc }
        assertEquals(DirectAccess.UNAVAILABLE, status.direct)
        assertTrue(status.connected)
        assertTrue(status.connectGranted)
        assertNull(status.error)
    }

    @Test
    fun publicConnectionKeepsItsExistingPartialStatus() = runBlocking {
        assertEquals(hc, checkHealthAccess(null) { hc })
    }

    @Test
    fun cancellationDuringPermissionCheckMustBePropagated() {
        assertThrows(CancellationException::class.java) {
            runBlocking { checkHealthAccess(sdk { throw CancellationException() }) { hc } }
        }
    }

    @Test
    fun fallbackAndSuccessReflectWhichPlatformWasActuallyRead() {
        val active = hc.copy(direct = DirectAccess.GRANTED)
        val fallback = active.afterRead(
            SamsungReading(emptyList(), DirectAccess.REQUESTABLE, setOf(Field.FAT_PERCENT)),
        )
        assertEquals(DirectAccess.REQUESTABLE, fallback.direct)
        assertEquals(setOf(Field.FAT_PERCENT), fallback.granted)
        val directOnly = Access(HealthAvailability.UNAVAILABLE)
            .afterRead(SamsungReading(emptyList(), DirectAccess.GRANTED, null))
        assertEquals(DirectAccess.GRANTED, directOnly.direct)
        assertFalse(directOnly.connectGranted)
    }

    private fun sdk(granted: suspend () -> Boolean) =
        SamsungDirect(granted, { throw AssertionError("Unexpected read") }) {
            throw AssertionError("Unexpected permission prompt")
        }
}
