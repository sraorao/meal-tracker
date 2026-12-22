package app.mealtracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.mealtracker.ui.common.Thumbnail
import app.mealtracker.ui.history.CalorieChart
import app.mealtracker.ui.history.ChartKey
import app.mealtracker.ui.history.KeyShape
import app.mealtracker.ui.history.WeightChart
import app.mealtracker.ui.history.WaistChart
import app.mealtracker.ui.history.HeartRateChart
import app.mealtracker.ui.history.waistReadout
import app.mealtracker.ui.history.heartRateReadout
import app.mealtracker.ui.common.display
import app.mealtracker.data.db.HeartRateSource
import androidx.compose.material3.HorizontalDivider
import app.mealtracker.ui.history.barReadout
import app.mealtracker.ui.history.weightReadout
import app.mealtracker.ui.theme.Section
import app.mealtracker.ui.theme.SectionTheme
import app.mealtracker.ui.theme.sectionColours
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import app.mealtracker.ui.common.tabular
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.heightIn
import app.mealtracker.ui.theme.AppIcons
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.MealWithItems
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.GoalMode
import app.mealtracker.domain.UnitConversions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))

/** The cards on the Today screen, in swipe order. */
enum class HomePage(val title: String, val section: Section, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    MEALS("Meals", Section.MEALS, AppIcons.Meals),
    CALORIES("Calories", Section.CALORIES, AppIcons.Calories),
    ACTIVITY("Activity", Section.ACTIVITY, AppIcons.Activity),
    FEELING("Feeling", Section.FEELING, AppIcons.Feeling),
    WEIGHT("Weight", Section.WEIGHT, AppIcons.Weight),
    HISTORY("History", Section.HISTORY, AppIcons.History),
}

private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")
private val DAY_LETTER: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEEE")

/** The last seven days (or a week round the day shown): tap one to show it; a dot marks days with records. */
@Composable
private fun WeekStripRow(state: HomeState, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        WeekStrip.days(state.day, today).forEach { d ->
            val selected = d == state.day
            val logged = d in state.loggedDays
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .then(if (selected) Modifier.background(MaterialTheme.colorScheme.inverseSurface) else Modifier)
                    .clickable(onClickLabel = "Show this day") { onSelect(d) }
                    .padding(vertical = 6.dp)
                    .semantics(mergeDescendants = true) {
                        this.selected = selected
                        contentDescription = d.display(today) + (if (d != today && d != today.minusDays(1)) "" else ", " + DATE.format(d)) +
                            if (logged) ", has records" else ""
                    }
                    .testTag("day${d.toEpochDay()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val colour = if (selected) MaterialTheme.colorScheme.inverseOnSurface else ink
                Text(DAY_LETTER.format(d), style = MaterialTheme.typography.labelSmall, color = colour.copy(alpha = 0.75f))
                Text(
                    d.dayOfMonth.toString(), color = colour,
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                )
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (logged) colour else Color.Transparent))
            }
        }
    }
}

