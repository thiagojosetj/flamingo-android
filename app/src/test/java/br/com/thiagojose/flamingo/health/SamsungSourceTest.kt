package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.diary.Access
import br.com.thiagojose.flamingo.diary.importOrigin
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungSourceTest {
    private val day = LocalDate.of(2026, 5, 5)
    private val connected = HealthResult(listOf(Measurement(day, 78.0)), setOf(Field.WEIGHT_KG))
    private val direct = listOf(Measurement(day, 75.0, muscleKg = 33.0))

    @Test
    fun publicBuildUsesOnlyGrantedConnectRecords() = runBlocking {
        val read = readSamsungSource(null) { connected }
        assertNull(read.direct)
        assertEquals(connected.records, read.records)
        assertEquals(setOf(Field.WEIGHT_KG), read.connectFields)
        assertFalse(Access(HealthAvailability.UNAVAILABLE).connected)
    }

    @Test
    fun importUsesTheSourceThatActuallyReturnedDataEvenAfterRevocation() = runBlocking {
        var granted = true
        val provider = sdk(granted = { granted })
        val first = readSamsungSource(provider) { connected }
        assertEquals(Origin.SAMSUNG_DIRECT, first.route.importOrigin(automatic = false))
        assertEquals(Origin.SAMSUNG_DIRECT_AUTO, first.route.importOrigin(automatic = true))
        granted = false
        val fallback = readSamsungSource(provider) { connected }
        assertEquals(Origin.SAMSUNG, fallback.route.importOrigin(automatic = false))
        assertEquals(Origin.SAMSUNG_AUTO, fallback.route.importOrigin(automatic = true))
    }

    @Test
    fun directConsentIsIndependentAndDoesNotNeedHealthConnect() = runBlocking {
        val state = Access(HealthAvailability.UNAVAILABLE, direct = DirectAccess.GRANTED)
        assertTrue(state.connected)
        assertFalse(state.connectGranted)
        val read = readSamsungSource(sdk()) { error("No Health Connect on this device") }
        assertEquals(DirectAccess.GRANTED, read.direct)
        assertEquals(direct, read.records)
        assertNull(read.connectFields)
    }

    @Test
    fun absentPermissionNeverQueriesCompositionAndDoesNotRequestItSilently() = runBlocking {
        val reader = sdk(granted = { false }, read = { throw AssertionError("Unauthorized read") })
        val outcome = readSamsungSource(reader) { connected }
        assertEquals(DirectAccess.REQUESTABLE, outcome.direct)
        assertEquals(connected.records, outcome.records)
    }

    @Test
    fun permissionRevokedDuringReadDropsTheEntireBatch() = runBlocking {
        var granted = true
        val reader = sdk(
            granted = { granted },
            read = { granted = false; direct },
        )
        val outcome = readSamsungSource(reader) { connected }
        assertEquals(DirectAccess.REQUESTABLE, outcome.direct)
        assertEquals(connected.records, outcome.records)
        assertTrue(outcome.records.all { it.muscleKg == null })
    }

    @Test
    fun unavailableSdkOrReadFailureIsClearlyIdentifiedAsConnect() = runBlocking {
        for (reader in listOf(sdk(granted = { throw SecurityException() }), sdk(read = { error("offline") }))) {
            val outcome = readSamsungSource(reader) { connected }
            assertEquals(DirectAccess.UNAVAILABLE, outcome.direct)
            assertEquals(connected.records, outcome.records)
            assertEquals(connected.fields, outcome.connectFields)
        }
    }

    @Test
    fun successfulEmptyDirectQueryDoesNotConsultAnotherProvider() = runBlocking {
        val read = readSamsungSource(sdk(read = { emptyList() })) { throw AssertionError("Unexpected fallback") }
        assertEquals(DirectAccess.GRANTED, read.direct)
        assertTrue(read.records.isEmpty())
    }

    @Test
    fun leavingTheActivityCannotTriggerAFallbackAfterCancellation() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                readSamsungSource(sdk(read = { throw CancellationException() })) {
                    throw AssertionError("Unexpected fallback after cancellation")
                }
            }
        }
    }

    private fun sdk(
        granted: suspend () -> Boolean = { true },
        read: suspend () -> List<Measurement> = { direct },
    ) = SamsungDirect(granted, read) { throw AssertionError("Unexpected permission prompt") }
}
