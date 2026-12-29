package br.com.thiagojose.flamingo.data

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import java.time.LocalDate

internal val FIRST_DAY: LocalDate = LocalDate.of(1900, 1, 1)

/** Aplica somente os campos editados ao estado atual, sem arredondar ou reaplicar o restante do formulário. */
internal fun manualEntry(
    existing: Entry?,
    measurement: Measurement,
    editedFields: Set<Field>,
    today: LocalDate,
): Entry {
    val date = measurement.date
    require(date in FIRST_DAY..today) { "Confira a data da medição." }
    require(existing == null || existing.measurement.date == date)
    require(Field.HEIGHT_CM !in editedFields) { "Salve a altura no perfil." }

    val patch = measurement.values()
    val values = existing?.measurement?.values().orEmpty().toMutableMap()
    val origins = existing?.origins.orEmpty().toMutableMap()
    for (field in editedFields) {
        val value = patch[field]
        if (value == null) {
            values.remove(field)
            origins.remove(field)
        } else {
            values[field] = value
            origins[field] = Origin.MANUAL
        }
    }
    require(values.isNotEmpty()) { "Mantenha uma medida ou exclua o registro do dia." }
    return Entry(measurementOn(date, values), origins.toMap())
}

internal class ImportPlan(val writes: List<Entry>, val report: ImportReport)

/** Uma data presente com valor nulo é um dia excluído que a sincronização automática deve ignorar. */
internal fun planImport(
    current: Map<LocalDate, Entry?>,
    records: List<Measurement>,
    origin: Origin,
    today: LocalDate,
): ImportPlan {
    require(origin != Origin.MANUAL) { "Use o formulário para edições manuais." }
    val source = origin.automaticSource ?: origin
    val days = linkedMapOf<LocalDate, MutableMap<Field, Double>>()
    var rejected = 0
    var unchanged = 0
    for (record in records) {
        val date = record.date
        if (date !in FIRST_DAY..today || record.isEmpty || record.invalidFields().isNotEmpty()) {
            rejected++
            continue
        }
        if (origin.automaticSource != null && date in current && current[date] == null) {
            unchanged++
            continue
        }
        if (date in days) unchanged++
        val fields = days.getOrPut(date) { mutableMapOf() }
        for ((field, value) in record.values()) {
            if (source != Origin.BACKUP || field !in fields) fields[field] = value
        }
    }

    val writes = mutableListOf<Entry>()
    var inserted = 0
    for ((date, patch) in days) {
        val previous = current[date]
        val values = previous?.measurement?.values().orEmpty().toMutableMap()
        val origins = previous?.origins.orEmpty().toMutableMap()
        for ((field, value) in patch) {
            if (source.canReplace(origins[field])) {
                values[field] = value
                origins[field] = source
            }
        }
        // Uma massa compatível com o peso importado pode exceder o peso manual protegido.
        val merged = measurementOn(date, values)
        if (merged.invalidFields().isNotEmpty()) {
            rejected++
            continue
        }
        val entry = Entry(merged, origins.toMap())
        if (entry == previous) {
            unchanged++
        } else {
            writes += entry
            if (previous == null) inserted++
        }
    }
    return ImportPlan(writes, ImportReport(inserted, writes.size - inserted, unchanged, rejected))
}

private fun Origin.canReplace(previous: Origin?): Boolean = when (this) {
    Origin.BACKUP -> previous == null
    Origin.SAMSUNG_CSV -> previous == null || previous == Origin.BACKUP || previous == Origin.SAMSUNG_CSV
    Origin.SAMSUNG, Origin.SAMSUNG_AUTO ->
        previous != Origin.MANUAL && previous != Origin.SAMSUNG_DIRECT && previous != Origin.SAMSUNG_DIRECT_AUTO
    Origin.SAMSUNG_DIRECT, Origin.SAMSUNG_DIRECT_AUTO -> previous != Origin.MANUAL
    Origin.MANUAL -> false
}
