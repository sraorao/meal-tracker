package app.mealtracker.ui.activity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.activity.MetActivity
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.health.BandWorkout
import app.mealtracker.health.DayCheck
import app.mealtracker.health.HealthAvailability
import app.mealtracker.health.HealthSource
import app.mealtracker.health.StepSync
import app.mealtracker.health.WorkoutMatcher
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.StepSettings
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** A band workout offered for import, with Meal Tracker's estimate and the band's own. */
data class WorkoutSuggestion(
    val workout: BandWorkout,
    val date: LocalDate,
    val name: String,
    val activity: MetActivity?,
    /** (MET − 1) × weight × hours, like every other activity; null without a match or weight. */
    val ourKcal: Double?,
    /** The band's active calories (energy above resting). */
    val bandKcal: Double?,
    /** Activities logged another way on the same day, which might be the same workout. */
    val sameDay: List<ActivityEntry>,
)

enum class BandStatus { LOADING, UNAVAILABLE, NEEDS_PERMISSION, READY, ERROR }

/**
 * "From your band" on the Activities screen: workouts from Health Connect (e.g. an Honor Band
 * via Gadgetbridge) from the last [DAYS] days that haven't been added or ignored yet.
 */
class BandViewModel(
    private val source: HealthSource,
    private val catalog: ActivityCatalog,
    private val logger: ActivityLogger,
    private val dao: ActivityDao,
    private val stepSync: StepSync? = null,
    private val settings: SettingsRepository? = null,
    private val heartRateSync: app.mealtracker.health.HeartRateSync? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    var status by mutableStateOf(BandStatus.LOADING); private set
    var availability by mutableStateOf(HealthAvailability.AVAILABLE); private set
    var suggestions by mutableStateOf<List<WorkoutSuggestion>>(emptyList()); private set
    var stepsToday by mutableStateOf<Long?>(null); private set
    /** What step counting added for recent days, newest first. */
    var stepDays by mutableStateOf<List<StepSync.DaySteps>>(emptyList()); private set
    var stepSettings by mutableStateOf(StepSettings()); private set
    var error by mutableStateOf<String?>(null); private set
    var check by mutableStateOf<List<DayCheck>?>(null); private set
    var grantedCount by mutableStateOf(0); private set
    /** What the band gave for resting heart rate on recent days, newest first. */
    var restingDays by mutableStateOf<List<app.mealtracker.health.HeartRateSync.DayRate>>(emptyList()); private set

    /** Some permissions (e.g. heart rate, added later) haven't been allowed yet. */
    val missingPermissions: Boolean get() = grantedCount < source.permissions.size

    val permissions: Set<String> get() = source.permissions

    fun refresh() {
        viewModelScope.launch {
            availability = source.availability()
            if (availability != HealthAvailability.AVAILABLE) { status = BandStatus.UNAVAILABLE; return@launch }
            try {
                val granted = source.granted()
                grantedCount = granted.intersect(source.permissions).size
                if (granted.none { it in source.permissions }) { status = BandStatus.NEEDS_PERMISSION; return@launch }

                val day = today()
                val from = day.minusDays(DAYS - 1L).atStartOfDay(zone).toInstant()
                val to = day.plusDays(1).atStartOfDay(zone).toInstant()
                val skip = (dao.importedIds() + dao.dismissedIds()).toSet()
                val weight = logger.currentWeightKg()

                suggestions = source.workouts(from, to)
                    .filter { it.id !in skip && it.minutes > 0 }
                    .sortedByDescending { it.start }
                    .map { w ->
                        val date = w.start.atZone(zone).toLocalDate()
                        val activity = WorkoutMatcher.match(w, catalog)
                        WorkoutSuggestion(
                            workout = w,
                            date = date,
                            name = w.title?.takeIf { it.isNotBlank() } ?: WorkoutMatcher.typeName(w.exerciseType),
                            activity = activity,
                            ourKcal = if (activity != null && weight != null)
                                CalorieEngine.activityKcal(activity.met, weight, w.minutes.toDouble()) else null,
                            bandKcal = w.activeKcal?.takeIf { it > 0 },
                            sameDay = dao.observeDayOnce(date.toEpochDay())
                                .filter { it.source != ActivitySource.HEALTH_CONNECT && it.source != ActivitySource.STEPS },
                        )
                    }
                stepsToday = source.steps(day.atStartOfDay(zone).toInstant(), to)
                settings?.let { stepSettings = it.current().steps }
                stepSync?.let { stepDays = it.sync(day) }
                heartRateSync?.let { restingDays = it.sync(day) }
                error = null
                status = BandStatus.READY
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
                status = BandStatus.ERROR
            }
        }
    }

    /** Adds the workout; with [useBandKcal] the band's calorie figure instead of Meal Tracker's. */
    fun add(s: WorkoutSuggestion, useBandKcal: Boolean = false) {
        viewModelScope.launch {
            val w = s.workout
            val kcal = if (useBandKcal) s.bandKcal else s.ourKcal
            logger.log(
                description = "${s.activity?.name ?: s.name} (band)",
                met = s.activity?.met ?: 0.0,
                minutes = w.minutes,
                date = s.date,
                source = ActivitySource.HEALTH_CONNECT,
                kcalOverride = kcal,
                externalId = w.id,
                timestamp = w.start.toEpochMilli(),
            )
            refresh()
        }
    }

    fun ignore(s: WorkoutSuggestion) {
        viewModelScope.launch {
            dao.dismiss(DismissedWorkout(s.workout.id, System.currentTimeMillis()))
            refresh()
        }
    }

    fun onPermissionsResult() = refresh()

    /** Turns step counting on or off, or changes the daily level; recent days are recounted. */
    fun setSteps(count: Boolean = stepSettings.count, dailyLevel: Int = stepSettings.dailyLevel) {
        val repo = settings ?: return
        viewModelScope.launch {
            stepSettings = repo.update { it.copy(steps = StepSettings(count, dailyLevel.coerceIn(0, 30_000))) }.steps
            refresh()
        }
    }

    /** For the band-data check screen: what Health Connect holds for the last 7 days. */
    fun runCheck() {
        viewModelScope.launch {
            check = null
            check = try {
                source.check((0 until DAYS.toLong()).map { today().minusDays(it) })
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
                emptyList()
            }
        }
    }

    fun checkReport(): String = buildString {
        appendLine("Meal Tracker band data check")
        appendLine("Permissions granted: $grantedCount of ${source.permissions.size}")
        check?.forEach { d ->
            appendLine(
                "${d.date}: steps ${d.steps ?: "–"}, active ${d.activeKcal?.let { "%.0f kcal".format(it) } ?: "–"}, " +
                    "workouts ${d.workouts}, resting HR ${d.restingBpm ?: "–"}, HR readings ${d.heartRateReadings}" + if (d.sources.isEmpty()) "" else " (from ${d.sources.joinToString()})",
            )
        }
    }.trimEnd()

    companion object {
        const val DAYS = 7
    }
}
