package br.com.thiagojose.flamingo.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiaryStoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2024, 2, 29)
    private val record = Measurement(day, weightKg = 78.123456, fatPercent = 18.25)

    @Test
    fun previewIsReadOnlyAndTheReportMatchesTheActualImport() {
        DiaryStore(context, null).use { store ->
            store.saveManual(Measurement(day, weightKg = 79.0))
            val before = store.entries()
            val input = listOf(record, record.copy(date = day.minusDays(1)), Measurement(day))
            val report = store.preview(input, Origin.SAMSUNG)
            assertEquals(ImportReport(1, 1, 0, 1), report)
            assertEquals(before, store.entries())
            assertEquals(report, store.importRecords(input, Origin.SAMSUNG))
            assertEquals(ImportReport(0, 0, 2, 1), store.importRecords(input, Origin.SAMSUNG))
            assertEquals(79.0, store.entries().first().measurement.weightKg)
        }
    }

    @Test
    fun confirmationReevaluatesManualEditsAfterPreview() {
        DiaryStore(context, null).use { store ->
            assertEquals(1, store.preview(listOf(record), Origin.BACKUP).inserted)
            store.saveManual(Measurement(day, fatPercent = 22.0))
            assertEquals(1, store.importRecords(listOf(record), Origin.BACKUP).updated)
            val result = store.entries().single()
            assertEquals(22.0, result.measurement.fatPercent)
            assertEquals(Origin.MANUAL, result.origins[Field.FAT_PERCENT])
            assertEquals(Origin.BACKUP, result.origins[Field.WEIGHT_KG])
        }
    }

    @Test
    fun directFieldsRoundTripBesideExistingHealthConnectCodesWithoutASchemaChange() {
        withTestDatabase { name ->
            DiaryStore(context, name).use { it.entries() }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                assertEquals(1, db.version)
                db.execSQL(
                    "INSERT INTO diary(epoch_day, weight_kg, weight_kg_origin, fat_percent, fat_percent_origin) " +
                        "VALUES (?, 78, 'samsung', 19, 'samsung')",
                    arrayOf(day.toEpochDay()),
                )
            }
            DiaryStore(context, name).use { store ->
                assertEquals(Origin.SAMSUNG, store.entries().single().origins[Field.WEIGHT_KG])
                val watch = Measurement(day, weightKg = 80.0, muscleKg = 30.0)
                assertEquals(1, store.importRecords(listOf(watch), Origin.SAMSUNG_DIRECT_AUTO).updated)
            }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                assertEquals(1, db.version)
                db.rawQuery("SELECT weight_kg_origin, fat_percent_origin, muscle_kg_origin FROM diary", null).use {
                    assertTrue(it.moveToFirst())
                    assertEquals("samsung_direct", it.getString(0))
                    assertEquals("samsung", it.getString(1))
                    assertEquals("samsung_direct", it.getString(2))
                }
            }
            DiaryStore(context, name).use { store ->
                store.importRecords(listOf(Measurement(day, 70.0, 20.0)), Origin.SAMSUNG_AUTO)
                assertEquals(Measurement(day, 80.0, 20.0, 30.0), store.entries().single().measurement)
                store.delete(day)
                assertEquals(1, store.importRecords(listOf(record), Origin.SAMSUNG_DIRECT_AUTO).unchanged)
                assertTrue(store.entries().isEmpty())
            }
        }
    }

    @Test
    fun partialEditsRetainPrecisionAndOriginAfterReopeningInDateOrder() {
        withTestDatabase { name ->
            val old = Measurement(LocalDate.of(1969, 12, 31), 73.0)
            val partial = Measurement(day.minusDays(1), muscleKg = 32.0, waterKg = 44.0, leanKg = 63.5)
            DiaryStore(context, name).use { store ->
                store.importRecords(listOf(old, record, partial), Origin.SAMSUNG_CSV)
                store.saveManual(Measurement(day, 78.12, 20.0), setOf(Field.FAT_PERCENT))
            }
            DiaryStore(context, name).use { store ->
                val saved = store.entries()
                assertEquals(listOf(record.copy(fatPercent = 20.0), partial, old), saved.map { it.measurement })
                assertEquals(Origin.SAMSUNG_CSV, saved.first().origins[Field.WEIGHT_KG])
                assertEquals(Origin.MANUAL, saved.first().origins[Field.FAT_PERCENT])
                assertEquals(Origin.SAMSUNG_CSV, saved[1].origins[Field.MUSCLE_KG])
            }
        }
    }

    @Test
    fun invalidEditsLeaveThePreviousStateIntact() {
        DiaryStore(context, null).use { store ->
            store.saveManual(record)
            val before = store.entries()
            assertThrows(IllegalArgumentException::class.java) {
                store.saveManual(Measurement(day, waterKg = 92.0))
            }
            assertThrows(IllegalArgumentException::class.java) {
                store.saveManual(Measurement(day), setOf(Field.WEIGHT_KG, Field.FAT_PERCENT))
            }
            assertThrows(IllegalArgumentException::class.java) {
                store.saveManual(record.copy(date = LocalDate.now().plusDays(1)))
            }
            assertEquals(before, store.entries())
            store.saveManual(Measurement(day), setOf(Field.FAT_PERCENT))
            assertEquals(mapOf(Field.WEIGHT_KG to Origin.MANUAL), store.entries().single().origins)
        }
    }

    @Test
    fun deletionRetainsOnlyTheDateAndSurvivesAutomaticSyncUntilExplicitRestore() {
        withTestDatabase { name ->
            DiaryStore(context, name).use { store ->
                store.importRecords(listOf(record), Origin.SAMSUNG_AUTO)
                store.delete(day)
                assertTrue(store.entries().isEmpty())
            }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.rawQuery("SELECT * FROM diary", null).use { cursor ->
                    assertEquals(1, cursor.count)
                    assertTrue(cursor.moveToFirst())
                    for (column in 0 until cursor.columnCount) {
                        if (cursor.getColumnName(column) != "epoch_day") assertTrue(cursor.isNull(column))
                    }
                }
            }
            DiaryStore(context, name).use { store ->
                val automatic = store.importRecords(listOf(record), Origin.SAMSUNG_AUTO)
                assertEquals(ImportReport(0, 0, 1, 0), automatic)
                assertTrue(store.entries().isEmpty())
                assertEquals(1, store.importRecords(listOf(record), Origin.SAMSUNG).inserted)
                assertEquals(record, store.entries().single().measurement)
            }
        }
    }

    @Test
    fun clearRemovesBothEntriesAndSuppressedDates() {
        DiaryStore(context, null).use { store ->
            store.saveManual(record)
            store.saveManual(record.copy(date = day.minusDays(1)))
            store.delete(day)
            store.clear()
            assertTrue(store.entries().isEmpty())
            assertEquals(1, store.preview(listOf(record), Origin.SAMSUNG_AUTO).inserted)
        }
    }

    @Test
    fun travelCanMoveTheCalendarBehindARecordWithoutPreventingDeletion() {
        withTestDatabase { name ->
            val tomorrow = LocalDate.now().plusDays(1)
            DiaryStore(context, name).use { it.saveManual(record) }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL("UPDATE diary SET epoch_day = ?", arrayOf(tomorrow.toEpochDay()))
            }
            DiaryStore(context, name).use { store ->
                assertEquals(tomorrow, store.entries().single().measurement.date)
                store.delete(tomorrow)
                assertTrue(store.entries().isEmpty())
                store.delete(day)
                assertEquals(1, store.preview(listOf(record), Origin.SAMSUNG_AUTO).inserted)
            }
        }
    }

    @Test
    fun aDatabaseErrorRollsBackEarlierWritesFromTheSameBatch() {
        withTestDatabase { name ->
            val original = record.copy(date = day.minusDays(2))
            DiaryStore(context, name).use { it.saveManual(original) }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                db.execSQL(
                    """CREATE TRIGGER fail_second BEFORE INSERT ON diary
                        WHEN NEW.epoch_day = ${day.toEpochDay()}
                        BEGIN SELECT RAISE(ABORT, 'Synthetic failure'); END""",
                )
            }
            DiaryStore(context, name).use { store ->
                val items = listOf(record.copy(date = day.minusDays(1)), record)
                assertEquals(2, store.preview(items, Origin.SAMSUNG).inserted)
                assertThrows(SQLiteException::class.java) { store.importRecords(items, Origin.SAMSUNG) }
                assertEquals(original, store.entries().single().measurement)
            }
        }
    }

    /** Cada teste em disco recebe uma base descartável própria, sem abrir a base do aplicativo. */
    private fun withTestDatabase(block: (String) -> Unit) {
        val name = "test-diary-${UUID.randomUUID()}.db"
        try {
            block(name)
        } finally {
            context.deleteDatabase(name)
        }
    }
}
