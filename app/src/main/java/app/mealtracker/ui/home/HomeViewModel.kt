package app.mealtracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.MealDao
import app.mealtracker.data.db.MealWithItems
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
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeState(
    val settings: Settings,
    val latestWeight: WeightEntry?,
    val meals: List<MealWithItems>,
    val eatenKcal: Double,
    val activities: List<ActivityEntry>,
    val plan: DailyPlan?,
    val progress: WeightProgress?,
)

class HomeViewModel(
    settings: SettingsRepository,
    weights: WeightDao,
    meals: MealDao,
    activities: ActivityDao,
    logger: ActivityLogger? = null,
    today: LocalDate = LocalDate.now(),
    /** Counts the band's steps for recent days (Health Connect). */
    stepSync: (suspend (LocalDate) -> Unit)? = null,
) : ViewModel() {
    private val day = today.toEpochDay()

    init {
        // Automatic default activities for today and any days since the app was last opened.
        viewModelScope.launch {
            logger?.catchUp(today)
            stepSync?.let { sync -> runCatching { sync(today) } }
        }
    }

    val state: StateFlow<HomeState?> = combine(
        settings.settings,
        weights.observeLatest(),
        meals.observeDay(day),
        activities.observeDay(day),
    ) { s, latest, todaysMeals, todays ->
        val activity = todays.sumOf { it.kcal }
        val current = latest?.weightKg ?: s.goal.startWeightKg
        HomeState(
            settings = s,
            latestWeight = latest,
            meals = todaysMeals,
            eatenKcal = todaysMeals.sumOf { it.meal.totalKcal },
            activities = todays,
            plan = current?.let { CalorieEngine.dailyPlan(s.profile, s.goal, it, activity, today) },
            progress = current?.let { CalorieEngine.progress(s.goal, it) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
