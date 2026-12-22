package app.mealtracker.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlin.math.abs
import androidx.compose.ui.semantics.semantics
import app.mealtracker.ui.common.tabular
import app.mealtracker.ui.common.splitUnit
import app.mealtracker.ui.common.Figure
import app.mealtracker.history.TrendSummary
import app.mealtracker.ui.theme.AppIcons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.UnitConversions
import app.mealtracker.history.CalorieBar
import app.mealtracker.history.DaySummary
import app.mealtracker.history.History
import app.mealtracker.history.HistoryRange
import app.mealtracker.ui.common.display
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: HistoryViewModel, onBack: (() -> Unit)?, onOpenDay: (LocalDate) -> Unit) {
    val state by vm.state.collectAsState()
    val range by vm.range.collectAsState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trends") },
                navigationIcon = { if (onBack != null) app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        HistoryContent(
            s.history, s.settings.units.weight, range, { vm.range.value = it }, onOpenDay, Modifier.padding(padding),
            lengthUnit = s.settings.units.height,
        )
    }
}

@Composable
fun HistoryContent(
    h: History,
    unit: WeightUnit,
    range: HistoryRange,
    onRange: (HistoryRange) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    lengthUnit: HeightUnit = HeightUnit.CM,
) {
    var weightDay by rememberSaveable(range) { mutableStateOf<Long?>(null) }
    var waistDay by rememberSaveable(range) { mutableStateOf<Long?>(null) }
    var heartDay by rememberSaveable(range) { mutableStateOf<Long?>(null) }
    var barIndex by rememberSaveable(range) { mutableStateOf<Int?>(null) }
    val listed = remember(h) { h.days.filter { it.hasData }.reversed() }

    var metric by rememberSaveable { mutableStateOf(TrendMetric.WEIGHT) }
    val summary = remember(h) { TrendSummary.of(h) }
    val period = if (range.days != null) "in ${range.label}" else "since ${DateTimeFormatter.ofPattern("d MMM yyyy").format(h.from)}"

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Period, then which chart: one chart at a time reads better on a phone than four stacked.
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                HistoryRange.entries.forEachIndexed { i, r ->
                    SegmentedButton(
                        selected = r == range, onClick = { onRange(r) },
                        shape = SegmentedButtonDefaults.itemShape(i, HistoryRange.entries.size),
                        label = { Text(r.label, maxLines = 1) },
                        modifier = Modifier.testTag("range${r.name}"),
                    )
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrendMetric.entries.forEach { m ->
                    FilterChip(
                        selected = m == metric, onClick = { metric = m },
                        label = { Text(m.label) },
                        leadingIcon = { Icon(m.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("metric${m.name}"),
                    )
                }
            }
        }
        item { Headline(metric, h, summary, unit, lengthUnit, period) }
        item {
            when (metric) {
                TrendMetric.WEIGHT -> ChartCard("Weight") {
                    if (h.weighIns.isEmpty() && h.average.isEmpty()) {
                        Text("No weigh-ins in this period.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val selected = weightDay?.let(LocalDate::ofEpochDay)
                        Text(weightReadout(h, selected ?: h.weighIns.lastOrNull()?.date ?: h.to, unit), style = MaterialTheme.typography.bodyMedium)
                        ChartKey(listOf("Weigh-ins" to KeyShape.DOT, "7-day average" to KeyShape.LINE, "Target" to KeyShape.REFERENCE))
                        WeightChart(h, unit, selected, onSelect = { weightDay = it.toEpochDay() }, Modifier.testTag("weightChart"))
                    }
                }
                TrendMetric.CALORIES -> ChartCard(if (h.barDays == 1) "Calories eaten" else "Calories eaten, average per day by week") {
                    if (h.bars.none { it.eatenKcal != null }) {
                        Text("No meals logged in this period.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val i = barIndex ?: h.bars.indexOfLast { it.eatenKcal != null }
                        Text(barReadout(h.bars[i], h.barDays), style = MaterialTheme.typography.bodyMedium)
                        ChartKey(listOf("Eaten" to KeyShape.BAR, "Target" to KeyShape.REFERENCE))
                        CalorieChart(h, barIndex, onSelect = { barIndex = it }, Modifier.testTag("calorieChart"))
                    }
                }
                TrendMetric.WAIST -> ChartCard("Waist") {
                    if (h.waists.isEmpty()) {
                        Text("No waist measurements in this period.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val selected = waistDay?.let(LocalDate::ofEpochDay)
                        Text(waistReadout(h, selected ?: h.waists.last().date, lengthUnit), style = MaterialTheme.typography.bodyMedium)
                        ChartKey(listOfNotNull("Measurements" to KeyShape.DOT, h.waistGuideCm?.let { "Half your height" to KeyShape.REFERENCE }))
                        WaistChart(h, lengthUnit, selected, onSelect = { waistDay = it.toEpochDay() }, Modifier.testTag("waistChart"))
                    }
                }
                TrendMetric.HEART -> ChartCard("Resting heart rate") {
                    if (h.heartRates.isEmpty()) {
                        Text("No resting heart rates in this period.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val selected = heartDay?.let(LocalDate::ofEpochDay)
                        Text(heartRateReadout(h, selected ?: h.heartRates.last().date), style = MaterialTheme.typography.bodyMedium)
                        ChartKey(listOf("Daily" to KeyShape.DOT, "7-day average" to KeyShape.LINE))
                        HeartRateChart(h, selected, onSelect = { heartDay = it.toEpochDay() }, Modifier.testTag("heartRateChart"))
                    }
                }
            }
        }
        item { SummaryTiles(summary, unit, lengthUnit) }
        item { Text("Days", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
        if (listed.isEmpty()) item { Text("Nothing logged in this period.", style = MaterialTheme.typography.bodySmall) }
        items(listed, key = { it.date.toEpochDay() }) { d ->
            DayRow(d, unit, lengthUnit, onClick = { onOpenDay(d.date) })
            HorizontalDivider()
        }
        item { Text("") }
    }
}

internal fun weightReadout(h: History, date: LocalDate, unit: WeightUnit): String {
    val weighIn = h.weighIns.firstOrNull { it.date == date }
    val avg = h.average.firstOrNull { it.date == date }
    return DAY.format(date) + ": " + listOfNotNull(
        weighIn?.let { "weighed ${UnitConversions.formatWeight(it.kg, unit)}" } ?: "no weigh-in",
        avg?.let { "7-day average ${UnitConversions.formatWeight(it.kg, unit)}" },
    ).joinToString(" · ")
}

internal fun waistReadout(h: History, date: LocalDate, unit: HeightUnit): String {
    val m = h.waists.firstOrNull { it.date == date }
    val ratio = m?.let { w -> h.waistGuideCm?.let { w.value / (it * 2) } }
    return DAY.format(date) + ": " + (m?.let {
        UnitConversions.formatLength(it.value, unit) + (ratio?.let { r -> " · waist-to-height %.2f".format(r) } ?: "")
    } ?: "no measurement")
}

internal fun heartRateReadout(h: History, date: LocalDate): String {
    val d = h.heartRates.firstOrNull { it.date == date }
    val avg = h.heartRateAverage.firstOrNull { it.date == date }
    return DAY.format(date) + ": " + listOfNotNull(
        d?.let { "${it.value.toInt()} bpm" } ?: "no reading",
        avg?.let { "7-day average %.0f bpm".format(it.value) },
    ).joinToString(" · ")
}

internal fun barReadout(b: CalorieBar, barDays: Int): String {
    val target = b.targetKcal?.let { "target ${kcal(it)}" }
    return if (barDays == 1) {
        DAY.format(b.end) + ": " + listOfNotNull(b.eatenKcal?.let { "eaten ${kcal(it)}" } ?: "no meals logged", target).joinToString(" · ")
    } else {
        val span = "${DateTimeFormatter.ofPattern("d MMM").format(b.start)} – ${DateTimeFormatter.ofPattern("d MMM").format(b.end)}"
        "$span: " + listOfNotNull(
            b.eatenKcal?.let { "${kcal(it)} a day (${b.loggedDays} day${if (b.loggedDays == 1) "" else "s"} logged)" } ?: "no meals logged",
            target,
        ).joinToString(" · ")
    }
}

/** The charts the Trends screen can show, one at a time. */
enum class TrendMetric(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    WEIGHT("Weight", AppIcons.Weight),
    CALORIES("Calories", AppIcons.Calories),
    WAIST("Waist", AppIcons.Ruler),
    HEART("Resting heart rate", AppIcons.Heart),
}

private fun signed(x: Double, text: (Double) -> String) = (if (x < 0) "−" else if (x > 0) "+" else "±") + text(abs(x))

/** The chosen measure's latest value, large, and how it changed over the period. */
@Composable
private fun Headline(m: TrendMetric, h: History, s: TrendSummary, unit: WeightUnit, lengthUnit: HeightUnit, period: String) {
    val changeUnit = if (unit == WeightUnit.STONE) WeightUnit.LB else unit
    val (value, caption) = when (m) {
        TrendMetric.WEIGHT -> h.weighIns.maxByOrNull { it.date }?.let { UnitConversions.formatWeight(it.kg, unit) } to
            s.weightChangeKg?.let { signed(it) { x -> UnitConversions.formatWeight(x, changeUnit) } + " $period" }
        TrendMetric.CALORIES -> s.averageEatenKcal?.let { kcal(it) } to
            "average a day, on the ${s.daysLogged} day${if (s.daysLogged == 1) "" else "s"} with meals logged"
        TrendMetric.WAIST -> h.waists.maxByOrNull { it.date }?.let { UnitConversions.formatLength(it.value, lengthUnit) } to
            s.waistChangeCm?.let { signed(it) { x -> UnitConversions.formatLength(x, lengthUnit) } + " $period" }
        TrendMetric.HEART -> h.heartRates.maxByOrNull { it.date }?.let { "${it.value.toInt()} bpm" } to
            s.averageHeartRate?.let { "average %.0f bpm $period".format(it) }
    }
    if (value == null) return
    Column(Modifier.padding(horizontal = 4.dp)) {
        val (n, u) = splitUnit(value)
        Figure(n, u, style = MaterialTheme.typography.displaySmall)
        caption?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Four figures for the period: eating, logging, waist and heart rate. */
@Composable
private fun SummaryTiles(s: TrendSummary, unit: WeightUnit, lengthUnit: HeightUnit) {
    val tiles = listOf(
        Triple("Average eaten", s.averageEatenKcal?.let { kcal(it) } ?: "–", "a day with meals"),
        Triple("Days logged", "${s.daysLogged} of ${s.days}", "with meals"),
        Triple("Waist change", s.waistChangeCm?.let { signed(it) { x -> UnitConversions.formatLength(x, lengthUnit) } } ?: "–", "first to last"),
        Triple("Resting heart rate", s.averageHeartRate?.let { "%.0f bpm".format(it) } ?: "–", "average"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value, note) ->
                    OutlinedCard(
                        Modifier.weight(1f).semantics(mergeDescendants = true) {},
                        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.SemiBold)
                            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    // Plain white (or near-black) surface: the chart colours were checked against it.
    OutlinedCard(
        Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** A row of the day list: the chart's table view. */
@Composable
private fun DayRow(d: DaySummary, unit: WeightUnit, lengthUnit: HeightUnit, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp).testTag("day${d.date}")) {
        Row(Modifier.fillMaxWidth()) {
            Text(d.date.display(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                d.eatenKcal?.let { e -> kcal(e) + (d.targetKcal?.let { " of ${kcal(it)}" } ?: "") } ?: "no meals",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val details = listOfNotNull(
            d.weightKg?.let { UnitConversions.formatWeight(it, unit) },
            d.activityKcal.takeIf { it > 0 }?.let { "activities + ${kcal(it)}" },
            d.waistCm?.let { "waist ${UnitConversions.formatLength(it, lengthUnit)}" },
            d.restingBpm?.let { "resting $it bpm" },
            "feeling noted".takeIf { d.feelingNoted },
        )
        if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, heightDp = 1150)
@Composable
private fun HistoryPreview() {
    val today = LocalDate.of(2026, 12, 14)
    val t = today.toEpochDay()
    val settings = app.mealtracker.data.settings.Settings(
        profile = app.mealtracker.data.settings.Profile(app.mealtracker.data.settings.Sex.MALE, LocalDate.of(1985, 3, 2), 180.0),
        goal = app.mealtracker.data.settings.Goal(startWeightKg = 90.0, startDate = today.minusDays(60), targetWeightKg = 84.0),
        onboardingComplete = true,
    )
    // Fictional example data: weighing most mornings, a slow downward drift.
    val weights = (0 until 30L).filter { it % 4 != 3L }.map {
        app.mealtracker.data.db.WeightEntry(epochDay = t - it, timestamp = 0, weightKg = 86.0 + it * 0.06 + (if (it % 3 == 0L) 0.3 else -0.2))
    }
    val meals = (0 until 30L).filter { it % 6 != 5L }.map { app.mealtracker.data.db.DayKcal(t - it, 1500.0 + (it * 137 % 600)) }
    val acts = (0 until 30L).filter { it % 7 < 5L }.map { app.mealtracker.data.db.DayKcal(t - it, 170.0) }
    val h = app.mealtracker.history.HistoryBuilder.build(
        settings, weights, meals, acts, HistoryRange.MONTH, today,
        app.mealtracker.ui.home.previewWaists(t), app.mealtracker.ui.home.previewHeartRates(t),
    )
    app.mealtracker.ui.theme.MealTrackerTheme { app.mealtracker.ui.theme.SectionTheme(app.mealtracker.ui.theme.Section.HISTORY) {
        androidx.compose.material3.Surface {
            HistoryContent(h, WeightUnit.KG, HistoryRange.MONTH, {}, {})
        }
    } }
}