/** Today screen: one pastel card per topic, swiped sideways (or picked from the tabs above). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onLogWeight: () -> Unit,
    onActivities: () -> Unit,
    onMeal: (MealStart) -> Unit,
    onOpenMeal: (Long) -> Unit,
    onHistory: () -> Unit,
    photoPath: (String) -> String? = { null },
    today: LocalDate = LocalDate.now(),
    initialPage: Int = 0,
    onLogWaist: () -> Unit = {},
    onHeartRate: () -> Unit = {},
    onDeleteMeal: (MealWithItems) -> Unit = {},
    onDeleteActivity: (ActivityEntry) -> Unit = {},
    deleted: app.mealtracker.data.Deleted? = null,
    onDeletedHandled: () -> Unit = {},
    onSelectDay: (LocalDate) -> Unit = {},
    feelingForm: FeelingForm = remember { FeelingForm() },
    onSaveFeeling: () -> Unit = {},
    onDeleteFeeling: (app.mealtracker.data.db.FeelingEntry) -> Unit = {},
) {
    val pages = HomePage.entries
    val day = state.day
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    app.mealtracker.ui.common.UndoSnackbar(snackbar, deleted, onDeletedHandled)
    val pager = rememberPagerState(initialPage = initialPage) { pages.size }
    val scope = rememberCoroutineScope()
    var logOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        floatingActionButton = { if (!logOpen) LogButton { logOpen = true } },
        topBar = {
            TopAppBar(
                title = {
                    Column(Modifier.semantics(mergeDescendants = true) {}) {
                        Text(day.display(today).let { if (it.contains(' ')) WEEKDAY.format(day) else it })
                        Text(DATE.format(day), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    var picking by rememberSaveable { mutableStateOf(false) }
                    if (day != today) TextButton(onClick = { onSelectDay(today) }, modifier = Modifier.testTag("backToToday")) { Text("Today") }
                    IconButton(onClick = { onSelectDay(day.minusDays(1)) }, modifier = Modifier.testTag("prevDay")) {
                        Icon(AppIcons.ChevronLeft, contentDescription = "Previous day")
                    }
                    IconButton(onClick = { onSelectDay(day.plusDays(1)) }, enabled = day.isBefore(today), modifier = Modifier.testTag("nextDay")) {
                        Icon(AppIcons.ChevronRight, contentDescription = "Next day")
                    }
                    IconButton(onClick = { picking = true }) { Icon(AppIcons.Calendar, contentDescription = "Choose a day") }
                    if (picking) app.mealtracker.ui.common.PickDate(day, 5, onSelectDay) { picking = false }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        // The keyboard (Feeling card) shortens the page, so the box being typed in stays in view.
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            WeekStripRow(state, today, onSelectDay)
            // Card switcher: an icon chip per card in its colour; the current one filled and named.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pages.forEachIndexed { i, p ->
                    val c = sectionColours(p.section)
                    val selected = pager.currentPage == i
                    Surface(
                        onClick = { scope.launch { pager.animateScrollToPage(i) } },
                        shape = CircleShape,
                        color = if (selected) c.accent else c.container,
                        contentColor = if (selected) c.onAccent else c.ink,
                        modifier = Modifier.height(44.dp).then(if (selected) Modifier.weight(1f) else Modifier.width(40.dp))
                            .semantics { this.selected = selected; contentDescription = "${p.title} card" }
                            .testTag("tab${p.name}"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = if (selected) 10.dp else 0.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(p.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                // Shrinks to fit beside the other five at large font sizes.
                                val style = MaterialTheme.typography.labelLarge
                                androidx.compose.foundation.text.BasicText(
                                    p.title, maxLines = 1, style = style.copy(color = LocalContentColor.current),
                                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(start = 20.dp, end = 36.dp, top = 8.dp, bottom = 20.dp),
                pageSpacing = 12.dp,
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { i ->
                val page = pages[i]
                SectionTheme(page.section) {
                    // The page scrolls if a card is taller than the screen (e.g. many meals).
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    HomeCard(page, chip = cardChip(page, state, today)) {
                        when (page) {
                            HomePage.CALORIES -> CaloriesPage(state)
                            HomePage.MEALS -> MealsPage(state, onMeal, onOpenMeal, photoPath, onDeleteMeal)
                            HomePage.ACTIVITY -> ActivitiesPage(state, today, onDeleteActivity)
                            HomePage.FEELING -> FeelingPage(state.feelings, feelingForm, onSaveFeeling, onDeleteFeeling)
                            HomePage.WEIGHT -> WeightPage(state, today)
                            HomePage.HISTORY -> HistoryPage(state, onHistory)
                        }
                    }
                    // Room to scroll the card's end clear of the Log button.
                    Spacer(Modifier.height(88.dp))
                    }
                }
            }
        }
    }
    LogMenu(logOpen, logChoices(onMeal, onActivities, onLogWeight, onLogWaist, onHeartRate) {
        scope.launch { pager.animateScrollToPage(HomePage.FEELING.ordinal) }
    }) { logOpen = false }
    }
}

@Composable
private fun HomeCard(page: HomePage, chip: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().testTag("card${page.name}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // The chip goes under the title when both don't fit (large font sizes).
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(page.title, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleLarge)
                chip?.invoke()
            }
            content()
        }
    }
}

/** The chip at the top right of a card: calorie status, or the week's weight change. */
private fun cardChip(page: HomePage, state: HomeState, today: LocalDate): (@Composable () -> Unit)? = when (page) {
    HomePage.CALORIES -> state.plan?.let { plan ->
        {
            val st = CardFacts.calorieStatus(state.eatenKcal, plan.intakeTarget)
            val c = sectionColours(if (st.over) Section.CALORIES else Section.MEALS)
            InfoChip(st.text, if (st.over) c.accent else c.container, if (st.over) c.onAccent else c.ink, if (st.over) null else AppIcons.Check)
        }
    }
    HomePage.WEIGHT -> state.history?.let { CardFacts.weekChange(it.average) }?.let { ch ->
        {
            val unit = state.settings.units.weight.let { if (it == WeightUnit.STONE) WeightUnit.LB else it }
            val c = sectionColours(Section.WEIGHT)
            val sign = if (ch < -0.05) "−" else if (ch > 0.05) "+" else "±"
            InfoChip(
                "$sign${UnitConversions.formatWeight(abs(ch), unit)} this week",
                MaterialTheme.colorScheme.surface, c.ink,
                if (ch < -0.05) AppIcons.TrendDown else if (ch > 0.05) AppIcons.Trends else null,
            )
        }
    }
    else -> null
}

