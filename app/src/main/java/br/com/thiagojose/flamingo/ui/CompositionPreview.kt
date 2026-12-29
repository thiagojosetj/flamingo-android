package br.com.thiagojose.flamingo.ui

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.data.values
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import br.com.thiagojose.flamingo.diary.editText
import br.com.thiagojose.flamingo.health.CompositionRead

internal class CompositionPreview(
    draft: MeasurementDraft,
    read: CompositionRead,
    edits: Map<Field, String> = emptyMap(),
    sourcePaused: Boolean = false,
    refillCleared: Boolean = false,
) {
    // Never undo an intentional removal or round a value that already exists in the diary.
    private val saved = draft.original?.values().orEmpty().keys
    val cleared = draft.text.filterValues { it.isBlank() }.keys.intersect(read.values.keys) - saved
    private val keep = saved + if (refillCleared) draft.text.keys - cleared else draft.text.keys
    val preserved = read.values.keys.intersect(keep)
    val suggestions = (read.values - keep).mapValues { (field, amount) -> edits[field] ?: amount.editText() }
    private val selected = suggestions.filterValues { it.isNotBlank() }
    private val review = MeasurementDraft(draft.date, draft.original, draft.text + selected)
    val matchesDay = read.matchesDay(draft.date)

    // A partial selection may be reviewed before entering the weight required to save a new day.
    val errors = review.validate().errors.filterKeys { field ->
        field != Field.WEIGHT_KG || !review.text[field].isNullOrBlank()
    }
    val accepted: Map<Field, String> =
        if (!sourcePaused && matchesDay && read.ambiguous.isEmpty() && errors.isEmpty()) {
            selected.mapValues { (_, text) -> text.trim().replace('.', ',') }
        } else {
            emptyMap()
        }
}
