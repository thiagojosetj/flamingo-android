package br.com.thiagojose.flamingo.health

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.data.Entry
import br.com.thiagojose.flamingo.data.Origin
import br.com.thiagojose.flamingo.data.planImport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SamsungCompositionTest {
    private val now = Instant.parse("2026-09-10T15:00:00Z")
    private val today = LocalDate.of(2026, 9, 10)
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val samsung = "com.sec.android.app.shealth"

    @Test
    fun skeletonAndLeanAreDistinctAndTheMassFromTheWatchWinsOverItsRoundedRatio() = runBlocking {
        val point = SamsungComposition(
            now, ZoneOffset.UTC, samsung, weightKg = 80f,
            fatPercent = 21.3f, fatKg = 16f, skeletalKg = 32.1f, skeletalPercent = 40f,
            totalWaterLitres = 44.5f, leanKg = 63f,
        )
        val rows = readSamsungDays(now, zone) { SamsungPage(listOf(point)) }
        assertEquals(listOf(Measurement(today, 80.0, 21.3, 32.1, 44.5, 63.0)), rows)
    }

    @Test
    fun derivesOnlyFromTheSameObservationAndNeverTreatsLeanAsSkeletal() = runBlocking {
        val previous = SamsungComposition(
            now.minusSeconds(86_400), null, samsung, weightKg = 80f,
            fatKg = 16f, skeletalPercent = 35f, leanKg = 64f,
        )
        val latest = SamsungComposition(now, null, samsung, weightKg = 70f, leanKg = 52f)
        val rows = readSamsungDays(now, zone) { SamsungPage(listOf(latest, previous)) }
        assertEquals(
            listOf(
                Measurement(today.minusDays(1), 80.0, 20.0, muscleKg = 28.0, leanKg = 64.0),
                Measurement(today, 70.0, leanKg = 52.0),
            ),
            rows,
        )
    }

    @Test
    fun filtersUntrustedAndInvalidReadingsAndUsesMeasurementOffsetAcrossPages() = runBlocking {
        val midnight = Instant.parse("2026-09-10T01:00:00Z")
        val rows = readSamsungDays(now, zone) { token ->
            when (token) {
                null -> SamsungPage(
                    listOf(
                        SamsungComposition(midnight, null, samsung, 73f, skeletalKg = 29f),
                        SamsungComposition(midnight, ZoneOffset.UTC, samsung, 72f, leanKg = 49f),
                        SamsungComposition(now, null, "other.app", 90f),
                        SamsungComposition(now, null, null, 95f),
                        SamsungComposition(now, null, samsung, null),
                        SamsungComposition(now.minusSeconds(31 * 86_400L), null, samsung, 85f),
                        SamsungComposition(now.plusSeconds(10), null, samsung, 99f),
                    ),
                    "next",
                )
                "next" -> SamsungPage(
                    listOf(
                        SamsungComposition(
                            midnight, ZoneOffset.UTC, samsung, 71f, fatPercent = 22f,
                            skeletalKg = 92f, totalWaterLitres = Float.NaN, updatedAt = now,
                        ),
                        SamsungComposition(now.minusSeconds(5), null, samsung, Float.NaN),
                    ),
                )
                else -> error("Unexpected page")
            }
        }
        assertEquals(
            listOf(Measurement(today.minusDays(1), 73.0, muscleKg = 29.0), Measurement(today, 71.0, 22.0)),
            rows,
        )
    }

    @Test
    fun aRepeatedTokenCannotProduceAPartialImport() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { readSamsungDays(now, zone) { SamsungPage(emptyList(), "loop") } }
        }
    }

    @Test
    fun automaticImportKeepsManualFieldsAndSkippedDeletedDaysWhilePreviewCanRestoreThem() = runBlocking {
        val yesterday = today.minusDays(1)
        val existing = Entry(Measurement(today, 75.0), mapOf(Field.WEIGHT_KG to Origin.MANUAL))
        val saved = mapOf(today to existing, yesterday to null)
        val records = readSamsungDays(now, zone) {
            SamsungPage(
                listOf(
                    SamsungComposition(now, null, samsung, 72f, skeletalKg = 29f),
                    SamsungComposition(now.minusSeconds(86_400), null, samsung, 73f),
                ),
            )
        }
        val automatic = planImport(saved, records, Origin.SAMSUNG_DIRECT_AUTO, today)
        assertEquals(Measurement(today, 75.0, muscleKg = 29.0), automatic.writes.single().measurement)
        assertEquals(Origin.MANUAL, automatic.writes.single().origins[Field.WEIGHT_KG])
        assertEquals(Origin.SAMSUNG_DIRECT, automatic.writes.single().origins[Field.MUSCLE_KG])
        assertEquals(1, planImport(saved, records, Origin.SAMSUNG_DIRECT, today).report.inserted)
    }
}