/** A lighter tile inside a card, for list rows. */
@Composable
internal fun Tile(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        // Opaque, so the red "Delete" behind a swiped tile doesn't show through.
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f).compositeOver(MaterialTheme.colorScheme.primaryContainer),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Ring showing eaten against target; the middle says what's left. */
@Composable
private fun CalorieRing(eaten: Double, target: Double) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
    val over = eaten > target
    // The ring fills and the number counts to new values rather than jumping.
    val fraction by androidx.compose.animation.core.animateFloatAsState(
        (eaten / target).toFloat().coerceIn(0f, 1f), androidx.compose.animation.core.tween(700), label = "ring",
    )
    val shown by androidx.compose.animation.core.animateIntAsState(
        CalorieEngine.display(abs(target - eaten)).toInt(), androidx.compose.animation.core.tween(700), label = "left",
    )
    val remaining = target - eaten
    Box(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {
            contentDescription = "Eaten ${kcal(eaten)} of ${kcal(target)}"
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(200.dp)) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(accent, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "%,d".format(shown),
                style = MaterialTheme.typography.displaySmall.tabular(), fontWeight = FontWeight.SemiBold,
            )
            Text(if (over) "kcal over" else "kcal left", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CaloriesPage(state: HomeState) {
    val plan = state.plan
    if (plan == null) {
        Text("Add your profile and a weight to see your daily target.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val unit = state.settings.units.weight
    val rate = state.settings.goal.rateKgPerWeek
    CalorieRing(state.eatenKcal, plan.intakeTarget)
    Row(Modifier.fillMaxWidth()) {
        Stat("Eaten", kcal(state.eatenKcal), Modifier.weight(1f))
        Stat("Target", kcal(plan.intakeTarget), Modifier.weight(1f))
        Stat("Activity", "+ " + kcal(plan.activityKcal), Modifier.weight(1f))
    }
    CardFacts.macros(state.meals)?.let { m ->
        Tile {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Where the calories came from" + if (m.mealsWith < m.meals) " (${m.mealsWith} of ${m.meals} meals)" else "",
                    style = MaterialTheme.typography.labelLarge,
                )
                MacroSplit(m)
            }
        }
    }
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { open = !open }
            .padding(vertical = 10.dp).testTag("breakdown"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("How your target is worked out", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Icon(
            AppIcons.ChevronDown, contentDescription = if (open) "Hide" else "Show",
            modifier = Modifier.size(20.dp).rotate(if (open) 180f else 0f),
        )
    }
    if (!open) {
        if (plan.floorApplied) Text(
            "Raised to your minimum daily intake.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
        )
        return
    }
    Line("Resting energy (BMR)", kcal(plan.bmr))
    Line("Daily living (BMR × ${CalorieEngine.SEDENTARY_FACTOR})", kcal(plan.baseline))
    Line("Activities today", "+ " + kcal(plan.activityKcal))
    Line("Requirement", kcal(plan.requirement))
    val rateText = UnitConversions.formatWeight(rate, if (unit == WeightUnit.KG) WeightUnit.KG else WeightUnit.LB)
    when (plan.mode) {
        GoalMode.LOSE -> Line("To lose $rateText a week", "− " + kcal(abs(plan.adjustment)))
        GoalMode.GAIN -> Line("To gain $rateText a week", "+ " + kcal(plan.adjustment))
        GoalMode.MAINTAIN -> Line("Maintaining", "± 0 kcal")
    }
    Line("Target intake", kcal(plan.intakeTarget))
    if (plan.floorApplied) {
        Text(
            "Raised to your minimum daily intake. At this rate the planned deficit would be too large.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BigNumber(value: String, caption: String) {
    Column {
        val (number, unit) = app.mealtracker.ui.common.splitUnit(value)
        app.mealtracker.ui.common.Figure(number, unit)
        Text(caption, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MealsPage(
    state: HomeState,
    onMeal: (MealStart) -> Unit,
    onOpenMeal: (Long) -> Unit,
    photoPath: (String) -> String?,
    onDelete: (MealWithItems) -> Unit,
) {
    BigNumber(kcal(state.eatenKcal), if (state.meals.size == 1) "from 1 meal" else "from ${state.meals.size} meals")
    // Quick starts for the commonest thing to log.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickStart("Photo", AppIcons.Camera, "mealPhoto", Modifier.weight(1f)) { onMeal(MealStart.PHOTO) }
        QuickStart("Describe", AppIcons.Mic, "mealDescribe", Modifier.weight(1f)) { onMeal(MealStart.DESCRIBE) }
        QuickStart("By hand", AppIcons.Edit, "mealHand", Modifier.weight(1f)) { onMeal(MealStart.HAND) }
    }
    if (state.meals.isEmpty()) Text("No meals yet. Take a photo of your plate to start.", style = MaterialTheme.typography.bodySmall)
    // Touch and hold rather than swipe: the cards themselves swipe sideways.
    state.meals.forEach { m -> key(m.meal.id) {
        app.mealtracker.ui.common.HoldForMenu(
            listOf(
                app.mealtracker.ui.common.RowAction("Edit", AppIcons.Edit) { onOpenMeal(m.meal.id) },
                app.mealtracker.ui.common.RowAction("Delete", AppIcons.Delete) { onDelete(m) },
            ),
            Modifier.testTag("meal${m.meal.id}"),
            onClick = { onOpenMeal(m.meal.id) },
        ) {
        Tile {
            m.meal.photoFile?.let(photoPath)?.let { path ->
                Thumbnail(path, Modifier.clip(MaterialTheme.shapes.small), size = 44.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(m.meal.name, style = MaterialTheme.typography.bodyLarge)
                Text(TIME.format(Instant.ofEpochMilli(m.meal.timestamp).atZone(ZoneId.systemDefault())), style = MaterialTheme.typography.bodySmall)
            }
            Text(kcal(m.meal.totalKcal), style = MaterialTheme.typography.titleSmall)
        }
        }
    } }
    if (state.meals.isNotEmpty()) Text("Touch and hold a meal to edit or delete it.", style = MaterialTheme.typography.bodySmall)
}

/** A small button with an icon over its label (the Meals card's Photo, Describe, By hand). */
@Composable
private fun QuickStart(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier.heightIn(min = 64.dp).testTag(tag),
    ) {
        Column(
            Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            // Shrinks to fit rather than cutting the word off at large font sizes.
            val style = MaterialTheme.typography.labelLarge
            androidx.compose.foundation.text.BasicText(
                label, maxLines = 1, style = style.copy(color = LocalContentColor.current),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize),
            )
        }
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

@Composable
private fun ActivitiesPage(
    state: HomeState,
    today: LocalDate,
    onDelete: (ActivityEntry) -> Unit,
) {
    BigNumber("+ " + kcal(state.activities.sumOf { it.kcal }), if (state.day == today) "added to today's allowance" else "added to the day's allowance")
    if (state.activities.isEmpty()) Text(
        if (state.day == today) "No activities yet today. Tap Log to add one." else "No activities this day. Tap Log to add one.",
        style = MaterialTheme.typography.bodySmall,
    )
    state.activities.forEach { a -> key(a.id) {
        app.mealtracker.ui.common.HoldForMenu(listOf(app.mealtracker.ui.common.RowAction("Delete", AppIcons.Delete) { onDelete(a) })) {
        Tile {
            Column(Modifier.weight(1f)) {
                Text(a.description, style = MaterialTheme.typography.bodyLarge)
                Text("${a.minutes} min", style = MaterialTheme.typography.bodySmall)
            }
            Text(kcal(a.kcal), style = MaterialTheme.typography.titleSmall)
        }
        }
    } }
    if (state.activities.isNotEmpty()) Text("Touch and hold an activity to delete it.", style = MaterialTheme.typography.bodySmall)
    SubHeading("Resting heart rate")
    val hr = state.restingHeartRate
    if (hr == null) {
        Text(
            "None yet. Tap Log to add one, or it comes from your band if it records heart rate.",
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        val day = LocalDate.ofEpochDay(hr.epochDay)
        val avg = state.history?.heartRateAverage?.lastOrNull()?.takeIf { it.date == day }
        BigNumber(
            "${hr.bpm} bpm",
            listOfNotNull(
                day.display(today),
                when (hr.source) {
                    HeartRateSource.MANUAL -> "entered"
                    HeartRateSource.BAND -> "from your band"
                    HeartRateSource.BAND_ESTIMATE -> "estimated from your band"
                },
                avg?.let { "7-day average %.0f".format(it.value) },
            ).joinToString(" · "),
        )
        state.history?.takeIf { it.heartRates.size >= 2 }?.let { h ->
            Sparkline(
                h.heartRates.map { it.date to it.value }, h.from, h.to, sectionColours(Section.ACTIVITY).accent,
                "Resting heart rate over the last 30 days: from ${h.heartRates.first().value.toInt()} to ${h.heartRates.last().value.toInt()} beats a minute",
            )
        }
    }
}

/** A heading for a second topic inside a card. */
@Composable
private fun SubHeading(text: String) {
    HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun WeightPage(state: HomeState, today: LocalDate) {
    val unit = state.settings.units.weight
    val goal = state.settings.goal
    state.latestWeight?.let { BigNumber(UnitConversions.formatWeight(it.weightKg, unit), "latest weigh-in, " + LocalDate.ofEpochDay(it.epochDay).display(today).let { d -> if (d.contains(' ')) d else d.lowercase() }) }
        ?: Text("No weigh-ins yet. Tap Log, then Weight.", style = MaterialTheme.typography.bodyMedium)
    state.history?.takeIf { it.weighIns.size >= 2 }?.let { h ->
        val c = sectionColours(Section.WEIGHT)
        Sparkline(
            h.weighIns.map { it.date to it.kg }, h.from, h.to, c.accent,
            "Weight over the last 30 days: from ${UnitConversions.formatWeight(h.weighIns.first().kg, unit)} " +
                "to ${UnitConversions.formatWeight(h.weighIns.last().kg, unit)}",
        )
    }
    state.progress?.let { p ->
        val progress by androidx.compose.animation.core.animateFloatAsState(
            p.fraction.toFloat(), androidx.compose.animation.core.tween(700), label = "progress",
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(CircleShape),
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Row(Modifier.fillMaxWidth()) {
            Text("Start ${UnitConversions.formatWeight(goal.startWeightKg!!, unit)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text("Target ${UnitConversions.formatWeight(goal.targetWeightKg!!, unit)}", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (p.reached) "Target reached. Eating to maintain."
            else "${UnitConversions.formatWeight(p.remainingKg, unit)} to go" +
                (p.weeksToGo?.let {
                    ", about ${ceil(it).toInt()} weeks (${CardFacts.roughly(CardFacts.goalDate(today, it), today)}) at your planned rate"
                } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    SubHeading("Waist")
    val lengthUnit = state.settings.units.height
    val waist = state.latestWaist
    if (waist == null) {
        Text("No measurements yet. Measure round your middle, level with your belly button, then tap Log.", style = MaterialTheme.typography.bodySmall)
    } else {
        val first = state.firstWaist
        val change = first?.takeIf { it.id != waist.id }?.let { waist.waistCm - it.waistCm }
        BigNumber(
            UnitConversions.formatLength(waist.waistCm, lengthUnit),
            listOfNotNull(
                LocalDate.ofEpochDay(waist.epochDay).display(today),
                change?.let {
                    (if (it < 0) "−" else "+") + UnitConversions.formatLength(abs(it), lengthUnit) +
                        " since " + SHORT_DATE.format(LocalDate.ofEpochDay(first.epochDay))
                },
            ).joinToString(" · "),
        )
        state.settings.profile.heightCm?.let { h ->
            val ratio = waist.waistCm / h
            var info by rememberSaveable { mutableStateOf(false) }
            Tile {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Waist-to-height %.2f".format(ratio), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { info = true }, modifier = Modifier.size(32.dp)) {
                            Icon(AppIcons.Info, contentDescription = "About waist-to-height", modifier = Modifier.size(20.dp))
                        }
                    }
                    WaistGauge(
                        ratio,
                        good = sectionColours(Section.MEALS).container,
                        high = sectionColours(Section.CALORIES).container,
                        ink = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (info) AlertDialog(
                onDismissRequest = { info = false },
                confirmButton = { TextButton(onClick = { info = false }) { Text("OK") } },
                title = { Text("Waist-to-height ratio") },
                text = {
                    Text(
                        "Your waist divided by your height. The usual advice (for example from the UK's NICE) is to keep " +
                            "it below 0.5: your waist less than half your height. Yours is %.2f. ".format(ratio) +
                            "Waist often keeps shrinking when the scales stall, so it's a useful second measure."
                    )
                },
            )
        }
    }
}

@Composable
private fun HistoryPage(state: HomeState, onHistory: () -> Unit) {
    val h = state.history
    val unit = state.settings.units.weight
    if (h != null) {
        MiniChart("Weight, last 30 days", onHistory) {
            if (h.weighIns.isEmpty() && h.average.isEmpty()) {
                Text("No weigh-ins in the last 30 days.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(weightReadout(h, h.weighIns.lastOrNull()?.date ?: h.to, unit), style = MaterialTheme.typography.bodySmall)
                ChartKey(listOf("Weigh-ins" to KeyShape.DOT, "7-day average" to KeyShape.LINE, "Target" to KeyShape.REFERENCE))
                WeightChart(h, unit, selected = null, onSelect = null, height = 160.dp)
            }
        }
        MiniChart("Calories eaten, last 30 days", onHistory) {
            val last = h.bars.indexOfLast { it.eatenKcal != null }
            if (last < 0) {
                Text("No meals logged in the last 30 days.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(barReadout(h.bars[last], h.barDays), style = MaterialTheme.typography.bodySmall)
                ChartKey(listOf("Eaten" to KeyShape.BAR, "Target" to KeyShape.REFERENCE))
                CalorieChart(h, selected = null, onSelect = null, height = 160.dp)
            }
        }
    }
    if (h != null && h.waists.isNotEmpty()) {
        MiniChart("Waist, last 30 days", onHistory) {
            Text(waistReadout(h, h.waists.last().date, state.settings.units.height), style = MaterialTheme.typography.bodySmall)
            WaistChart(h, state.settings.units.height, selected = null, onSelect = null, height = 140.dp)
        }
    }
    if (h != null && h.heartRates.isNotEmpty()) {
        MiniChart("Resting heart rate, last 30 days", onHistory) {
            Text(heartRateReadout(h, h.heartRates.last().date), style = MaterialTheme.typography.bodySmall)
            ChartKey(listOf("Daily" to KeyShape.DOT, "7-day average" to KeyShape.LINE))
            HeartRateChart(h, selected = null, onSelect = null, height = 140.dp)
        }
    }
    Text(
        "Tap a chart, or Trends below, for 90 days, a year or all time, values for any day, and every day's meals.",
        style = MaterialTheme.typography.bodySmall,
    )
}

/** A chart on a plain card (its colours were checked against white); tap opens History. */
@Composable
private fun MiniChart(title: String, onOpen: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

private class PageProvider : androidx.compose.ui.tooling.preview.PreviewParameterProvider<Int> {
    override val values = sequenceOf(0, 1, 2, 3, 4, 5)
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 400, heightDp = 860)
@androidx.compose.ui.tooling.preview.Preview(
    name = "dark", showBackground = true, widthDp = 400, heightDp = 860,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES or android.content.res.Configuration.UI_MODE_TYPE_NORMAL,
)
@androidx.compose.ui.tooling.preview.Preview(name = "large", showBackground = true, widthDp = 400, heightDp = 860, fontScale = 2f)
@Composable
private fun HomePreview(@androidx.compose.ui.tooling.preview.PreviewParameter(PageProvider::class) page: Int) {
    val goal = app.mealtracker.data.settings.Goal(startWeightKg = 90.0, targetWeightKg = 80.0, rateKgPerWeek = 0.5)
    val profile = app.mealtracker.data.settings.Profile(
        app.mealtracker.data.settings.Sex.MALE, java.time.LocalDate.of(1985, 3, 2), 180.0,
    )
    val today = java.time.LocalDate.of(2026, 12, 14)
    app.mealtracker.ui.theme.MealTrackerTheme {
        HomeScreen(
            HomeState(
                settings = app.mealtracker.data.settings.Settings(profile = profile, goal = goal, onboardingComplete = true),
                latestWeight = app.mealtracker.data.db.WeightEntry(epochDay = today.toEpochDay(), timestamp = 0, weightKg = 86.0),
                day = today,
                loggedDays = listOf(0L, 1, 2, 4, 5, 6).map { today.minusDays(it) }.toSet(),
                meals = listOf(
                    app.mealtracker.data.db.MealWithItems(
                        app.mealtracker.data.db.Meal(
                            id = 1, epochDay = 0, timestamp = 1_765_710_000_000, name = "Porridge with banana",
                            totalKcal = 390.0, proteinG = 12.0, carbsG = 68.0, fatG = 8.0, source = app.mealtracker.data.db.MealSource.CLAUDE,
                        ),
                        emptyList(),
                    ),
                    app.mealtracker.data.db.MealWithItems(
                        app.mealtracker.data.db.Meal(
                            id = 2, epochDay = 0, timestamp = 1_765_724_400_000, name = "Chicken salad sandwich",
                            totalKcal = 250.0, proteinG = 17.0, carbsG = 15.0, fatG = 13.0, source = app.mealtracker.data.db.MealSource.CLAUDE,
                        ),
                        emptyList(),
                    ),
                ),
                eatenKcal = 640.0,
                activities = listOf(
                    app.mealtracker.data.db.ActivityEntry(id = 1, epochDay = 0, timestamp = 0, description = "Walking, brisk (3.5–3.9 mph)", met = 4.8, minutes = 40, kcal = 154.0),
                    app.mealtracker.data.db.ActivityEntry(id = 2, epochDay = 0, timestamp = 0, description = "Steps: 8,200 (3,200 above 5,000)", met = 3.5, minutes = 32, kcal = 115.0, source = app.mealtracker.data.db.ActivitySource.STEPS),
                ),
                plan = CalorieEngine.dailyPlan(profile, goal, 86.0, 269.0, today),
                progress = CalorieEngine.progress(goal, 86.0),
                history = run {
                    // Fictional example data: weighing most mornings, a slow downward drift.
                    val t = today.toEpochDay()
                    val settings = app.mealtracker.data.settings.Settings(profile = profile, goal = goal.copy(startDate = today.minusDays(60)), onboardingComplete = true)
                    val weights = (0 until 30L).filter { it % 4 != 3L }.map {
                        app.mealtracker.data.db.WeightEntry(epochDay = t - it, timestamp = 0, weightKg = 86.0 + it * 0.06 + (if (it % 3 == 0L) 0.3 else -0.2))
                    }
                    val meals = (0 until 30L).filter { it % 6 != 5L }.map { app.mealtracker.data.db.DayKcal(t - it, 1500.0 + (it * 137 % 600)) }
                    val acts = (0 until 30L).filter { it % 7 < 5L }.map { app.mealtracker.data.db.DayKcal(t - it, 170.0) }
                    app.mealtracker.history.HistoryBuilder.build(
                        settings, weights, meals, acts, app.mealtracker.history.HistoryRange.MONTH, today,
                        previewWaists(t), previewHeartRates(t),
                    )
                },
                latestWaist = previewWaists(today.toEpochDay()).last(),
                firstWaist = previewWaists(today.toEpochDay()).first(),
                restingHeartRate = previewHeartRates(today.toEpochDay()).last(),
                feelings = listOf(
                    app.mealtracker.data.db.FeelingEntry(id = 1, epochDay = 0, timestamp = 1_765_724_400_000, physical = "Bloated, tired", mental = "Calm"),
                ),
            ),
            onLogWeight = {}, onActivities = {}, onMeal = {}, onOpenMeal = {}, onHistory = {},
            today = today, initialPage = page,
            feelingForm = remember { FeelingForm().apply { physical = "Headache"; mental = "Focused, a bit rushed" } },
        )
    }
}

// Fictional example data for the previews: a waist measured weekly, a band resting heart rate most days.
internal fun previewWaists(t: Long) = (0..4L).map {
    app.mealtracker.data.db.WaistEntry(id = it + 1, epochDay = t - 28 + it * 7, timestamp = 0, waistCm = 97.0 - it * 0.6 - (if (it == 2L) 0.4 else 0.0))
}

internal fun previewHeartRates(t: Long) = (0 until 30L).filter { it % 9 != 4L }.map {
    app.mealtracker.data.db.RestingHeartRate(
        epochDay = t - 29 + it, timestamp = 0, bpm = 64 - (it / 8).toInt() + listOf(0, 2, -1, 1, -2)[(it % 5).toInt()],
        source = app.mealtracker.data.db.HeartRateSource.BAND,
    )
}
