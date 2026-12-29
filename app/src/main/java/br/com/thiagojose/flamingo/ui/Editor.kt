package br.com.thiagojose.flamingo.ui

import android.app.DatePickerDialog
import android.widget.DatePicker
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.DiaryViewModel
import br.com.thiagojose.flamingo.diary.MeasurementDraft
import br.com.thiagojose.flamingo.diary.Task
import br.com.thiagojose.flamingo.diary.editText
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun DiaryCalendar(
    initial: LocalDate, today: LocalDate, dismiss: () -> Unit, selected: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val select by rememberUpdatedState(selected)
    val close by rememberUpdatedState(dismiss)
    val theme = if (isNight) android.R.style.Theme_Material_Dialog_Alert
    else android.R.style.Theme_Material_Light_Dialog_Alert
    DisposableEffect(context, initial, today, theme) {
        val zone = ZoneId.systemDefault()
        val start = initial.coerceAtMost(today)
        val dialog = DatePickerDialog(
            context, theme,
            { _: DatePicker, year, month, day -> select(LocalDate.of(year, month + 1, day)) },
            start.year, start.monthValue - 1, start.dayOfMonth,
        )
        dialog.datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.datePicker.maxDate = today.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        dialog.setButton(DatePickerDialog.BUTTON_NEGATIVE, "Cancelar") { _, _ -> dialog.dismiss() }
        dialog.setOnDismissListener { close() }
        dialog.show()
        onDispose {
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
    }
}

@Composable
internal fun Confirm(
    title: String,
    text: String,
    action: String,
    dismiss: () -> Unit,
    danger: Boolean = false,
    enabled: Boolean = true,
    accept: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title, style = fonts.headlineSmall) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = fonts.bodyMedium) },
        confirmButton = {
            TextButton(onClick = accept, enabled = enabled, modifier = Modifier.testTag("dialog_confirm")) {
                Text(action, color = if (!enabled) palette.outline else if (danger) palette.error else palette.primary)
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancelar") } },
    )
}

