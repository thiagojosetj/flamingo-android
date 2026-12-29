package br.com.thiagojose.flamingo.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.io.Closeable
import java.time.LocalDate

/** API síncrona para uso fora da thread principal. Nos testes, um nome nulo cria uma base em memória. */
class DiaryStore internal constructor(context: Context, databaseName: String?) : Closeable {
    constructor(context: Context) : this(context, "flamingo.db")

    private val helper = DiaryDatabase(context, databaseName)

    @Synchronized
    fun entries(): List<Entry> = helper.readableDatabase.readDays().values.filterNotNull()

    /** Acrescenta ou atualiza somente as medidas fornecidas. */
    fun saveManual(measurement: Measurement) = saveManual(measurement, measurement.values().keys)

    /** Um campo editado com valor nulo remove a medida e sua origem. */
    @Synchronized
    fun saveManual(measurement: Measurement, editedFields: Set<Field>) {
        helper.writableDatabase.transaction {
            val date = measurement.date
            val previous = readDays(date..date)[date]
            val result = manualEntry(previous, measurement, editedFields, LocalDate.now())
            if (result != previous) writeDay(date, result)
        }
    }

    @Synchronized
    fun delete(date: LocalDate) {
        // A viagem para outro fuso pode deixar a última pesagem à frente do calendário local.
        helper.writableDatabase.transaction {
            if (readDays(date..date)[date] != null) writeDay(date, null)
        }
    }

    /** Limpa também as datas excluídas. O chamador deve antes desativar a sincronização automática. */
    @Synchronized
    fun clear() {
        helper.writableDatabase.clearDays()
    }

    @Synchronized
    fun preview(records: List<Measurement>, origin: Origin): ImportReport =
        helper.readableDatabase.plan(records, origin).report

    @Synchronized
    fun importRecords(records: List<Measurement>, origin: Origin): ImportReport =
        helper.writableDatabase.transaction {
            val plan = plan(records, origin)
            for (entry in plan.writes) writeDay(entry.measurement.date, entry)
            plan.report
        }

    @Synchronized
    override fun close() = helper.close()
}

private fun SQLiteDatabase.plan(records: List<Measurement>, origin: Origin): ImportPlan {
    val current = if (records.isEmpty()) {
        emptyMap()
    } else {
        readDays(records.minOf { it.date }..records.maxOf { it.date })
    }
    return planImport(current, records, origin, LocalDate.now())
}

private inline fun <T> SQLiteDatabase.transaction(block: SQLiteDatabase.() -> T): T {
    beginTransaction()
    try {
        val result = block()
        setTransactionSuccessful()
        return result
    } finally {
        endTransaction()
    }
}
