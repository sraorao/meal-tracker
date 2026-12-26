package app.mealtracker.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import app.mealtracker.history.History
import app.mealtracker.history.HistoryBuilder
import app.mealtracker.history.HistoryRange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class HistoryState(val settings: Settings, val history: History)

class HistoryViewModel(
    settings: SettingsRepository,
    weights: WeightDao,
    meals: MealDao,
    activities: ActivityDao,
    today: LocalDate = LocalDate.now(),
    body: app.mealtracker.data.db.BodyDao? = null,
    feelings: app.mealtracker.data.db.FeelingDao? = null,
) : ViewModel() {
    val range = MutableStateFlow(HistoryRange.MONTH)

    private val today = MutableStateFlow(today)

    /** The date may have changed while the app stayed open. */
    fun onToday(d: LocalDate) { today.value = d }

    private val bodyReadings = combine(
        body?.observeWaists() ?: kotlinx.coroutines.flow.flowOf(emptyList()),
        body?.observeHeartRates() ?: kotlinx.coroutines.flow.flowOf(emptyList()),
        feelings?.observeDays() ?: kotlinx.coroutines.flow.flowOf(emptyList()),
    ) { w, hr, f -> Triple(w, hr, f.toSet()) }

    private class Records(
        val today: LocalDate, val weights: List<WeightEntry>,
        val meals: List<app.mealtracker.data.db.DayKcal>, val activities: List<app.mealtracker.data.db.DayKcal>,
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val records = this.today.flatMapLatest { d ->
        combine(
            weights.observeAll(),
            meals.observeDailyKcal(0, d.toEpochDay()),
            activities.observeDailyKcal(0, d.toEpochDay()),
        ) { w, m, a -> Records(d, w, m, a) }
    }

    val state: StateFlow<HistoryState?> = combine(
        settings.settings, records, bodyReadings, range,
    ) { s, rec, (waists, rates, feelingDays), r ->
        HistoryState(s, HistoryBuilder.build(s, rec.weights, rec.meals, rec.activities, r, rec.today, waists, rates, feelingDays))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

data class DayState(
    val date: LocalDate,
    val settings: Settings,
    val meals: List<MealWithItems>,
    val activities: List<ActivityEntry>,
    val weights: List<WeightEntry>,
    val plan: DailyPlan?,
    val feelings: List<app.mealtracker.data.db.FeelingEntry> = emptyList(),
) {
    val eatenKcal get() = meals.sumOf { it.meal.totalKcal }
}

/** One past (or present) day: its meals, activities and weigh-ins, and the target that applied. */
class DayViewModel(
    settings: SettingsRepository,
    weights: WeightDao,
    meals: MealDao,
    activities: ActivityDao,
    val date: LocalDate,
    feelings: app.mealtracker.data.db.FeelingDao? = null,
) : ViewModel() {
    private val day = date.toEpochDay()

    val state: StateFlow<DayState?> = combine(
        settings.settings,
        weights.observeAll(),
        meals.observeDay(day),
        activities.observeDay(day),
        feelings?.observeDay(day) ?: kotlinx.coroutines.flow.flowOf(emptyList()),
    ) { s, w, m, a, f ->
        val todays = w.filter { it.epochDay == day }.sortedBy { it.timestamp }
        val kg = w.filter { it.epochDay <= day }.maxWithOrNull(compareBy({ it.epochDay }, { it.timestamp }))?.weightKg
            ?: s.goal.startWeightKg
        DayState(
            date, s, m, a, todays,
            plan = kg?.let { CalorieEngine.dailyPlan(s.profile, s.goal, it, a.sumOf { e -> e.kcal }, date) },
            feelings = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
