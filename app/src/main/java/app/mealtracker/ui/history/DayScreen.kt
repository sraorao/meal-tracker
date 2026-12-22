package app.mealtracker.ui.history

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.UnitConversions
import app.mealtracker.ui.common.display
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))
private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private fun time(ms: Long) = TIME.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayScreen(vm: DayViewModel, onBack: () -> Unit, onOpenMeal: (Long) -> Unit, onAddMeal: () -> Unit) {
    val state by vm.state.collectAsState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vm.date.display()) },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        val unit = s.settings.units.weight
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section("Calories") {
                val target = s.plan?.intakeTarget
                Text(
                    kcal(s.eatenKcal) + (target?.let { " of ${kcal(it)}" } ?: ""),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                )
                if (target != null) {
                    LinearProgressIndicator(
                        progress = { (s.eatenKcal / target).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                    val diff = target - s.eatenKcal
                    Text(
                        if (diff >= 0) "${kcal(diff)} under target" else "${kcal(-diff)} over target",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Section("Meals") {
                if (s.meals.isEmpty()) Text("None logged.", style = MaterialTheme.typography.bodySmall)
                s.meals.forEach { m ->
                    Row(Modifier.fillMaxWidth().clickable { onOpenMeal(m.meal.id) }.padding(vertical = 4.dp)) {
                        Text("${time(m.meal.timestamp)}  ${m.meal.name}", Modifier.weight(1f))
                        Text(kcal(m.meal.totalKcal))
                    }
                }
                Button(onClick = onAddMeal) { Text("Add a meal for this day") }
            }
            Section("Activities") {
                if (s.activities.isEmpty()) Text("None logged.", style = MaterialTheme.typography.bodySmall)
                s.activities.forEach { a ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${a.description} · ${a.minutes} min", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(kcal(a.kcal), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Section("Weight") {
                if (s.weights.isEmpty()) Text("No weigh-in.", style = MaterialTheme.typography.bodySmall)
                s.weights.forEach { w -> Text(UnitConversions.formatWeight(w.weightKg, unit)) }
            }
            Section("Feeling") {
                if (s.feelings.isEmpty()) Text("Nothing noted.", style = MaterialTheme.typography.bodySmall)
                s.feelings.forEach { f -> app.mealtracker.ui.home.FeelingText(f) }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
