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
    fun laterWeightDoesNotHideCompositionOnFirstSyncOrChangeTheWeightsUsedForConversion() = runBlocking {
        val watch = SamsungComposition(
            now.minusSeconds(3600), null, samsung, weightKg = 80f,
            fatKg = 16f, skeletalPercent = 40f, totalWaterLitres = 44f, leanKg = 64f,
        )
        val weight = SamsungComposition(now, null, samsung, weightKg = 79.8f)
        val expected = Measurement(today, 79.8, 20.0, 32.0, 44.0, 64.0)
        for ((first, last) in listOf(watch to weight, weight to watch)) {
            val rows = readSamsungDays(now, zone) { page ->
                if (page == null) SamsungPage(listOf(first), "last") else SamsungPage(listOf(last))
            }
            assertEquals(listOf(expected), rows)
        }

        val source = Origin.SAMSUNG_DIRECT_AUTO
        val original = readSamsungDays(now, zone) { SamsungPage(listOf(watch)) }
        val saved = planImport(emptyMap(), original, source, today).writes.single()
        val incremental = readSamsungDays(now, zone) { SamsungPage(listOf(weight)) }
        val updated = planImport(mapOf(today to saved), incremental, source, today).writes.single()
        assertEquals(expected, updated.measurement)
    }

    @Test
    fun latestValidValuesOfTheDaySurvivePartialReadingsButDoNotOverrideCorrections() = runBlocking {
        val initial = SamsungComposition(
            now.minusSeconds(3600), null, samsung, weightKg = 82f,
            fatPercent = 22f, skeletalKg = 33f, totalWaterLitres = 45f,
        )
        val replaced = SamsungComposition(
            now.minusSeconds(1800), null, samsung, weightKg = 81f, skeletalKg = 34f, totalWaterLitres = 46f,
        )
        val corrected = SamsungComposition(
            replaced.time, null, samsung, weightKg = 81f, totalWaterLitres = 44f, updatedAt = now,
        )
        val latest = SamsungComposition(now, null, samsung, weightKg = 80f, fatPercent = 21f)
        val points = listOf(initial, replaced, corrected, latest)
        for (order in listOf(points, points.reversed())) {
            val rows = readSamsungDays(now, zone) { SamsungPage(order) }
            assertEquals(listOf(Measurement(today, 80.0, 21.0, 33.0, 44.0)), rows)
        }
    }

    @Test
    fun firstSyncAndResyncUseTheLatestMassCompatibleWithTheFinalWeight() = runBlocking {
        val earlier = SamsungComposition(
            now.minusSeconds(3600), null, samsung, 80f, leanKg = 64f, totalWaterLitres = 42f, skeletalKg = 30f,
        )
        val middle = SamsungComposition(
            now.minusSeconds(1800), null, samsung, 80f, leanKg = 69f, totalWaterLitres = 43f, skeletalKg = 31f,
        )
        val weight = SamsungComposition(now, null, samsung, 68f)
        val source = Origin.SAMSUNG_DIRECT_AUTO
        val original = readSamsungDays(now, zone) { SamsungPage(listOf(earlier, middle)) }
        val saved = planImport(emptyMap(), original, source, today).writes.single()
        assertEquals(69.0, saved.measurement.leanKg)
        val expected = Measurement(today, 68.0, muscleKg = 31.0, waterKg = 43.0, leanKg = 64.0)
        val pages = listOf(earlier, middle) to listOf(weight)
        for ((first, last) in listOf(pages, pages.second to pages.first.reversed())) {
            val rows = readSamsungDays(now, zone) { token ->
                if (token == null) SamsungPage(first, "last") else SamsungPage(last)
            }
            assertEquals(listOf(expected), rows)
            val plan = planImport(mapOf(today to saved), rows, source, today)
            assertEquals(expected, plan.writes.single().measurement)
        }
    }

    @Test
    fun excludesMassAboveTheLatestWeightAndDoesNotBorrowMissingFieldsFromYesterday() = runBlocking {
        val points = listOf(
            SamsungComposition(now.minusSeconds(86_400), null, samsung, 80f, skeletalKg = 30f),
            SamsungComposition(now.minusSeconds(1800), null, samsung, 80f, fatPercent = 19f, leanKg = 69f),
            SamsungComposition(now, null, samsung, 68f),
        )
        val rows = readSamsungDays(now, zone) { SamsungPage(points) }
        assertEquals(Measurement(today, 68.0, 19.0), rows.last())
        assertEquals(2, rows.size)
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
