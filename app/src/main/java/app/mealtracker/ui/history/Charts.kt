package app.mealtracker.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import app.mealtracker.history.CalorieBar
import app.mealtracker.history.History
import app.mealtracker.history.ValuePoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Chart styling follows the data-visualisation guidance used for this app:
 * series colours from a validated palette (blue, then orange; checked for colour-blind
 * separation and contrast in light and dark), 2 dp lines, ≥ 8 dp dots with a 2 dp surface
 * ring, bars ≤ 24 dp with a 4 dp rounded top and a 2 dp gap, hairline solid gridlines,
 * targets as 1.5 dp dashed reference lines in the secondary text colour, labelled with name
 * and value. Text never uses a series colour. Tapping or dragging selects a day; the day
 * list on the History screen is the table view.
 */

private data class ChartInk(
    val series1: Color, val series2: Color, val surface: Color,
    val grid: Color, val text: Color, val reference: Color,
)

@Composable
private fun chartInk(): ChartInk {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    return ChartInk(
        series1 = if (dark) Color(0xFF338CED) else Color(0xFF257DE0),
        series2 = if (dark) Color(0xFFE76624) else Color(0xFFF47230),
        surface = cs.surfaceContainerLowest,
        grid = cs.outlineVariant,
        text = cs.onSurfaceVariant,
        reference = cs.onSurfaceVariant,
    )
}

/** Round tick values covering [lo, hi], about [count] intervals. */
internal fun niceTicks(lo: Double, hi: Double, count: Int = 4): List<Double> {
    val top = if (hi <= lo) lo + 1 else hi
    val raw = (top - lo) / count
    val mag = 10.0.pow(floor(log10(raw)))
    val step = mag * when (raw / mag) {
        in 0.0..1.5 -> 1.0
        in 1.5..3.0 -> 2.0
        in 3.0..7.0 -> 5.0
        else -> 10.0
    }
    val start = floor(lo / step) * step
    val end = ceil(top / step) * step
    return generateSequence(start) { it + step }.takeWhile { it <= end + step / 1000 }.toList()
}

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")

private fun tickLabel(v: Double): String =
    if (v >= 10_000) "%.0fK".format(v / 1000) else if (v == floor(v)) "%,.0f".format(v) else "%.1f".format(v)

/** Geometry shared by drawing and touch handling. */
private class Plot(val left: Float, val top: Float, val right: Float, val bottom: Float, val lo: Double, val hi: Double) {
    val width get() = right - left
    fun y(v: Double): Float = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
}

