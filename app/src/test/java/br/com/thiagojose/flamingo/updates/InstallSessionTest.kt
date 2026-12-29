package br.com.thiagojose.flamingo.updates

import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InstallSessionTest {
    private var allowed = true
    private val events = mutableListOf<String>()

    private suspend fun install(
        fail: String? = null,
        prepared: (Int) -> Unit = {},
        copy: suspend () -> Unit = {},
    ) = submitOwnSession(
        allowed = { allowed },
        create = {
            events += "create"
            if (fail == "create") throw IOException()
            83
        },
        open = { id ->
            events += "open $id"
            if (fail == "open") throw IOException()
            Closeable {
                events += "close"
                if (fail == "close") throw IOException()
            }
        },
        abandon = { events += "abandon $it" },
        prepared = prepared,
        write = {
            events += "write"
            if (fail == "write") throw IOException()
            copy()
        },
        commit = {
            events += "commit"
            if (fail == "commit") throw IOException()
        },
    )

    @Test
    fun returnsSubmittedIdWithoutAbandoningEvenIfClosingTheHandleFails() {
        assertEquals(83, runBlocking { install("close") })
        assertEquals(listOf("create", "open 83", "write", "commit", "close"), events)
    }

    @Test
    fun rejectsBeforeCreatingASessionIfConsentIsMissing() {
        allowed = false
        assertThrows(IllegalStateException::class.java) { runBlocking { install() } }
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun droppingConsentAfterTransferAbandonsTheOwnedSessionRatherThanSubmitting() {
        assertThrows(IllegalStateException::class.java) { runBlocking { install { allowed = false } } }
        assertEquals(listOf("create", "open 83", "write", "close", "abandon 83"), events)
    }

    @Test
    fun persistsOnlyAPreparedSessionAndChecksConsentAgainBeforeCommit() {
        val attempts = mutableListOf<Int>()
        assertThrows(IOException::class.java) {
            runBlocking { install("write", prepared = { attempts.add(it) }) }
        }
        assertEquals(emptyList<Int>(), attempts)
        events.clear()
        assertThrows(IllegalStateException::class.java) {
            runBlocking { install(prepared = { attempts.add(it); allowed = false }) }
        }
        assertEquals(listOf(83), attempts)
        assertEquals(listOf("create", "open 83", "write", "close", "abandon 83"), events)
    }

    @Test
    fun cancellationBetweenWriteAndCommitAbandonsOnlyOurSession() {
        assertThrows(CancellationException::class.java) {
            runBlocking { install { currentCoroutineContext().cancel() } }
        }
        assertEquals(listOf("create", "open 83", "write", "close", "abandon 83"), events)
    }

    @Test
    fun neverAbandonsAnUnknownSessionAndCleansUpEveryPreCommitFailure() {
        val expected = mapOf(
            "create" to listOf("create"),
            "open" to listOf("create", "open 83", "abandon 83"),
            "write" to listOf("create", "open 83", "write", "close", "abandon 83"),
            "commit" to listOf("create", "open 83", "write", "commit", "close", "abandon 83"),
        )
        for ((stage, sequence) in expected) {
            events.clear()
            assertThrows(IOException::class.java) { runBlocking { install(stage) } }
            assertEquals(sequence, events)
        }
    }
}
