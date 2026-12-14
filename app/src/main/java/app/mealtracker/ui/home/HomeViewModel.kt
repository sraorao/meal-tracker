package app.mealtracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.MealDao
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.DailyPlan
import app.mealtracker.domain.WeightProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class HomeState(
    val settings: Settings,
    val latestWeight: WeightEntry?,
    val eatenKcal: Double,
    val plan: DailyPlan?,
    val progress: WeightProgress?,
)

class HomeViewModel(
    settings: SettingsRepository,
    weights: WeightDao,
    meals: MealDao,
    activities: ActivityDao,
    today: LocalDate = LocalDate.now(),
) : ViewModel() {
    private val day = today.toEpochDay()

    val state: StateFlow<HomeState?> = combine(
        settings.settings,
        weights.observeLatest(),
        meals.observeKcalForDay(day),
        activities.observeKcalForDay(day),
    ) { s, latest, eaten, activity ->
        val current = latest?.weightKg ?: s.goal.startWeightKg
        HomeState(
            settings = s,
            latestWeight = latest,
            eatenKcal = eaten,
            plan = current?.let { CalorieEngine.dailyPlan(s.profile, s.goal, it, activity, today) },
            progress = current?.let { CalorieEngine.progress(s.goal, it) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
