package app.mealtracker.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import app.mealtracker.data.deleteUndoably
import androidx.lifecycle.viewModelScope
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.BodyDao
import app.mealtracker.data.db.DayKcal
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.WaistEntry
import app.mealtracker.history.BodyReadings
import kotlinx.coroutines.flow.flowOf
import app.mealtracker.data.db.MealDao
import app.mealtracker.data.db.MealWithItems
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.DailyPlan
import app.mealtracker.domain.WeightProgress
import app.mealtracker.history.History
import app.mealtracker.history.HistoryBuilder
import app.mealtracker.history.HistoryRange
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
    /** The last 30 days, for the charts on the History card. */
    val history: History? = null,
    val latestWaist: WaistEntry? = null,
    /** The first waist measurement, for the change since. */
    val firstWaist: WaistEntry? = null,
    /** The most recent day's resting heart rate. */
    val restingHeartRate: RestingHeartRate? = null,
)

class HomeViewModel(
    settings: SettingsRepository,
    weights: WeightDao,
    private val meals: MealDao,
    private val activities: ActivityDao,
    logger: ActivityLogger? = null,
    today: LocalDate = LocalDate.now(),
    /** Reads recent days' steps and heart rate from the band (Health Connect). */
    bandSync: (suspend (LocalDate) -> Unit)? = null,
    body: BodyDao? = null,
    /** Where meal photos are kept (a deleted meal's photo goes once Undo has passed). */
    private val photoDir: java.io.File? = null,
) : ViewModel() {
    private val day = today.toEpochDay()

    /** What was just deleted from a card, while Undo is offered. */
    var deleted by androidx.compose.runtime.mutableStateOf<app.mealtracker.data.Deleted?>(null)

    fun deleteMeal(m: MealWithItems) = viewModelScope.launch {
        deleted = meals.deleteUndoably(m, photoDir ?: java.io.File(""))
    }

    fun deleteActivity(e: ActivityEntry) = viewModelScope.launch {
        deleted = activities.deleteUndoably(e)
    }

    init {
        // Automatic default activities for today and any days since the app was last opened.
        viewModelScope.launch {
            logger?.catchUp(today)
            bandSync?.let { sync -> runCatching { sync(today) } }
        }
    }

    private data class Month(
        val weights: List<WeightEntry>, val meals: List<DayKcal>, val activities: List<DayKcal>,
        val waists: List<WaistEntry>, val heartRates: List<RestingHeartRate>,
    )

    private val monthInputs = combine(
        weights.observeAll(),
        meals.observeDailyKcal(day - 40, day),
        activities.observeDailyKcal(day - 40, day),
        body?.observeWaists() ?: flowOf(emptyList()),
        body?.observeHeartRates() ?: flowOf(emptyList()),
    ) { w, m, a, waists, rates -> Month(w, m, a, waists, rates) }

    val state: StateFlow<HomeState?> = combine(
        settings.settings,
        weights.observeLatest(),
        meals.observeDay(day),
        activities.observeDay(day),
        monthInputs,
    ) { s, latest, todaysMeals, todays, month ->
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
            history = HistoryBuilder.build(
                s, month.weights, month.meals, month.activities, HistoryRange.MONTH, today, month.waists, month.heartRates,
            ),
            latestWaist = month.waists.firstOrNull(),
            firstWaist = month.waists.lastOrNull(),
            restingHeartRate = BodyReadings.latestHeartRate(month.heartRates),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
