package app.mealtracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.domain.UnitConversions

/** Placeholder home screen until the Today dashboard (E7) is built. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(settings: Settings, latestWeight: WeightEntry?, onEditProfile: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Today") },
                actions = { TextButton(onClick = onEditProfile) { Text("Profile") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val u = settings.units
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your goal", style = MaterialTheme.typography.titleMedium)
                    latestWeight?.let { Text("Current: ${UnitConversions.formatWeight(it.weightKg, u.weight)}") }
                    settings.goal.targetWeightKg?.let { Text("Target: ${UnitConversions.formatWeight(it, u.weight)}") }
                    settings.goal.startWeightKg?.let { Text("Started at: ${UnitConversions.formatWeight(it, u.weight)}") }
                    Text("Meal analysis: ${settings.aiApp.label}")
                }
            }
            Text(
                "Meals, activities and the calorie dashboard are coming in later versions.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun HomePreview() {
    app.mealtracker.ui.theme.MealTrackerTheme {
        HomeScreen(
            settings = Settings(
                goal = app.mealtracker.data.settings.Goal(startWeightKg = 82.0, targetWeightKg = 72.0),
                onboardingComplete = true,
            ),
            latestWeight = WeightEntry(epochDay = 0, timestamp = 0, weightKg = 80.4),
            onEditProfile = {},
        )
    }
}