@Composable
internal fun Editor(state: DiaryState, model: DiaryViewModel, draft: MeasurementDraft, startWithReader: Boolean) {
    // Changing the date inside the editor must not reopen a dismissed reader.
    var reading by rememberSaveable { mutableStateOf(startWithReader || model.sharedImage != null) }
    key(draft.date) {
        var calendar by rememberSaveable { mutableStateOf(false) }
        val focus = LocalFocusManager.current
        val result = remember(draft) { draft.validate() }
        var expanded by rememberSaveable { mutableStateOf(reading) }
        var showErrors by remember { mutableStateOf(false) }
        var delete by remember { mutableStateOf(false) }
        var discard by remember { mutableStateOf(false) }
        var changeTo by remember { mutableStateOf<LocalDate?>(null) }
        val exists = draft.original != null
        val changed = draft.text != MeasurementDraft(draft.date, draft.original).text
        val source = state.entries.find { it.measurement.date == draft.date }
        val previous = state.entries.firstOrNull { it.measurement.date < draft.date && it.measurement.weightKg != null }
        fun close() {
            if (!state.busy) {
                if (changed) discard = true else model.closeEditor()
            }
        }
        fun save() {
            if (state.busy) return
            focus.clearFocus()
            if (result.valid) model.save()
            else {
                showErrors = true
                if (result.errors.keys.any { it != Field.WEIGHT_KG }) expanded = true
            }
        }
        BackHandler { close() }
        Box(Modifier.imePadding()) {
            Page {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (exists) "Editar registro" else "Nova pesagem", Modifier.weight(1f), style = fonts.headlineMedium)
                    IconButton(onClick = ::close) { Glyph(R.drawable.ic_x, description = "Fechar registro") }
                }
                Panel(padding = 0.dp, gap = 0.dp) {
                    Item(
                        R.drawable.ic_calendar_days,
                        draft.date.relativeTo(state.today),
                        if (draft.date.year == state.today.year) draft.date.longDay() else draft.date.numeric(),
                        enabled = !state.busy,
                    ) {
                        focus.clearFocus()
                        calendar = true
                    }
                }
                if (draft.date <= state.today) {
                    Panel {
                        Text("Peso", style = fonts.titleMedium)
                        WeightInput(
                            draft.text[Field.WEIGHT_KG].orEmpty(),
                            if (showErrors) result.errors[Field.WEIGHT_KG] else null,
                            autofocus = !exists && !reading,
                            enabled = !state.busy,
                            onDone = ::save,
                        ) { model.enter(Field.WEIGHT_KG, it) }
                        val sourceLabel = source?.origins?.get(Field.WEIGHT_KG)?.title
                        if (sourceLabel != null && Field.WEIGHT_KG !in result.editedFields) {
                            Caption("Origem do peso · $sourceLabel")
                        } else if (previous != null) {
                            val record = previous.measurement
                            Caption("Anterior · ${record.weightKg?.simple()} kg em ${record.date.numeric()}")
                        }
                    }
                    Panel(padding = 0.dp, gap = 0.dp) {
                        Item(
                            R.drawable.ic_person_standing, "Composição corporal",
                            if (expanded) "Toque para recolher" else "Opcional · Gordura, músculo e água",
                            tint = palette.tertiary,
                        ) {
                            focus.clearFocus()
                            expanded = !expanded
                        }
                        if (expanded) {
                            Column(
                                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Action(
                                    "Ler medidas", Modifier.testTag("composition_read"), R.drawable.ic_watch,
                                    secondary = true, enabled = !state.busy,
                                ) {
                                    focus.clearFocus()
                                    reading = true
                                }
                                Caption("Use uma captura ou o texto do Samsung Health para completar os campos vazios.")
                                for (field in listOf(Field.FAT_PERCENT, Field.MUSCLE_KG, Field.WATER_KG, Field.LEAN_KG)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        DecimalField(
                                            draft.text[field].orEmpty(), field.title,
                                            if (field == Field.FAT_PERCENT) "%" else "kg",
                                            modifier = Modifier.testTag("input_${field.name}"),
                                            error = if (showErrors) result.errors[field] else null,
                                            enabled = !state.busy,
                                        ) { model.enter(field, it) }
                                        if (field !in result.editedFields) source?.origins?.get(field)?.let {
                                            Text(it.title, color = palette.onSurfaceVariant, style = fonts.bodySmall)
                                        }
                                    }
                                }
                                Caption("Use os valores do mesmo dia. Músculo esquelético e massa magra são medidas diferentes.")
                            }
                        }
                    }
                    Action(
                        if (state.task == Task.SAVE) "Salvando…" else "Salvar registro",
                        Modifier.testTag("save_record"), R.drawable.ic_check, enabled = !state.busy,
                        onClick = ::save,
                    )
                } else {
                    Caption("A data deste registro está à frente do calendário do celular. Você pode apagá-lo ou aguardar para editar.")
                }
                if (exists) {
                    TextButton(
                        onClick = { delete = true }, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_record"),
                    ) {
                        Glyph(R.drawable.ic_trash_2, palette.error, 18.dp)
                        Text("Excluir registro", Modifier.padding(start = 8.dp), color = palette.error)
                    }
                }
            }
        }
        if (reading) CompositionReader(
            draft = draft,
            onApply = { values ->
                if (!state.busy) {
                    values.forEach { (field, text) -> model.enter(field, text) }
                    model.forgetImage()
                    reading = false
                }
            },
            onDismiss = {
                model.forgetImage()
                reading = false
            },
            sourcePicker = { session -> ScreenshotPicker(session, model.sharedImage, model::forgetImage) },
        )
        if (calendar) DiaryCalendar(draft.date, state.today, { calendar = false }) { date ->
            calendar = false
            if (date != draft.date) {
                if (changed) changeTo = date else model.edit(date)
            }
        }
        if (delete) Confirm(
            "Excluir este registro?",
            "As medidas de ${draft.date.numeric()} serão removidas do Flamingo. O Samsung Health e as cópias em arquivo serão mantidos.",
            "Excluir", { delete = false }, danger = true, enabled = !state.busy,
        ) {
            delete = false
            model.delete(draft.date)
        }
        if (discard || changeTo != null) Confirm(
            "Descartar alterações?",
            if (changeTo != null) "Abrir outra data vai descartar os valores não salvos." else "Os valores digitados ainda não foram salvos.",
            "Descartar", { discard = false; changeTo = null }, danger = true, enabled = !state.busy,
        ) {
            val date = changeTo
            if (date == null) model.closeEditor() else model.edit(date)
        }
    }
}

@Composable
private fun WeightInput(
    text: String,
    error: String?,
    autofocus: Boolean,
    enabled: Boolean,
    onDone: () -> Unit,
    change: (String) -> Unit,
) {
    val requester = remember { FocusRequester() }
    val amount = Field.WEIGHT_KG.parse(text)
    LaunchedEffect(Unit) { if (autofocus) requester.requestFocus() }
    @Composable
    fun increment(step: Double) {
        val adjusted = amount?.let { it + step }
        FilledTonalIconButton(
            enabled = enabled && adjusted != null && Field.WEIGHT_KG.accepts(adjusted),
            onClick = { if (adjusted != null) change(adjusted.editText()) },
            modifier = Modifier.size(48.dp), shape = CircleShape,
        ) {
            val increase = step > 0
            Glyph(
                if (increase) R.drawable.ic_plus else R.drawable.ic_minus,
                tint = if (amount == null) palette.onSurfaceVariant else palette.primary,
                description = if (increase) "Aumentar 100 gramas" else "Diminuir 100 gramas",
            )
        }
    }
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        increment(-0.1)
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.length <= 18) change(it) },
            textStyle = fonts.headlineMedium.copy(
                textAlign = TextAlign.Center,
                fontSize = if (text.length > 5) 21.sp else 28.sp,
            ),
            enabled = enabled,
            modifier = Modifier.weight(1f).focusRequester(requester).testTag("input_weight").semantics {
                contentDescription = "Peso em quilogramas"
                if (error != null) error(error)
            },
            placeholder = { Text("0,0", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = fonts.headlineSmall) },
            singleLine = true,
            suffix = { Text("kg", style = fonts.titleMedium) },
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            isError = error != null,
        )
        increment(0.1)
    }
    if (error != null) Text(error, color = palette.error, style = fonts.bodySmall)
}
