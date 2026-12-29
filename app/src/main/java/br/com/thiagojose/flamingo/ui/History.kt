package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.core.signedNumber
import br.com.thiagojose.flamingo.data.Entry
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.ui.chart.Sample
import br.com.thiagojose.flamingo.ui.chart.Timeline
import java.time.LocalDate

@Composable
internal fun Choices(options: List<String>, selected: Int, choose: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().background(palette.surfaceContainerHighest, RoundedCornerShape(16.dp))
            .selectableGroup().padding(4.dp),
        maxItemsInEachRow = if (options.size > 3 && LocalDensity.current.fontScale >= 1.5f) 2 else options.size,
    ) {
        options.forEachIndexed { index, text ->
            val active = index == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .background(if (active) palette.surface else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { choose(index) })
                    .heightIn(min = 44.dp).padding(horizontal = 3.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text, style = fonts.labelMedium, textAlign = TextAlign.Center,
                    color = if (active) palette.primary else palette.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun History(state: DiaryState, edit: (LocalDate) -> Unit) {
    var calendar by rememberSaveable { mutableStateOf(false) }
    if (calendar) DiaryCalendar(state.today, state.today, { calendar = false }) { date ->
        calendar = false
        edit(date)
    }
    var range by rememberSaveable { mutableIntStateOf(1) }
    val today = state.today
    val days = listOf(7L, 30L, 90L, null)[range]
    val start = if (days == null) {
        state.entries.lastOrNull()?.measurement?.date?.coerceAtMost(today) ?: today
    } else today.minusDays(days - 1)
    val samples = remember(state.entries, start, today) {
        state.entries.mapNotNull { row ->
            row.measurement.weightKg?.let { Sample(row.measurement.date, it) }
        }.filter { it.date in start..today }.reversed()
    }
    var selected by remember(samples) { mutableStateOf<LocalDate?>(null) }
    val active = samples.find { it.date == selected } ?: samples.lastOrNull()
    val deltas = remember(state.entries) {
        val rows = state.entries.map { it.measurement }.filter { it.weightKg != null }
        rows.zipWithNext().associate { (latest, previous) ->
            latest.date to (requireNotNull(latest.weightKg).toBigDecimal() - requireNotNull(previous.weightKg).toBigDecimal()).toDouble()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("history_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { PageTitle("Evolução", "Acompanhe seu peso ao longo do tempo.") }
                    IconButton(onClick = { calendar = true }) {
                        Glyph(R.drawable.ic_calendar_days, palette.primary, description = "Escolher data para o registro")
                    }
                }
            }
            item { Choices(listOf("7 dias", "30 dias", "90 dias", "Tudo"), range) { range = it } }
            item {
                Panel {
                    if (active == null) {
                        Text("Sem peso nesse período", style = fonts.titleLarge)
                        Caption("Escolha outro intervalo ou adicione uma pesagem ao diário.")
                        Action("Adicionar pesagem", icon = R.drawable.ic_plus) { edit(today) }
                    } else {
                        FlowRow(
                            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.padding(end = 8.dp)) {
                                Text("${active.value.simple()} kg", style = fonts.headlineMedium)
                                Text(active.date.numeric(), style = fonts.labelMedium, color = palette.onSurfaceVariant)
                            }
                            Text(
                                if (samples.size == 1) "1 pesagem" else "${samples.size} pesagens",
                                color = palette.primary, style = fonts.labelMedium,
                            )
                        }
                        Timeline(
                            samples, start, today, "kg", active.date, { selected = it },
                            modifier = Modifier.height(171.dp).testTag("history_chart"),
                        )
                        Rule()
                        Row(Modifier.fillMaxWidth()) {
                            val mean = samples.sumOf { it.value.toBigDecimal() }
                                .divide(samples.size.toBigDecimal(), java.math.MathContext.DECIMAL64)
                            val change = (samples.last().value.toBigDecimal() - samples.first().value.toBigDecimal()).toDouble()
                            PeriodValue(Modifier.weight(1f), "Média", "${number(mean.toDouble())} kg")
                            PeriodValue(
                                Modifier.weight(1f), "Variação",
                                if (samples.size > 1) "${signedNumber(change, 2).removeSuffix("0")} kg" else "—",
                            )
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { calendar = true }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Todos os registros", Modifier.weight(1f), style = fonts.titleLarge)
                    Glyph(R.drawable.ic_plus, palette.primary, 18.dp)
                    Text(" Adicionar", color = palette.primary, style = fonts.labelMedium)
                }
            }
            if (state.entries.isEmpty()) item { Caption("Seu histórico aparece aqui depois do primeiro registro.") }
            itemsIndexed(state.entries, key = { _, row -> row.measurement.date.toEpochDay() }) { _, row ->
                RecordRow(row, today, deltas[row.measurement.date]) { edit(row.measurement.date) }
            }
        }
    }
}

@Composable
private fun PeriodValue(modifier: Modifier, title: String, amount: String) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = fonts.bodySmall, color = palette.onSurfaceVariant)
        Text(amount, style = fonts.titleMedium)
    }
}

@Composable
private fun RecordRow(entry: Entry, today: LocalDate, delta: Double?, open: () -> Unit) {
    val measurement = entry.measurement
    val date = measurement.date
    val source = entry.origins[Field.WEIGHT_KG]?.title ?: entry.origins.values.first().title
    Panel(padding = 14.dp, onClick = open, modifier = Modifier.testTag("record_$date")) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(date.relativeTo(today), style = fonts.titleMedium)
                Text(source, style = fonts.bodySmall, color = palette.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(measurement.weightKg?.let { "${it.simple()} kg" } ?: "Composição", style = fonts.titleMedium)
                if (delta != null) Text(
                    "${signedNumber(delta, 2).removeSuffix("0")} kg", style = fonts.bodySmall, color = palette.onSurfaceVariant,
                )
            }
            Glyph(R.drawable.ic_pencil, palette.onSurfaceVariant, 18.dp)
        }
    }
}
