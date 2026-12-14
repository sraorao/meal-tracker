package app.mealtracker.activity

import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.domain.CalorieEngine
import java.time.LocalDate
import java.time.ZoneId

/** Writes activity entries, working out kcal from the current weight. */
class ActivityLogger(
    private val activities: ActivityDao,
    private val weights: WeightDao,
    private val settings: SettingsRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Latest logged weight, or the goal's start weight before any weigh-in. */
    suspend fun currentWeightKg(): Double? =
        weights.latest()?.weightKg ?: settings.current().goal.startWeightKg

    /**
     * Logs an activity. With [kcalOverride] the given kcal is used as-is (MET is then informational).
     * Returns false when no weight is known and no override was given.
     */
    suspend fun log(
        description: String,
        met: Double,
        minutes: Int,
        date: LocalDate,
        source: ActivitySource = ActivitySource.MANUAL,
        presetId: Long? = null,
        kcalOverride: Double? = null,
        externalId: String? = null,
        timestamp: Long? = null,
    ): Boolean {
        val kcal = kcalOverride ?: currentWeightKg()?.let { CalorieEngine.activityKcal(met, it, minutes.toDouble()) }
            ?: return false
        activities.insertEntry(
            ActivityEntry(
                epochDay = date.toEpochDay(),
                timestamp = timestamp ?: timestampFor(date),
                description = description,
                met = met,
                minutes = minutes,
                kcal = kcal,
                presetId = presetId,
                source = source,
                externalId = externalId,
            )
        )
        return true
    }

    suspend fun logPreset(preset: ActivityPreset, date: LocalDate, source: ActivitySource): Boolean =
        log(preset.name, preset.met, preset.minutes, date, source, preset.id)

    /**
     * Logs a day's automatic default activities that haven't been logged yet.
     * Safe to call repeatedly. Returns how many were added. See [catchUp] for app start.
     */
    suspend fun autoLog(date: LocalDate): Int {
        var added = 0
        for (p in activities.autoPresets()) {
            if (!p.runsOn(date) || activities.presetLoggedOn(p.id, date.toEpochDay())) continue
            if (logPreset(p, date, ActivitySource.PRESET_AUTO)) added++
        }
        return added
    }

    /**
     * Adds automatic default activities for every day since the app last did so (at most
     * [maxDays], including today), once per day. Called when the app opens. Because each day is
     * done only once, an automatic entry you delete (you didn't cycle that day) stays deleted.
     */
    suspend fun catchUp(today: LocalDate, maxDays: Long = 31): Int {
        val checked = settings.current().autoLogCheckedThrough
        if (checked != null && !checked.isBefore(today)) return 0
        val from = maxOf(checked?.plusDays(1) ?: today, today.minusDays(maxDays - 1))
        var added = 0
        var d = from
        while (!d.isAfter(today)) {
            added += autoLog(d)
            d = d.plusDays(1)
        }
        settings.update { it.copy(autoLogCheckedThrough = today) }
        return added
    }

    private fun timestampFor(d: LocalDate): Long =
        if (d == LocalDate.now()) now() else d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

/** ISO weekday bit: Monday = bit 0 … Sunday = bit 6. */
fun ActivityPreset.runsOn(date: LocalDate): Boolean = daysMask and (1 shl (date.dayOfWeek.value - 1)) != 0

object Weekdays {
    val LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")
    val NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    const val WEEKDAYS = 0b0011111
    const val EVERY_DAY = 0b1111111

    fun describe(mask: Int): String = when (mask) {
        0 -> "No days"
        EVERY_DAY -> "Every day"
        WEEKDAYS -> "Mon–Fri"
        0b1100000 -> "Weekends"
        else -> NAMES.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.joinToString(", ")
    }
}
