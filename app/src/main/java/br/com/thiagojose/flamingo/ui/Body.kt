package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.ui.chart.Sample
import br.com.thiagojose.flamingo.ui.chart.Timeline
import java.time.LocalDate

private enum class Metric(val field: Field, val icon: Int) {
    FAT(Field.FAT_PERCENT, R.drawable.ic_droplet),
    MUSCLE(Field.MUSCLE_KG, R.drawable.ic_biceps_flexed),
    WATER(Field.WATER_KG, R.drawable.ic_droplets),
    LEAN(Field.LEAN_KG, R.drawable.ic_person_standing);

    val color: Color @Composable get() = when (this) {
        FAT -> palette.primary
        MUSCLE -> palette.tertiary
        WATER -> if (isNight) Color(0xFF9BC9FF) else Color(0xFF2E69A8)
        LEAN -> palette.secondary
    }

    fun percentage(item: Measurement): Double? = when (this) {
        FAT -> item.fatPercent
        MUSCLE -> item.musclePercent
        WATER -> item.waterPercent
        LEAN -> item.leanPercent
    }

    fun mass(item: Measurement): Double? = when (this) {
        FAT -> item.fatKg
        MUSCLE -> item.muscleKg
        WATER -> item.waterKg
        LEAN -> item.leanKg
    }
}

@Composable
internal fun Body(state: DiaryState, edit: (LocalDate) -> Unit, health: () -> Unit) {
    val rows = remember(state.entries, state.today) {
        state.entries.filter { it.measurement.hasComposition && it.measurement.date <= state.today }
    }
    var date by rememberSaveable { mutableStateOf<Long?>(null) }
    val index = rows.indexOfFirst { it.measurement.date.toEpochDay() == date }.coerceAtLeast(0)
    val row = rows.getOrNull(index)
    val measure = row?.measurement
    var selection by rememberSaveable { mutableStateOf<Metric?>(null) }
    val metric = selection ?: Metric.entries.firstOrNull { item ->
        measure != null && (item.percentage(measure) != null || item.mass(measure) != null)
    } ?: Metric.FAT
    Page {
        PageTitle("Composição", "Cada dia reúne medidas que podem ter sido feitas em horários diferentes.")
        if (row == null || measure == null) {
            Panel {
                Badge(R.drawable.ic_watch, palette.tertiary, 52.dp)
                Text("Do relógio para o diário", style = fonts.headlineSmall)
                Caption("Leia os dados que o Samsung Health compartilhou ou preencha as medidas que aparecem no relógio.")
                Action("Conectar Samsung Health", icon = R.drawable.ic_watch, onClick = health)
                Action("Preencher manualmente", secondary = true) { edit(state.today) }
            }
        } else {
            Panel(gap = 6.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { date = rows[index + 1].measurement.date.toEpochDay() }, enabled = index < rows.lastIndex) {
                        Glyph(R.drawable.ic_chevron_left, if (index < rows.lastIndex) palette.primary else palette.outlineVariant,
                            description = "Medição anterior")
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(measure.date.numeric(), style = fonts.titleMedium)
                        Text(
                            measure.weightKg?.let { "Peso · ${it.simple()} kg" } ?: "Sem peso neste dia",
                            color = palette.onSurfaceVariant, style = fonts.bodySmall,
                        )
                    }
                    IconButton(onClick = { date = rows[index - 1].measurement.date.toEpochDay() }, enabled = index > 0) {
                        Glyph(R.drawable.ic_chevron_right, if (index > 0) palette.primary else palette.outlineVariant,
                            description = "Medição seguinte")
                    }
                }
                Column(Modifier.selectableGroup()) {
                    Metric.entries.forEach { item ->
                        Rule()
                        val selected = item == metric
                        Row(
                            Modifier.fillMaxWidth().selectable(selected, role = Role.Tab) { selection = item }
                                .padding(vertical = 13.dp).testTag("metric_${item.name}"),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (LocalDensity.current.fontScale < 1.5f) Badge(item.icon, item.color, 38.dp)
                            Column(Modifier.weight(1f)) {
                                Text(item.field.title, style = fonts.titleSmall, color = if (selected) item.color else palette.onSurface)
                                Text(
                                    row.origins[item.field]?.title ?: "Sem leitura",
                                    color = palette.onSurfaceVariant, style = fonts.bodySmall,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val percent = item.percentage(measure)
                                val mass = item.mass(measure)
                                Text(
                                    percent?.let { "${number(it)}%" } ?: "—",
                                    color = if (selected) item.color else palette.onSurface, style = fonts.titleLarge,
                                )
                                if (mass != null) Text("${mass.simple()} kg", style = fonts.bodySmall, color = palette.onSurfaceVariant)
                            }
                        }
                    }
                }
                Action("Editar medidas", icon = R.drawable.ic_pencil, secondary = true) { edit(measure.date) }
            }
            // Uma série usa a mesma unidade em todas as datas, inclusive ao arrastar o gráfico.
            val percentages = remember(rows, metric) {
                metric == Metric.FAT || rows.none { entry ->
                    entry.measurement.weightKg == null && metric.mass(entry.measurement) != null
                }
            }
            val samples = remember(rows, metric, percentages) {
                rows.mapNotNull { entry ->
                    val item = entry.measurement
                    (if (percentages) metric.percentage(item) else metric.mass(item))?.let { Sample(item.date, it) }
                }
            }
            Panel {
                Text(metric.field.title, style = fonts.titleLarge)
                if (samples.isNotEmpty()) {
                    val unit = if (percentages) "%" else "kg"
                    val point = samples.find { it.date == measure.date } ?: samples.first()
                    Text(
                        "${point.date.numeric()} · ${number(point.value)} $unit",
                        color = metric.color, style = fonts.labelMedium,
                    )
                    Timeline(
                        samples, samples.last().date, samples.first().date, unit, point.date,
                        { selection = metric; date = it.toEpochDay() }, Modifier.height(135.dp), metric.color,
                    )
                    if (!percentages) Caption("Gráfico em kg porque há medições sem peso no mesmo dia.")
                    if (samples.size == 1) Caption("Com duas medições já é possível ver a variação.")
                } else {
                    Caption("Sem dados para este indicador. Em Samsung Health, use Ler medidas de hoje para completar o registro.")
                }
            }
        }
        Panel(padding = 0.dp) {
            Item(R.drawable.ic_watch, "Samsung Health", "Sincronização e arquivo de composição", palette.tertiary, onClick = health)
        }
        Caption(
            "Os percentuais usam o peso do mesmo dia. A água também faz parte dos músculos, por isso os valores não somam 100%. Massa magra inclui outros tecidos além de músculo.",
        )
    }
}
