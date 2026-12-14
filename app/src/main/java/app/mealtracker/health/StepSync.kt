package app.mealtracker.health

import app.mealtracker.activity.ActivityLogger
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.domain.CalorieEngine
import java.time.LocalDate
import java.time.ZoneId

/**
 * Turns the band's daily step count (from Health Connect) into one activity entry per day:
 * steps above a daily level, counted as walking. The baseline allowance (BMR × 1.2) already
 * covers light everyday moving about, which is what the level stands for.
 *
 * Steps taken during band workouts that were added as activities are left out, so the
 * same walk isn't counted twice. Deleting a day's steps entry stops that day being counted.
 */
class StepSync(
    private val source: HealthSource,
    private val dao: ActivityDao,
    private val logger: ActivityLogger,
    private val settings: SettingsRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    data class DaySteps(val date: LocalDate, val steps: Long, val counted: Long, val kcal: Double)

    /** Updates the last [days] days; returns what was counted per day (newest first). */
    suspend fun sync(today: LocalDate, days: Int = DAYS): List<DaySteps> {
        val s = settings.current().steps
        val range = (0 until days.toLong()).map { today.minusDays(it) }
        if (!canRead()) return emptyList()
        if (!s.count) {
            range.forEach { d -> dao.byExternalId(idFor(d))?.let { dao.deleteEntry(it) } }
            return emptyList()
        }
        val weight = logger.currentWeightKg() ?: return emptyList()
        val dismissed = dao.dismissedIds().toSet()
        return range.mapNotNull { d -> syncDay(d, today, s.dailyLevel, weight, dismissed) }
    }

    private suspend fun canRead(): Boolean =
        source.availability() == HealthAvailability.AVAILABLE &&
            runCatching { source.granted() }.getOrDefault(emptySet()).any { it.contains("READ_STEPS") }

    private suspend fun syncDay(
        d: LocalDate, today: LocalDate, level: Int, weight: Double, dismissed: Set<String>,
    ): DaySteps? {
        val id = idFor(d)
        if (id in dismissed) return null
        val from = d.atStartOfDay(zone).toInstant()
        val to = d.plusDays(1).atStartOfDay(zone).toInstant()
        val total = source.steps(from, to) ?: return null

        // Steps during band workouts already added as activities.
        val inWorkouts = dao.observeDayOnce(d.toEpochDay())
            .filter { it.source == ActivitySource.HEALTH_CONNECT && it.externalId != null && !it.externalId.startsWith(PREFIX) }
            .sumOf { w ->
                val start = java.time.Instant.ofEpochMilli(w.timestamp)
                source.steps(start, start.plusSeconds(w.minutes * 60L)) ?: 0L
            }
        val counted = (total - inWorkouts - level).coerceAtLeast(0)
        val minutes = counted / STEPS_PER_MINUTE
        val kcal = CalorieEngine.activityKcal(WALKING_MET, weight, minutes)
        val existing = dao.byExternalId(id)

        if (counted == 0L) {
            existing?.let { dao.deleteEntry(it) }
        } else {
            val entry = ActivityEntry(
                id = existing?.id ?: 0,
                epochDay = d.toEpochDay(),
                timestamp = if (d == today) now() else d.atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
                description = "Steps: %,d (%,d above %,d)".format(total, counted, level) +
                    if (inWorkouts > 0) ", not counting %,d in workouts".format(inWorkouts) else "",
                met = WALKING_MET,
                minutes = Math.round(minutes).toInt(),
                kcal = kcal,
                source = ActivitySource.STEPS,
                externalId = id,
            )
            if (existing == null) dao.insertEntry(entry) else if (existing != entry) dao.updateEntry(entry)
        }
        return DaySteps(d, total, counted, kcal)
    }

    companion object {
        const val DAYS = 7
        const val PREFIX = "steps:"
        /** Walking for pleasure (Compendium 17160) at about 100 steps a minute. */
        const val WALKING_MET = 3.5
        const val STEPS_PER_MINUTE = 100.0
        fun idFor(d: LocalDate) = "$PREFIX$d"
    }
}