private fun DrawScope.axes(plot: Plot, ticks: List<Double>, ink: ChartInk, measurer: TextMeasurer, style: TextStyle) {
    ticks.forEach { t ->
        val y = plot.y(t)
        drawLine(ink.grid, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = 1f)
        val label = measurer.measure(tickLabel(t), style)
        drawText(label, topLeft = Offset(plot.left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
    }
}

private fun DrawScope.dateLabels(plot: Plot, from: LocalDate, to: LocalDate, xOf: (LocalDate) -> Float, measurer: TextMeasurer, style: TextStyle) {
    val span = ChronoUnit.DAYS.between(from, to)
    val dates = if (span < 2) listOf(from, to).distinct() else listOf(from, from.plusDays(span / 2), to)
    dates.forEachIndexed { i, d ->
        val label = measurer.measure(DAY_MONTH.format(d), style)
        val x = when (i) {
            0 -> plot.left
            dates.lastIndex -> plot.right - label.size.width
            else -> xOf(d) - label.size.width / 2f
        }
        drawText(label, topLeft = Offset(x, plot.bottom + 6.dp.toPx()))
    }
}

/** Reference line: dashed, secondary text colour, full plot width, named with its value. */
private fun DrawScope.referenceLabel(plot: Plot, y: Float, text: String, ink: ChartInk, measurer: TextMeasurer, style: TextStyle) {
    val label = measurer.measure(text, style)
    val pad = 3.dp.toPx()
    val topLeft = Offset(plot.right - label.size.width - pad, y - label.size.height - 3.dp.toPx())
    // A surface-coloured backing keeps the label legible where it crosses bars or lines.
    drawRoundRect(
        ink.surface, Offset(topLeft.x - pad, topLeft.y - 1.dp.toPx()),
        androidx.compose.ui.geometry.Size(label.size.width + 2 * pad, label.size.height + 2.dp.toPx()),
        CornerRadius(3.dp.toPx()),
    )
    drawText(label, topLeft = topLeft)
}

private fun dash(px: Float) = PathEffect.dashPathEffect(floatArrayOf(6 * px, 4 * px))

@Composable
fun ChartKey(items: List<Pair<String, KeyShape>>) {
    val ink = chartInk()
    // Wraps onto more lines at large font sizes rather than squeezing a label to one letter wide.
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (label, shape) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(18.dp, 10.dp)) {
                    val mid = size.height / 2
                    when (shape) {
                        KeyShape.LINE -> drawLine(ink.series1, Offset(0f, mid), Offset(size.width, mid), 2.dp.toPx(), StrokeCap.Round)
                        KeyShape.DOT -> drawCircle(ink.series2, 4.dp.toPx(), Offset(size.width / 2, mid))
                        KeyShape.BAR -> drawRoundRect(ink.series1, Offset(size.width / 2 - 4.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(8.dp.toPx(), size.height), CornerRadius(2.dp.toPx()))
                        KeyShape.REFERENCE -> drawLine(
                            ink.reference, Offset(0f, mid), Offset(size.width, mid), 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        )
                    }
                }
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

enum class KeyShape { LINE, DOT, BAR, REFERENCE }

/** Weigh-ins (dots), their 7-day average (line) and the target weight (dashed). */
@Composable
fun WeightChart(
    h: History,
    unit: WeightUnit,
    selected: LocalDate?,
    /** Null for a static chart (e.g. inside a swiping card, where a drag would fight the swipe). */
    onSelect: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val display: (Double) -> Double = { kg -> if (unit == WeightUnit.KG) kg else UnitConversions.kgToLb(kg) }
    val target = h.targetWeightKg
    val described = buildString {
        append("Weight chart, ${h.range.label}. ")
        h.weighIns.firstOrNull()?.let { append("From ${UnitConversions.formatWeight(it.kg, unit)}") }
        h.weighIns.lastOrNull()?.let { append(" to ${UnitConversions.formatWeight(it.kg, unit)}. ") }
        target?.let { append("Target ${UnitConversions.formatWeight(it, unit)}.") }
    }
    TrendChart(
        from = h.from, to = h.to,
        dots = h.weighIns.map { ValuePoint(it.date, display(it.kg)) },
        line = h.average.map { ValuePoint(it.date, display(it.kg)) },
        reference = target?.let { display(it) to "Target ${UnitConversions.formatWeight(it, unit)}" },
        described = described, selected = selected, onSelect = onSelect, modifier = modifier, height = height,
    )
}

/** Waist measurements (dots, joined) and half your height (dashed). */
@Composable
fun WaistChart(
    h: History,
    unit: HeightUnit,
    selected: LocalDate?,
    onSelect: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val display: (Double) -> Double = { cm -> if (unit == HeightUnit.CM) cm else cm / UnitConversions.CM_PER_INCH }
    val described = buildString {
        append("Waist chart, ${h.range.label}. ")
        h.waists.firstOrNull()?.let { append("From ${UnitConversions.formatLength(it.value, unit)}") }
        h.waists.lastOrNull()?.let { append(" to ${UnitConversions.formatLength(it.value, unit)}. ") }
        h.waistGuideCm?.let { append("Half your height is ${UnitConversions.formatLength(it, unit)}.") }
    }
    TrendChart(
        from = h.from, to = h.to,
        dots = h.waists.map { ValuePoint(it.date, display(it.value)) },
        joinDots = true,
        reference = h.waistGuideCm?.let { display(it) to "Half your height ${UnitConversions.formatLength(it, unit)}" },
        described = described, selected = selected, onSelect = onSelect, modifier = modifier, height = height,
    )
}

/** Daily resting heart rate (dots) and its 7-day average (line). */
@Composable
fun HeartRateChart(
    h: History,
    selected: LocalDate?,
    onSelect: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val described = buildString {
        append("Resting heart rate chart, ${h.range.label}. ")
        h.heartRates.firstOrNull()?.let { append("From ${it.value.roundToInt()} bpm") }
        h.heartRates.lastOrNull()?.let { append(" to ${it.value.roundToInt()} bpm.") }
    }
    TrendChart(
        from = h.from, to = h.to, dots = h.heartRates, line = h.heartRateAverage, padding = 2.0,
        described = described, selected = selected, onSelect = onSelect, modifier = modifier, height = height,
    )
}

/**
 * Values over time: [dots] for readings (optionally joined), [line] for an average (broken where
 * a day has none), and an optional dashed [reference] (value, label). Values are in display units.
 */
@Composable
fun TrendChart(
    from: LocalDate,
    to: LocalDate,
    dots: List<ValuePoint>,
    described: String,
    selected: LocalDate?,
    onSelect: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
    line: List<ValuePoint> = emptyList(),
    joinDots: Boolean = false,
    reference: Pair<Double, String>? = null,
    padding: Double = 0.5,
    height: Dp = 200.dp,
) {
    val ink = chartInk()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = ink.text)

    val values = dots.map { it.value } + line.map { it.value } + listOfNotNull(reference?.first)
    val ticks = remember(values) {
        if (values.isEmpty()) niceTicks(0.0, 1.0) else niceTicks(values.min() - padding, values.max() + padding)
    }
    val labelWidth = remember(ticks) { ticks.maxOf { measurer.measure(tickLabel(it), style).size.width } }
    val span = max(1L, ChronoUnit.DAYS.between(from, to)).toFloat()

    fun plotFor(w: Float, hgt: Float, density: Float) = Plot(
        left = labelWidth + 10 * density, top = 18 * density, right = w - 6 * density,
        bottom = hgt - 22 * density, lo = ticks.first(), hi = ticks.last(),
    )
    fun xOf(plot: Plot, d: LocalDate) = plot.left + ChronoUnit.DAYS.between(from, d) / span * plot.width
    fun dateAt(plot: Plot, x: Float): LocalDate =
        from.plusDays(((x - plot.left) / plot.width * span).roundToInt().coerceIn(0, span.toInt()).toLong())

    Canvas(
        modifier.fillMaxWidth().height(height)
            .semantics { contentDescription = described }
            .then(
                if (onSelect == null) Modifier else Modifier
                    .pointerInput(from, to, labelWidth) {
                        val p = plotFor(size.width.toFloat(), size.height.toFloat(), density)
                        detectTapGestures { onSelect(dateAt(p, it.x)) }
                    }
                    .pointerInput(from, to, labelWidth) {
                        val p = plotFor(size.width.toFloat(), size.height.toFloat(), density)
                        detectHorizontalDragGestures { change, _ -> onSelect(dateAt(p, change.position.x)) }
                    },
            ),
    ) {
        val plot = plotFor(size.width, size.height, density)
        axes(plot, ticks, ink, measurer, style)
        dateLabels(plot, from, to, { xOf(plot, it) }, measurer, style)

        reference?.let { (value, label) ->
            val y = plot.y(value)
            drawLine(ink.reference, Offset(plot.left, y), Offset(plot.right, y), 1.5.dp.toPx(), pathEffect = dash(density))
            referenceLabel(plot, y, label, ink, measurer, style)
        }

        // Average: broken where there is no reading in the window.
        val path = Path()
        var prev: LocalDate? = null
        line.forEach { p ->
            val o = Offset(xOf(plot, p.date), plot.y(p.value))
            if (prev != null && prev!!.plusDays(1) == p.date) path.lineTo(o.x, o.y) else path.moveTo(o.x, o.y)
            prev = p.date
        }
        drawPath(path, ink.series1, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Occasional readings (e.g. waist): one series, dots joined by a line in the same colour.
        if (joinDots && dots.size > 1) {
            val joined = Path()
            dots.forEachIndexed { i, p ->
                val o = Offset(xOf(plot, p.date), plot.y(p.value))
                if (i == 0) joined.moveTo(o.x, o.y) else joined.lineTo(o.x, o.y)
            }
            drawPath(joined, ink.series2, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        selected?.let { d ->
            val x = xOf(plot, d)
            drawLine(ink.text, Offset(x, plot.top), Offset(x, plot.bottom), 1f)
        }

        dots.forEach { p ->
            val o = Offset(xOf(plot, p.date), plot.y(p.value))
            drawCircle(ink.surface, 6.dp.toPx(), o)
            drawCircle(ink.series2, 4.dp.toPx(), o)
        }
    }
}

/** Calories eaten per day (or per day on average, by week) against the day's target. */
@Composable
fun CalorieChart(
    h: History,
    selected: Int?,
    /** Null for a static chart. */
    onSelect: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val ink = chartInk()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = ink.text)
    val bars: List<CalorieBar> = h.bars
    val top = (bars.mapNotNull { it.eatenKcal } + bars.mapNotNull { it.targetKcal }).maxOrNull() ?: 2000.0
    val ticks = remember(top) { niceTicks(0.0, top * 1.05) }
    val labelWidth = remember(ticks) { ticks.maxOf { measurer.measure(tickLabel(it), style).size.width } }

    fun plotFor(w: Float, hgt: Float, density: Float) = Plot(
        left = labelWidth + 10 * density, top = 18 * density, right = w - 6 * density,
        bottom = hgt - 22 * density, lo = 0.0, hi = ticks.last(),
    )
    fun indexAt(plot: Plot, x: Float) =
        ((x - plot.left) / plot.width * bars.size).toInt().coerceIn(0, bars.lastIndex)

    val described = "Calories chart, ${h.range.label}, " +
        (if (h.barDays == 1) "one bar per day" else "average per day, one bar per week") +
        ". ${bars.count { it.eatenKcal != null }} bars with meals logged."

    Canvas(
        modifier.fillMaxWidth().height(height)
            .semantics { contentDescription = described }
            .then(
                if (onSelect == null) Modifier else Modifier
                    .pointerInput(h) {
                        val p = plotFor(size.width.toFloat(), size.height.toFloat(), density)
                        detectTapGestures { onSelect(indexAt(p, it.x)) }
                    }
                    .pointerInput(h) {
                        val p = plotFor(size.width.toFloat(), size.height.toFloat(), density)
                        detectHorizontalDragGestures { change, _ -> onSelect(indexAt(p, change.position.x)) }
                    },
            ),
    ) {
        val plot = plotFor(size.width, size.height, density)
        axes(plot, ticks, ink, measurer, style)
        val slot = plot.width / bars.size
        dateLabels(plot, bars.first().start, bars.last().end, { d ->
            val i = bars.indexOfFirst { !d.isBefore(it.start) && !d.isAfter(it.end) }.coerceAtLeast(0)
            plot.left + slot * (i + 0.5f)
        }, measurer, style)

        val gap = 2.dp.toPx()
        val barWidth = max(1f, min(24.dp.toPx(), slot - gap))
        val radius = min(4.dp.toPx(), barWidth / 2)
        bars.forEachIndexed { i, b ->
            val kcal = b.eatenKcal ?: return@forEachIndexed
            val cx = plot.left + slot * (i + 0.5f)
            val rect = Rect(cx - barWidth / 2, plot.y(kcal), cx + barWidth / 2, plot.bottom)
            val shape = Path().apply {
                addRoundRect(
                    RoundRect(rect, topLeft = CornerRadius(radius), topRight = CornerRadius(radius),
                        bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero),
                )
            }
            val alpha = if (selected == null || selected == i) 1f else 0.45f
            drawPath(shape, ink.series1.copy(alpha = alpha))
        }

        // Target: the target varies by day (activities, weight), so a dashed segment across each
        // bar's slot, over the bars; segments at the same level join into one line.
        val step = Path()
        var lastY: Float? = null
        bars.forEachIndexed { i, b ->
            val t = b.targetKcal
            if (t == null) { lastY = null; return@forEachIndexed }
            val y = plot.y(t)
            val x0 = plot.left + slot * i
            if (lastY == null || kotlin.math.abs(lastY!! - y) > 0.5f) step.moveTo(x0, y)
            step.lineTo(x0 + slot, y)
            lastY = y
        }
        drawPath(step, ink.reference, style = Stroke(1.5.dp.toPx(), pathEffect = dash(density)))
        bars.lastOrNull { it.targetKcal != null }?.targetKcal?.let {
            referenceLabel(plot, plot.y(it), "Target %,d".format(app.mealtracker.domain.CalorieEngine.display(it)), ink, measurer, style)
        }
    }
}
