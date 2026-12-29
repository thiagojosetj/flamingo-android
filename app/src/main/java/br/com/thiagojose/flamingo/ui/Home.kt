package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Measurement
import br.com.thiagojose.flamingo.core.Summary
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.core.signedNumber
import br.com.thiagojose.flamingo.core.summarize
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.ui.chart.Sample
import br.com.thiagojose.flamingo.ui.chart.Timeline
import java.time.LocalDate
import kotlin.math.abs

@Composable
internal fun Home(
    state: DiaryState,
    record: () -> Unit,
    open: (Route) -> Unit,
    profile: () -> Unit,
    bmiInfo: () -> Unit,
    updateVersion: String? = null,
) {
    val today = state.today
    val summary = remember(state.entries, today, state.profile.heightCm) {
        summarize(state.entries.map { it.measurement }, today, state.profile.heightCm)
    }
    val weights = remember(state.entries, today) {
        state.entries.mapNotNull { row ->
            row.measurement.weightKg?.let { Sample(row.measurement.date, it) }
        }.filter { it.date in today.minusDays(6)..today }
    }
    val reminders = state.reminders.filter { it.enabled }
    val composition = state.entries.firstOrNull { it.measurement.date <= today && it.measurement.hasComposition }?.measurement
    Page(gap = 12.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Brand()
                Caption(today.longDay())
            }
            IconButton(
                onClick = { open(Route.REMINDERS) },
                modifier = Modifier.background(palette.surface, CircleShape).testTag("home_reminders"),
            ) {
                Box {
                    Glyph(R.drawable.ic_bell, description = "Lembretes")
                    if (reminders.isNotEmpty() && state.canNotify) {
                        Box(Modifier.size(8.dp).align(Alignment.TopEnd).background(palette.primary, CircleShape))
                    }
                }
            }
        }
        WeightHero(summary, today, record)
        if (updateVersion != null) {
            Panel(Modifier.testTag("home_update"), padding = 14.dp, onClick = { open(Route.UPDATES) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Badge(R.drawable.ic_download, palette.secondary, 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Flamingo $updateVersion disponível", style = fonts.titleSmall)
                        Text("Ver atualização", style = fonts.bodySmall, color = palette.onSurfaceVariant)
                    }
                    Glyph(R.drawable.ic_chevron_right, palette.primary, 18.dp)
                }
            }
        }
        val currentWeight = summary.latest?.weightKg
        if (currentWeight != null) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(
                    Modifier.weight(1f), R.drawable.ic_ruler, "IMC", palette.tertiary,
                    summary.bmi?.let { number(it) } ?: "Altura", if (summary.bmi == null) null else "kg/m²",
                    if (summary.bmi == null) profile else bmiInfo,
                )
                Stat(
                    Modifier.weight(1f), R.drawable.ic_chart_spline, "Média · 7 dias", palette.secondary,
                    summary.week.averageKg?.let { number(it) } ?: "—", "kg",
                ) { open(Route.HISTORY) }
            }
            if (weights.isNotEmpty()) {
                Panel(gap = 6.dp, padding = 14.dp) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .clickable(role = Role.Button) { open(Route.HISTORY) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Últimos 7 dias", Modifier.weight(1f).semantics { heading() }, style = fonts.titleLarge)
                        Text("Ver evolução", style = fonts.labelMedium, color = palette.primary)
                        Glyph(R.drawable.ic_chevron_right, palette.primary, 17.dp)
                    }
                    var selected by remember(weights) { mutableStateOf<LocalDate?>(null) }
                    Timeline(
                        weights, today.minusDays(6), today, "kg", selected, { selected = it },
                        Modifier.height(108.dp).testTag("home_chart"),
                    )
                    val highlighted = weights.find { it.date == selected }
                    val count = summary.week.count
                    val detail = when {
                        highlighted != null -> "${highlighted.date.numeric()} · ${highlighted.value.simple()} kg"
                        count == 1 -> "A próxima pesagem inicia sua curva."
                        else -> "$count pesagens · Toque no gráfico para consultar"
                    }
                    Text(detail, color = palette.onSurfaceVariant, style = fonts.bodySmall)
                }
            }
            state.profile.targetKg?.let { target ->
                val delta = currentWeight - target
                val text = if (abs(delta) < 0.005) "Você chegou ao valor que escolheu."
                else "${abs(delta).simple()} kg de diferença para sua meta."
                Panel(padding = 0.dp) {
                    Item(R.drawable.ic_target, "Meta pessoal · ${target.simple()} kg", text, palette.secondary, onClick = profile)
                }
            }
        }
        if (composition != null) {
            Panel(gap = 8.dp, onClick = { open(Route.BODY) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Composição corporal", Modifier.weight(1f), style = fonts.titleLarge)
                    Glyph(R.drawable.ic_chevron_right, palette.primary, 19.dp)
                }
                Text(composition.date.relativeTo(today), style = fonts.bodySmall, color = palette.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (composition.fatPercent != null) {
                        MiniMetric(Modifier.weight(1f), "Gordura", composition.fatPercent, null, palette.primary)
                    }
                    if (composition.muscleKg != null) {
                        MiniMetric(Modifier.weight(1f), "Músculo", composition.musclePercent, composition.muscleKg, palette.tertiary)
                    }
                    if (composition.waterKg != null) {
                        MiniMetric(Modifier.weight(1f), "Água", composition.waterPercent, composition.waterKg, palette.secondary)
                    }
                    if (composition.leanKg != null &&
                        (composition.fatPercent == null || composition.muscleKg == null || composition.waterKg == null)
                    ) {
                        MiniMetric(Modifier.weight(1f), "Massa magra", composition.leanPercent, composition.leanKg, palette.secondary)
                    }
                }
            }
        } else {
            Panel(padding = 0.dp, gap = 0.dp) {
                Item(
                    R.drawable.ic_watch, "Samsung Health",
                    if (state.access.connected) "Sincronize as medidas do relógio." else "Conecte as medidas do Galaxy Watch.",
                    palette.tertiary,
                ) { open(Route.HEALTH) }
                Rule(70.dp)
                Item(
                    R.drawable.ic_sunrise, "Lembretes diários",
                    if (reminders.isEmpty()) "Escolha horários de pesagem e refeições." else "${reminders.size} de 4 horários ligados",
                    palette.secondary,
                ) { open(Route.REMINDERS) }
            }
        }
        if (summary.latest == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Glyph(R.drawable.ic_shield_check, palette.secondary, 19.dp)
                Text(
                    "Seu diário é privado. As medidas são guardadas neste aparelho e você pode exportar uma cópia em Ajustes.",
                    color = palette.onSurfaceVariant, style = fonts.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun WeightHero(summary: Summary, today: LocalDate, record: () -> Unit) {
    val current = summary.latest
    val weight = current?.weightKg
    val logged = current?.date == today
    val ink = if (isNight) Color(0xFFFFEFF3) else Color(0xFF481A31)
    val berry = if (isNight) Color(0xFFFFBDD1) else Color(0xFFA41543)
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(sunrise())
            .clickable(role = Role.Button, onClickLabel = if (logged) "Editar peso" else "Registrar peso", onClick = record)
            .testTag("weight_hero"),
    ) {
        val narrow = maxWidth < 335.dp || density.fontScale > 1.15f
        val artWidth = if (narrow) maxWidth * 0.44f else maxWidth * 0.53f
        Lagoon(Modifier.width(artWidth).align(Alignment.BottomEnd))
        Column(
            Modifier.width(if (narrow) maxWidth * 0.66f else maxWidth * 0.62f)
                .heightIn(min = 201.dp).padding(start = 20.dp, top = 20.dp, bottom = 15.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
        ) {
            val label = when {
                logged -> "Peso de hoje"
                current != null -> "Último peso · ${current.date.relativeTo(today).lowercase(brazil)}"
                else -> "Primeira pesagem"
            }
            Text(label, style = fonts.titleSmall, color = ink)
            if (weight != null) {
                FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                    val shown = weight.simple()
                    val size = when {
                        shown.length >= 6 && narrow -> 28.sp
                        shown.length >= 6 || narrow -> 35.sp
                        shown.length == 5 -> 43.sp
                        else -> 50.sp
                    }
                    Text(shown, style = fonts.displayLarge, fontSize = size, lineHeight = size * 1.12f, color = ink)
                    Text("kg", Modifier.padding(start = 5.dp, bottom = 4.dp), style = fonts.titleLarge, color = ink)
                }
                val previous = summary.previous
                val delta = summary.deltaKg
                val note = when {
                    previous == null || delta == null -> "Primeiro registro"
                    summary.yesterdayDeltaKg != null -> "${signedNumber(delta, 2).removeSuffix("0")} kg desde ontem"
                    else -> "${signedNumber(delta, 2).removeSuffix("0")} kg desde ${previous.date.relativeTo(today).lowercase(brazil)}"
                }
                Text(note, color = berry, style = fonts.labelMedium)
            } else {
                Text("Registre o peso\nde hoje", style = fonts.headlineSmall, color = ink)
            }
            Spacer(Modifier.height(1.dp))
            Row(
                Modifier.background(if (logged) Color.White.copy(alpha = if (isNight) 0.14f else 0.72f) else Color(0xFFAA204B), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val accent = if (logged) berry else Color.White
                Glyph(if (logged) R.drawable.ic_pencil else R.drawable.ic_plus, accent, 16.dp)
                Text(if (logged) "Editar peso" else "Registrar peso", style = fonts.labelMedium, color = accent)
            }
        }
    }
}

@Composable
private fun Stat(
    modifier: Modifier, icon: Int, title: String, tint: Color, value: String, unit: String?, open: () -> Unit,
) {
    Panel(modifier.fillMaxHeight(), padding = 14.dp, gap = 7.dp, onClick = open) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Glyph(icon, tint, 18.dp)
            Text(title, style = fonts.labelMedium, color = palette.onSurfaceVariant)
        }
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, style = fonts.headlineSmall)
            if (unit != null) Text(unit, style = fonts.bodySmall, color = palette.onSurfaceVariant)
            else Glyph(R.drawable.ic_plus, palette.primary, 16.dp)
        }
    }
}

@Composable
private fun MiniMetric(modifier: Modifier, title: String, percent: Double?, kg: Double?, color: Color) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = color, style = fonts.labelMedium)
        val shown = percent?.let { number(it) + "%" } ?: kg?.let { "${it.simple()} kg" } ?: "—"
        Text(shown, style = if (LocalDensity.current.fontScale < 1.5f) fonts.titleLarge else fonts.titleMedium)
    }
}

val Measurement.hasComposition: Boolean
    get() = fatPercent != null || waterKg != null || muscleKg != null || leanKg != null
