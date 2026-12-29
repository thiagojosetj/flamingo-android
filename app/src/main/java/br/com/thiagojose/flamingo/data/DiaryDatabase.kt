package br.com.thiagojose.flamingo.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import br.com.thiagojose.flamingo.core.Field
import java.time.LocalDate

private const val TABLE = "diary"
private const val DAY = "epoch_day"
private const val VERSION = 1

// Identificadores estáveis, independentes da posição dos enums e de traduções.
private val columns = mapOf(
    Field.WEIGHT_KG to "weight_kg",
    Field.FAT_PERCENT to "fat_percent",
    Field.MUSCLE_KG to "muscle_kg",
    Field.WATER_KG to "water_kg",
    Field.LEAN_KG to "lean_kg",
)

private val originCodes = mapOf(
    Origin.MANUAL to "manual",
    Origin.SAMSUNG to "samsung",
    Origin.SAMSUNG_DIRECT to "samsung_direct",
    Origin.SAMSUNG_CSV to "samsung_csv",
    Origin.BACKUP to "backup",
)
private val originsByCode = originCodes.entries.associate { (origin, code) -> code to origin }
private val projection = (listOf(DAY) + columns.values.flatMap { listOf(it, "${it}_origin") }).toTypedArray()

internal class DiaryDatabase(context: Context, name: String?) :
    SQLiteOpenHelper(context.applicationContext, name, null, VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        if (!db.isReadOnly) {
            db.rawQuery("PRAGMA secure_delete = ON", null).use { it.moveToFirst() }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val pairs = columns.values.joinToString { column ->
            "$column REAL, ${column}_origin TEXT CHECK (($column IS NULL) = (${column}_origin IS NULL))"
        }
        db.execSQL("CREATE TABLE $TABLE ($DAY INTEGER PRIMARY KEY, $pairs)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Falta uma migração do diário da versão $oldVersion para a versão $newVersion.")
    }
}

/** Uma linha com apenas a data registra a exclusão sem guardar nenhuma medida. */
internal fun SQLiteDatabase.readDays(range: ClosedRange<LocalDate>? = null): Map<LocalDate, Entry?> {
    val selection = range?.let { "$DAY BETWEEN ? AND ?" }
    val args = range?.let { arrayOf(it.start.toEpochDay().toString(), it.endInclusive.toEpochDay().toString()) }
    val days = linkedMapOf<LocalDate, Entry?>()
    query(TABLE, projection, selection, args, null, null, "$DAY DESC").use { cursor ->
        while (cursor.moveToNext()) {
            val date = LocalDate.ofEpochDay(cursor.getLong(0))
            val values = mutableMapOf<Field, Double>()
            val origins = mutableMapOf<Field, Origin>()
            columns.keys.forEachIndexed { index, field ->
                val valueColumn = 1 + index * 2
                if (!cursor.isNull(valueColumn)) {
                    values[field] = cursor.getDouble(valueColumn)
                    val code = cursor.getString(valueColumn + 1)
                    origins[field] = checkNotNull(originsByCode[code]) { "Origem desconhecida no diário." }
                }
            }
            days[date] = if (values.isEmpty()) null else Entry(measurementOn(date, values), origins.toMap())
        }
    }
    return days
}

internal fun SQLiteDatabase.writeDay(date: LocalDate, entry: Entry?) {
    val row = ContentValues().apply {
        put(DAY, date.toEpochDay())
        if (entry != null) {
            require(entry.measurement.date == date)
            for ((field, value) in entry.measurement.values()) {
                val column = columns.getValue(field)
                put(column, value)
                put("${column}_origin", originCodes.getValue(entry.origins.getValue(field)))
            }
        }
    }
    replaceOrThrow(TABLE, null, row)
}

internal fun SQLiteDatabase.clearDays() {
    delete(TABLE, null, null)
}
