package br.com.thiagojose.flamingo.ui.chart

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
fun Timeline(
    samples: List<Sample>,
    start: LocalDate,
    end: LocalDate,
    unit: String,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val series = remember(samples, start, end) { TimelineSeries(samples, start, end) }
    val active = remember(series, selected) { series.activeIndex(selected) }
    val current = rememberUpdatedState(active)
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val style = MaterialTheme.typography.labelSmall.copy(
        color = colors.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    val values = remember(series, measurer, style) {
        series.valueLabels.map { measurer.measure(it, style, maxLines = 1) }
    }
    val density = LocalDensity.current
    val left = with(density) { 9.dp.toPx() }
    val rightInset = values.maxOf { it.size.width } + with(density) { 14.dp.toPx() }

    Spacer(
        modifier
            .fillMaxWidth()
            .heightIn(min = 110.dp)
            .timelineInput(series, active, unit, left, rightInset, onSelect)
            .drawWithCache {
                val radius = 8.dp.toPx()
                val labelHeight = values.maxOf { it.size.height }.toFloat()
                val top = maxOf(radius + 1.dp.toPx(), labelHeight / 2)
                val xTextY = size.height - labelHeight
                val bottom = (xTextY - top - 3.dp.toPx()).coerceAtLeast(top + 1f)
                val right = (size.width - rightInset).coerceAtLeast(left + 1f)
                val plot = Rect(left, top, right, bottom)
                val ticks = dateLabels(series, plot, size.width, 6.dp.toPx(), 65.dp.toPx()) {
                    measurer.measure(it, style, maxLines = 1)
                }
                fun offset(sample: Sample) = Offset(
                    plot.left + series.x(sample.date) * plot.width,
                    plot.top + series.y(sample.value) * plot.height,
                )

                val points = series.forDrawing(plot.width.toInt()).map(::offset)
                val curve = smoothLine(points)
                val area = Path().apply {
                    if (points.size > 1) {
                        addPath(curve)
                        lineTo(points.last().x, plot.bottom)
                        lineTo(points.first().x, plot.bottom)
                        close()
                    }
                }
                val fill = Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.065f), accent.copy(alpha = 0f)),
                    startY = plot.top,
                    endY = plot.bottom,
                )
                val gridColor = colors.onSurface.copy(alpha = 0.11f)
                val guide = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                val line = Stroke(
                    width = if (points.size > 90) 1.75.dp.toPx() else 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val gap = 7.dp.toPx()
                val markers = points.filterIndexed { index, point ->
                    (index == 0 || point.x - points[index - 1].x >= gap) &&
                        (index == points.lastIndex || points[index + 1].x - point.x >= gap)
                }
                onDrawBehind {
                    values.forEachIndexed { index, text ->
                        val y = plot.top + plot.height * index / 2f
                        drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 0.75.dp.toPx())
                        drawText(text, topLeft = Offset(size.width - text.size.width, y - text.size.height / 2f))
                    }
                    for (label in ticks) drawText(label.text, topLeft = Offset(label.left, xTextY))
                    val selectedPoint = series.samples.getOrNull(current.value)?.let(::offset) ?: return@onDrawBehind
                    drawPath(area, fill)
                    if (points.size > 1 && selectedPoint.y < bottom) {
                        drawLine(
                            accent.copy(alpha = 0.33f),
                            selectedPoint,
                            Offset(selectedPoint.x, bottom),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = guide,
                        )
                    }
                    drawPath(curve, accent, style = line)
                    for (point in markers) {
                        drawCircle(accent, 2.75.dp.toPx(), point)
                        drawCircle(colors.surface, 1.1.dp.toPx(), point)
                    }
                    drawCircle(accent.copy(alpha = 0.15f), radius, selectedPoint)
                    drawCircle(colors.surface, 5.dp.toPx(), selectedPoint)
                    drawCircle(accent, 3.5.dp.toPx(), selectedPoint)
                }
            },
    )
}

/** As alças horizontais mantêm a curva dentro dos limites de cada par de amostras. */
private fun smoothLine(points: List<Offset>) = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    for (index in 1 until points.size) {
        val from = points[index - 1]
        val to = points[index]
        val handle = (to.x - from.x) * 0.4f
        cubicTo(from.x + handle, from.y, to.x - handle, to.y, to.x, to.y)
    }
}

private class DateLabel(val text: TextLayoutResult, val left: Float)

private fun dateLabels(
    series: TimelineSeries,
    plot: Rect,
    width: Float,
    minGap: Float,
    preferredSpacing: Float,
    measure: (String) -> TextLayoutResult,
): List<DateLabel> {
    val limit = (1 + (plot.width / preferredSpacing).toInt()).coerceIn(3, 5)
    var labels = emptyList<DateLabel>()
    for (compact in listOf(false, true)) {
        for (count in limit downTo 3) {
            labels = series.ticks(count).map { date ->
                val text = measure(series.label(date, compact))
                val x = plot.left + series.x(date) * plot.width - text.size.width / 2f
                DateLabel(text, x.coerceIn(0f, (width - text.size.width).coerceAtLeast(0f)))
            }
            if (labels.zipWithNext().all { (a, b) -> a.left + a.text.size.width + minGap <= b.left }) return labels
        }
    }
    return labels.filterIndexed { index, _ -> index == 0 || index == labels.lastIndex || index == labels.size / 2 }
}
