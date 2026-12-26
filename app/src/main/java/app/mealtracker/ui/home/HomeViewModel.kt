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
import app.mealtracker.data.db.FeelingDao
import app.mealtracker.data.db.FeelingEntry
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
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
    /** The day shown. */
    val day: LocalDate = LocalDate.now(),
    /** Recent days with something logged, for the dots on the week strip. */
    val loggedDays: Set<LocalDate> = emptySet(),
    /** How you felt that day, earliest first. */
    val feelings: List<FeelingEntry> = emptyList(),
)

/** The seven days shown above the cards. */
object WeekStrip {
    /** The strip's last day: today while the day shown is in the last week, else a few days after it. */
    fun end(day: LocalDate, today: LocalDate): LocalDate =
        if (!day.isBefore(today.minusDays(6))) today else day.plusDays(3)

    fun days(day: LocalDate, today: LocalDate): List<LocalDate> = end(day, today).let { e -> (6 downTo 0).map { e.minusDays(it.toLong()) } }
}

class HomeViewModel(
    private val settings: SettingsRepository,
    private val weights: WeightDao,
    private val meals: MealDao,
    private val activities: ActivityDao,
    private val logger: ActivityLogger? = null,
    today: LocalDate = LocalDate.now(),
    /** Reads recent days' steps and heart rate from the band (Health Connect). */
    private val bandSync: (suspend (LocalDate) -> Unit)? = null,
    private val body: BodyDao? = null,
    /** Where meal photos are kept (a deleted meal's photo goes once Undo has passed). */
    private val photoDir: java.io.File? = null,
    private val feelings: FeelingDao? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** What was just deleted from a card, while Undo is offered. */
    var deleted by androidx.compose.runtime.mutableStateOf<app.mealtracker.data.Deleted?>(null)

    fun deleteMeal(m: MealWithItems) = viewModelScope.launch {
        deleted = meals.deleteUndoably(m, photoDir ?: java.io.File(""))
    }

    fun deleteActivity(e: ActivityEntry) = viewModelScope.launch {
        deleted = activities.deleteUndoably(e)
    }

    /** The Feeling card's boxes. Kept here so swiping between cards doesn't lose what's typed. */
    val feelingForm = FeelingForm()

    /** Saves the boxes for the day shown: a new entry, or the one being edited (which keeps its time). */
    fun saveFeeling() {
        val dao = feelings ?: return
        if (!feelingForm.canSave) return
        val d = selected.value
        val old = feelingForm.editing
        // Now for today; midday for past days, as for meals and readings.
        val time = if (d == realToday.value) now() else d.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val e = (old ?: FeelingEntry(epochDay = d.toEpochDay(), timestamp = time)).copy(
            physical = feelingForm.physical.trim().ifEmpty { null },
            mental = feelingForm.mental.trim().ifEmpty { null },
        )
        feelingForm.clear()
        viewModelScope.launch { if (old == null) dao.insert(e) else dao.update(e) }
    }

    fun deleteFeeling(e: FeelingEntry) {
        val dao = feelings ?: return
        if (feelingForm.editing?.id == e.id) feelingForm.clear()
        viewModelScope.launch { deleted = dao.deleteUndoably(e) }
    }

    init { catchUp(today) }

    /** Automatic default activities for [today] and any days since the app was last opened, then the band. */
    private fun catchUp(today: LocalDate) = viewModelScope.launch {
        logger?.catchUp(today)
        bandSync?.let { sync -> runCatching { sync(today) } }
    }

    private data class Month(
        val weights: List<WeightEntry>, val meals: List<DayKcal>, val activities: List<DayKcal>,
        val waists: List<WaistEntry>, val heartRates: List<RestingHeartRate>,
    )

    private val realToday = MutableStateFlow(today)
    private val selected = MutableStateFlow(today)

    /** The day the cards show: today unless another was picked from the week strip or calendar. */
    val day: StateFlow<LocalDate> = selected

    /**
     * The date may have changed while the app stayed open (e.g. overnight in the background).
     * The cards move on to the new day if they showed the old one, unless a feeling is still being
     * written, which belongs to the day it was started on. A past day picked on purpose stays.
     */
    fun onToday(today: LocalDate) {
        val old = realToday.value
        if (today == old) return
        realToday.value = today
        val writing = feelingForm.canSave || feelingForm.editing != null
        if (selected.value.isAfter(today) || (selected.value == old && !writing)) selectDay(today)
        catchUp(today)
    }

    fun selectDay(d: LocalDate) {
        val today = realToday.value
        val next = if (d.isAfter(today)) today else d
        if (next != selected.value) feelingForm.clear()  // it was about the other day
        selected.value = next
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeState?> = combine(selected, realToday, ::Pair)
        .flatMapLatest { (d, today) -> stateFor(d, today) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Everything the cards show for day [d], as it stood that day (weight, waist and heart rate as of then). */
    private fun stateFor(d: LocalDate, today: LocalDate): Flow<HomeState> {
        val end = WeekStrip.end(d, today).toEpochDay()
        val month = combine(
            weights.observeAll(),
            meals.observeDailyKcal(end - 40, end),
            activities.observeDailyKcal(end - 40, end),
            body?.observeWaists() ?: flowOf(emptyList()),
            body?.observeHeartRates() ?: flowOf(emptyList()),
        ) { w, m, a, waists, rates -> Month(w, m, a, waists, rates) }
        val dayNo = d.toEpochDay()
        val felt = combine(
            feelings?.observeDay(dayNo) ?: flowOf(emptyList()), feelings?.observeDays() ?: flowOf(emptyList()),
        ) { entries, days -> entries to days }
        return combine(
            settings.settings, meals.observeDay(dayNo), activities.observeDay(dayNo), month, felt,
        ) { s, dayMeals, dayActs, month, (dayFeelings, feelingDays) ->
            val activity = dayActs.sumOf { it.kcal }
            val latest = month.weights.filter { it.epochDay <= dayNo }.maxWithOrNull(compareBy({ it.epochDay }, { it.timestamp }))
            val current = latest?.weightKg ?: s.goal.startWeightKg
            val waists = month.waists.filter { it.epochDay <= dayNo }
            HomeState(
                settings = s,
                latestWeight = latest,
                meals = dayMeals,
                eatenKcal = dayMeals.sumOf { it.meal.totalKcal },
                activities = dayActs,
                plan = current?.let { CalorieEngine.dailyPlan(s.profile, s.goal, it, activity, d) },
                progress = current?.let { CalorieEngine.progress(s.goal, it) },
                history = HistoryBuilder.build(
                    s, month.weights, month.meals, month.activities, HistoryRange.MONTH, d, month.waists, month.heartRates,
                ),
                latestWaist = waists.firstOrNull(),
                firstWaist = waists.lastOrNull(),
                restingHeartRate = BodyReadings.latestHeartRate(month.heartRates.filter { it.epochDay <= dayNo }),
                day = d,
                loggedDays = (month.meals.filter { it.kcal > 0 }.map { it.day } + month.activities.map { it.day } +
                    month.weights.map { it.epochDay } + feelingDays).mapTo(HashSet()) { LocalDate.ofEpochDay(it) },
                feelings = dayFeelings,
            )
        }
    }
}
