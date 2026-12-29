package br.com.thiagojose.flamingo.diary

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.data.measurementOn
import br.com.thiagojose.flamingo.data.values
import java.time.LocalDate

fun Double.editText(): String = number(this, 2).trimEnd('0').trimEnd(',')

/** Valores originais mantêm a precisão e a origem até uma mudança real no campo. */
class MeasurementDraft(
    val date: LocalDate,
    val original: Measurement? = null,
    val text: Map<Field, String> = original?.values().orEmpty().mapValues { it.value.editText() },
) {
    init { require(original == null || original.date == date) }

    fun edit(field: Field, input: String) = MeasurementDraft(date, original, text + (field to input))

    fun validate(): DraftResult {
        val previous = original?.values().orEmpty()
        val values = previous.toMutableMap()
        val errors = mutableMapOf<Field, String>()
        val changed = mutableSetOf<Field>()
        for ((field, raw) in text) {
            if (field == Field.HEIGHT_CM) continue
            val input = raw.trim()
            if (input == previous[field]?.editText().orEmpty()) continue
            if (input.isEmpty()) {
                values.remove(field)
            } else {
                val value = field.parse(input)
                if (value == null) {
                    errors[field] = field.hint + ". Use até 2 casas decimais."
                    continue
                }
                if (previous[field] == value) continue
                values[field] = value
            }
            changed.add(field)
        }
        val measurement = measurementOn(date, values)
        if (measurement.weightKg == null && (original == null || measurement.isEmpty)) {
            errors.putIfAbsent(Field.WEIGHT_KG, "Informe o peso em kg.")
        }
        for (field in measurement.invalidFields()) {
            errors.putIfAbsent(field, "Essa medida não pode ser maior que o peso.")
        }
        return DraftResult(measurement, changed, errors)
    }
}

class DraftResult(
    val measurement: Measurement,
    val editedFields: Set<Field>,
    val errors: Map<Field, String>,
) {
    val valid: Boolean get() = errors.isEmpty() && !measurement.isEmpty
}
