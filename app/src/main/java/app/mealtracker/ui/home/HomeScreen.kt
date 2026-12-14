package app.mealtracker.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.DailyPlan
import app.mealtracker.domain.GoalMode
import app.mealtracker.domain.UnitConversions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))

/** Today screen. History and trend charts arrive with E7. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onEditProfile: () -> Unit,
    onBackup: () -> Unit,
    onLogWeight: () -> Unit,
    onActivities: () -> Unit,
    onAddMeal: () -> Unit,
    onOpenMeal: (Long) -> Unit,
    onAiTest: () -> Unit,
    onHistory: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Today") },
                actions = {
                    TextButton(onClick = onBackup) { Text("Backup") }
                    TextButton(onClick = onEditProfile) { Text("Profile") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.plan?.let { CaloriesCard(it, state.eatenKcal, state.settings.goal.rateKgPerWeek, state.settings.units.weight) }
            OutlinedButton(onClick = onHistory, modifier = Modifier.testTag("history")) { Text("History and charts") }
            MealsCard(state, onAddMeal, onOpenMeal)
            ActivitiesCard(state, onActivities)
            WeightCard(state, onLogWeight)
            TextButton(onClick = onAiTest) { Text("AI link test") }
        }
    }
}

@Composable
private fun CaloriesCard(plan: DailyPlan, eaten: Double, rate: Double, unit: WeightUnit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Calories today", style = MaterialTheme.typography.titleMedium)
            Text(kcal(plan.intakeTarget), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("target intake", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { (eaten / plan.intakeTarget).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
            )
            Text("Eaten ${kcal(eaten)}  ·  Remaining ${kcal(plan.intakeTarget - eaten)}", style = MaterialTheme.typography.bodyMedium)

            Text("How it's worked out", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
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
            if (plan.floorApplied) {
                Text(
                    "Raised to your minimum daily intake. At this rate the planned deficit would be too large.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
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
private fun ActivitiesCard(state: HomeState, onActivities: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Activities", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (state.activities.isNotEmpty()) Text("+ " + kcal(state.activities.sumOf { it.kcal }), style = MaterialTheme.typography.titleSmall)
            }
            if (state.activities.isEmpty()) Text("None logged today.", style = MaterialTheme.typography.bodySmall)
            state.activities.forEach { Line("${it.description} · ${it.minutes} min", kcal(it.kcal)) }
            Button(onClick = onActivities, modifier = Modifier.padding(top = 4.dp)) { Text("Log activity") }
        }
    }
}

@Composable
private fun MealsCard(state: HomeState, onAddMeal: () -> Unit, onOpenMeal: (Long) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Meals", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (state.meals.isNotEmpty()) Text(kcal(state.eatenKcal), style = MaterialTheme.typography.titleSmall)
            }
            if (state.meals.isEmpty()) Text("None logged today.", style = MaterialTheme.typography.bodySmall)
            state.meals.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenMeal(m.meal.id) }.padding(vertical = 4.dp)
                        .testTag("meal${m.meal.id}"),
                ) {
                    Text(
                        "${TIME.format(Instant.ofEpochMilli(m.meal.timestamp).atZone(ZoneId.systemDefault()))}  ${m.meal.name}",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(kcal(m.meal.totalKcal), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onAddMeal, modifier = Modifier.padding(top = 4.dp).testTag("addMeal")) { Text("Add meal") }
        }
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun WeightCard(state: HomeState, onLogWeight: () -> Unit) {
    val unit = state.settings.units.weight
    val goal = state.settings.goal
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Weight", style = MaterialTheme.typography.titleMedium)
            state.latestWeight?.let {
                Text(UnitConversions.formatWeight(it.weightKg, unit), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            }
            state.progress?.let { p ->
                LinearProgressIndicator(
                    progress = { p.fraction.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
                )
                Row(Modifier.fillMaxWidth()) {
                    Text("Start ${UnitConversions.formatWeight(goal.startWeightKg!!, unit)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text("Target ${UnitConversions.formatWeight(goal.targetWeightKg!!, unit)}", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    if (p.reached) "Target reached. Eating to maintain."
                    else "${UnitConversions.formatWeight(p.remainingKg, unit)} to go" +
                        (p.weeksToGo?.let { ", about ${ceil(it).toInt()} weeks at your planned rate" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(onClick = onLogWeight, modifier = Modifier.padding(top = 4.dp)) { Text("Log weight") }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, heightDp = 900)
@Composable
private fun HomePreview() {
    val goal = app.mealtracker.data.settings.Goal(startWeightKg = 90.0, targetWeightKg = 80.0, rateKgPerWeek = 0.5)
    val profile = app.mealtracker.data.settings.Profile(
        app.mealtracker.data.settings.Sex.MALE, java.time.LocalDate.of(1985, 3, 2), 180.0,
    )
    val today = java.time.LocalDate.of(2026, 12, 14)
    app.mealtracker.ui.theme.MealTrackerTheme {
        HomeScreen(
            HomeState(
                settings = app.mealtracker.data.settings.Settings(profile = profile, goal = goal, onboardingComplete = true),
                latestWeight = app.mealtracker.data.db.WeightEntry(epochDay = 0, timestamp = 0, weightKg = 86.0),
                meals = listOf(
                    app.mealtracker.data.db.MealWithItems(
                        app.mealtracker.data.db.Meal(
                            id = 1, epochDay = 0, timestamp = 1_765_710_000_000, name = "Porridge with banana",
                            totalKcal = 390.0, source = app.mealtracker.data.db.MealSource.CLAUDE,
                        ),
                        emptyList(),
                    ),
                    app.mealtracker.data.db.MealWithItems(
                        app.mealtracker.data.db.Meal(
                            id = 2, epochDay = 0, timestamp = 1_765_724_400_000, name = "Chicken salad sandwich",
                            totalKcal = 250.0, source = app.mealtracker.data.db.MealSource.MANUAL,
                        ),
                        emptyList(),
                    ),
                ),
                eatenKcal = 640.0,
                activities = listOf(
                    app.mealtracker.data.db.ActivityEntry(id = 1, epochDay = 0, timestamp = 0, description = "Walking, brisk (3.5–3.9 mph)", met = 4.8, minutes = 40, kcal = 154.0),
                ),
                plan = CalorieEngine.dailyPlan(profile, goal, 86.0, 154.0, today),
                progress = CalorieEngine.progress(goal, 86.0),
            ),
            onEditProfile = {}, onBackup = {}, onLogWeight = {}, onActivities = {}, onAddMeal = {}, onOpenMeal = {}, onAiTest = {}, onHistory = {},
        )
    }
}
