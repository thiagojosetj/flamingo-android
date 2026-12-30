package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthReadTest {
    private val now = Instant.parse("2026-09-10T15:00:00Z")
    private val today = LocalDate.parse("2026-09-10")
    private val zone = ZoneId.of("America/Sao_Paulo")

    @Test
    fun revokingAnEarlierFieldDuringAnotherReadDiscardsTheWholeBatch() {
        val grants = linkedSetOf(Field.WEIGHT_KG, Field.WATER_KG)
        val queried = mutableListOf<Field>()
        assertThrows(SecurityException::class.java) {
            runBlocking {
                readAuthorizedHealthDays({ grants }, now, zone) { field, _ ->
                    queried += field
                    if (field == Field.WATER_KG) grants.remove(Field.WEIGHT_KG)
                    HealthPage(listOf(point(field, if (field == Field.WEIGHT_KG) 72.0 else 40.0)))
                }
            }
        }
        assertEquals(listOf(Field.WEIGHT_KG, Field.WATER_KG), queried)
    }

    @Test
    fun newPermissionsWaitForTheNextSyncEvenIfTheProviderReusesItsSet() = runBlocking {
        val grants = mutableSetOf(Field.FAT_PERCENT)
        val result = readAuthorizedHealthDays({ grants }, now, zone) { field, token ->
            assertEquals(Field.FAT_PERCENT, field)
            grants.add(Field.WATER_KG)
            if (token == null) HealthPage(emptyList(), "last") else HealthPage(listOf(point(field, 20.5)))
        }
        assertEquals(setOf(Field.FAT_PERCENT), result.fields)
        assertEquals(listOf(Measurement(today, fatPercent = 20.5)), result.records)
    }

    @Test
    fun aMissingGrantIsReportedBeforeOpeningAnyPage() {
        assertThrows(SecurityException::class.java) {
            runBlocking {
                readAuthorizedHealthDays({ emptySet() }, now, zone) { _, _ -> error("Unexpected read") }
            }
        }
    }

    @Test
    fun noPermissionsDoesNotAccessProvider() = runBlocking {
        val result = readHealthDays(emptySet(), now, zone) { _, _ ->
            error("Unexpected read")
        }
        assertTrue(result.isEmpty())
    }

    @Test
    fun partialPermissionFollowsPagesAndKeepsLeanMassDistinctFromMuscle() = runBlocking {
        val tokens = mutableListOf<String?>()
        val result = readHealthDays(setOf(Field.LEAN_KG), now, zone) { field, token ->
            assertEquals(Field.LEAN_KG, field)
            tokens.add(token)
            when (token) {
                null -> HealthPage(listOf(point(field, 51.4)), "second")
                "second" -> HealthPage(
                    listOf(
                        point(field, 48.0, now.minusSeconds(86_400)),
                        point(Field.FAT_PERCENT, 20.0),
                    ),
                )
                else -> error("Unexpected token")
            }
        }
        assertEquals(listOf(null, "second"), tokens)
        assertEquals(
            listOf(Measurement(today.minusDays(1), leanKg = 48.0), Measurement(today, leanKg = 51.4)),
            result,
        )
    }

    @Test
    fun rejectsOtherAppsAndDoesNotCombineDaysAcrossMidnight() = runBlocking {
        val stamp = Instant.parse("2026-09-10T01:00:00Z")
        val result = readHealthDays(setOf(Field.WEIGHT_KG, Field.FAT_PERCENT), now, zone) { field, _ ->
            when (field) {
                Field.WEIGHT_KG -> HealthPage(
                    listOf(
                        point(field, 70.5, stamp),
                        point(field, 81.0, stamp.plusSeconds(60), origin = "other.app"),
                    ),
                )
                Field.FAT_PERCENT -> HealthPage(listOf(point(field, 20.4, stamp, ZoneOffset.UTC)))
                else -> error("Unexpected type")
            }
        }
        assertEquals(
            listOf(
                Measurement(today.minusDays(1), weightKg = 70.5),
                Measurement(today, fatPercent = 20.4),
            ),
            result,
        )
    }

    @Test
    fun latestValidValueWinsEvenWhenPagesAreOutOfOrder() = runBlocking {
        val stamp = now.minusSeconds(3600)
        val result = readHealthDays(setOf(Field.WEIGHT_KG), now, zone) { field, _ ->
            HealthPage(
                listOf(
                    point(field, 72.0, stamp, modifiedAt = stamp.plusSeconds(100)),
                    point(field, 70.0, stamp),
                    point(field, 69.0, stamp.minusSeconds(1)),
                    point(field, Double.NaN, stamp.plusSeconds(1)),
                    point(field, -1.0, stamp.plusSeconds(2)),
                    point(field, 73.0, now.plusSeconds(60)),
                    point(field, 65.0, now.minusSeconds(31 * 86_400L)),
                ),
            )
        }
        assertEquals(listOf(Measurement(today, weightKg = 72.0)), result)
    }

    @Test
    fun rejectsMassGreaterThanWeightAndRetainsOtherMetrics() = runBlocking {
        val metrics = mapOf(
            Field.WEIGHT_KG to 70.0,
            Field.WATER_KG to 40.0,
            Field.FAT_PERCENT to 25.0,
            Field.LEAN_KG to 80.0,
        )
        val result = readHealthDays(metrics.keys, now, zone) { field, _ ->
            HealthPage(listOf(point(field, metrics.getValue(field))))
        }
        assertEquals(listOf(Measurement(today, 70.0, 25.0, waterKg = 40.0)), result)
    }

    @Test
    fun aRevocationMidReadCannotDeliverAPartialResult() {
        assertThrows(SecurityException::class.java) {
            runBlocking {
                readHealthDays(setOf(Field.WEIGHT_KG), now, zone) { field, token ->
                    if (token != null) throw SecurityException()
                    HealthPage(listOf(point(field, 66.0)), "next")
                }
            }
        }
    }

    @Test
    fun failsOnRepeatingPageTokens() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                readHealthDays(setOf(Field.WEIGHT_KG), now, zone) { _, _ ->
                    HealthPage(emptyList(), "same")
                }
            }
        }
    }

    private fun point(
        field: Field,
        value: Double,
        time: Instant = now.minusSeconds(10),
        offset: ZoneOffset? = null,
        origin: String = "com.sec.android.app.shealth",
        modifiedAt: Instant = time,
    ) = HealthPoint(field, value, time, offset, origin, modifiedAt)
}
