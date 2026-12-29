package br.com.thiagojose.flamingo.ui.chart

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import br.com.thiagojose.flamingo.core.number
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val spokenDate = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", Locale.forLanguageTag("pt-BR"))

@Composable
internal fun Modifier.timelineInput(
    series: TimelineSeries,
    active: Int,
    unit: String,
    left: Float,
    rightInset: Float,
    onSelect: (LocalDate) -> Unit,
): Modifier {
    val current = series.samples.getOrNull(active)
        ?: return semantics { contentDescription = "Gráfico sem medições no período" }
    val select by rememberUpdatedState(onSelect)
    val last = series.samples.lastIndex
    val value = number(current.value, 2).removeSuffix("0")
    val spokenUnit = when (unit) {
        "kg" -> "quilogramas"
        "%" -> "por cento"
        "kg/m²" -> "quilogramas por metro quadrado"
        else -> unit
    }

    fun change(index: Int): Boolean {
        val sample = series.samples.getOrNull(index) ?: return false
        select(sample.date)
        return true
    }

    fun nearest(x: Float, width: Int): Int =
        series.nearest((x - left) / (width - left - rightInset).coerceAtLeast(1f))

    return semantics {
        contentDescription = "Gráfico de evolução"
        stateDescription = "${spokenDate.format(current.date)}, $value $spokenUnit. Medição ${active + 1} de ${last + 1}."
        if (last > 0) {
            progressBarRangeInfo = ProgressBarRangeInfo(active.toFloat(), 0f..last.toFloat(), last - 1)
            setProgress { position ->
                if (!position.isFinite()) return@setProgress false
                val index = position.roundToInt().coerceIn(0, last)
                index != active && change(index)
            }
            customActions = buildList {
                if (active > 0) add(CustomAccessibilityAction("Medição anterior") { change(active - 1) })
                if (active < last) add(CustomAccessibilityAction("Próxima medição") { change(active + 1) })
            }
        }
    }.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> change(active - 1)
            Key.DirectionRight -> change(active + 1)
            else -> false
        }
    }.focusable()
        .pointerInput(series, left, rightInset) {
            detectTapGestures { change(nearest(it.x, size.width)) }
        }
        .pointerInput(series, left, rightInset) {
            // A rolagem da tela continua recebendo movimentos verticais.
            var previous = -1
            fun drag(x: Float) {
                val next = nearest(x, size.width)
                if (previous != next) change(next)
                previous = next
            }
            detectHorizontalDragGestures(
                onDragStart = {
                    previous = -1
                    drag(it.x)
                },
                onHorizontalDrag = { pointer, _ -> drag(pointer.position.x) },
            )
        }
}
