package app.mealtracker.history

import app.mealtracker.data.db.DayKcal
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.WaistEntry
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.domain.CalorieEngine
import java.time.LocalDate

/** The period shown on the History screen. */
enum class HistoryRange(val label: String, val days: Int?) {
    MONTH("30 days", 30),
    QUARTER("90 days", 90),
    YEAR("1 year", 365),
    ALL("All", null),
}

data class DaySummary(
    val date: LocalDate,
    /** Null if no meals were logged that day. */
    val eatenKcal: Double?,
    val activityKcal: Double,
    /** The day's weigh-in (the last one, if several). */
    val weightKg: Double?,
    /** The intake target that applied that day, from the weight then and that day's activities. */
    val targetKcal: Double?,
    val waistCm: Double? = null,
    val restingBpm: Int? = null,
    /** Whether you noted how you felt. */
    val feelingNoted: Boolean = false,
) {
    val hasData get() = eatenKcal != null || activityKcal > 0 || weightKg != null || waistCm != null || restingBpm != null || feelingNoted
}

/** A dated value for a chart (waist in cm, heart rate in bpm). */
data class ValuePoint(val date: LocalDate, val value: Double)

/** Trailing 7-day mean of the daily weigh-ins, for a day that has at least one in its window. */
data class WeightPoint(val date: LocalDate, val kg: Double)

/** One calorie bar: a day, or a week (mean per logged day) for longer ranges. */
data class CalorieBar(val start: LocalDate, val end: LocalDate, val eatenKcal: Double?, val targetKcal: Double?, val loggedDays: Int)

data class History(
    val range: HistoryRange,
    val from: LocalDate,
    val to: LocalDate,
    /** Every day from [from] to [to], oldest first. */
    val days: List<DaySummary>,
    val weighIns: List<WeightPoint>,
    val average: List<WeightPoint>,
    val bars: List<CalorieBar>,
    val barDays: Int,
    val targetWeightKg: Double?,
    val waists: List<ValuePoint> = emptyList(),
    /** Half your height: keeping your waist below it is the usual advice (waist-to-height ratio 0.5). */
    val waistGuideCm: Double? = null,
    val heartRates: List<ValuePoint> = emptyList(),
    val heartRateAverage: List<ValuePoint> = emptyList(),
)

/** Choosing one value per day from waist and heart rate records. */
object BodyReadings {
    /** The day's last waist measurement. */
    fun dailyWaist(entries: List<WaistEntry>): Map<Long, Double> =
        entries.sortedWith(compareBy({ it.epochDay }, { it.timestamp })).associate { it.epochDay to it.waistCm }

    /** The day's resting heart rate: your own (the last) if you entered one, else the band's, else the estimate. */
    fun dailyHeartRate(entries: List<RestingHeartRate>): Map<Long, RestingHeartRate> =
        entries.groupBy { it.epochDay }.mapValues { (_, day) ->
            day.sortedWith(compareBy({ rank(it.source) }, { -it.timestamp })).first()
        }

    private fun rank(s: HeartRateSource) = when (s) {
        HeartRateSource.MANUAL -> 0
        HeartRateSource.BAND -> 1
        HeartRateSource.BAND_ESTIMATE -> 2
    }

    /** The most recent day's resting heart rate. */
    fun latestHeartRate(entries: List<RestingHeartRate>): RestingHeartRate? =
        dailyHeartRate(entries).maxByOrNull { it.key }?.value
}

/**
 * Builds the History screen's numbers from stored records. Plain Kotlin, so it is unit-tested.
 * Targets for past days use today's profile and goal with that day's weight and activities.
 */
object HistoryBuilder {
    const val AVERAGE_DAYS = 7

    fun build(
        settings: Settings,
        weights: List<WeightEntry>,
        meals: List<DayKcal>,
        activities: List<DayKcal>,
        range: HistoryRange,
        today: LocalDate,
        waistEntries: List<WaistEntry> = emptyList(),
        heartRateEntries: List<RestingHeartRate> = emptyList(),
        feelingDays: Set<Long> = emptySet(),
    ): History {
        val waist = BodyReadings.dailyWaist(waistEntries)
        val bpm = BodyReadings.dailyHeartRate(heartRateEntries).mapValues { it.value.bpm }
        // Daily weight = the day's last weigh-in.
        val daily: Map<Long, Double> = weights.sortedWith(compareBy({ it.epochDay }, { it.timestamp }))
            .associate { it.epochDay to it.weightKg }
        val eaten = meals.associate { it.day to it.kcal }
        val active = activities.associate { it.day to it.kcal }

        val to = today
        val from = range.days?.let { today.minusDays(it - 1L) } ?: run {
            val first = listOfNotNull(
                daily.keys.minOrNull(), eaten.keys.minOrNull(), active.keys.minOrNull(), waist.keys.minOrNull(), bpm.keys.minOrNull(),
                feelingDays.minOrNull(),
            ).minOrNull()
            val start = listOfNotNull(first?.let(LocalDate::ofEpochDay), settings.goal.startDate).minOrNull()
            minOf(start ?: today, today.minusDays(29))
        }

        val sortedDays = daily.keys.sorted()
        fun weightOn(day: Long): Double? {
            // Latest weigh-in on or before the day.
            var lo = 0; var hi = sortedDays.size - 1; var found: Long? = null
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                if (sortedDays[mid] <= day) { found = sortedDays[mid]; lo = mid + 1 } else hi = mid - 1
            }
            return found?.let { daily[it] }
        }

        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { d ->
            val e = d.toEpochDay()
            val act = active[e] ?: 0.0
            val kg = weightOn(e) ?: settings.goal.startWeightKg
            DaySummary(
                date = d,
                eatenKcal = eaten[e]?.takeIf { it > 0 },
                activityKcal = act,
                weightKg = daily[e],
                targetKcal = kg?.let { CalorieEngine.dailyPlan(settings.profile, settings.goal, it, act, d)?.intakeTarget },
                waistCm = waist[e],
                restingBpm = bpm[e],
                feelingNoted = e in feelingDays,
            )
        }.toList()

        val weighIns = days.mapNotNull { d -> d.weightKg?.let { WeightPoint(d.date, it) } }
        val average = days.mapNotNull { d ->
            val e = d.date.toEpochDay()
            val window = (e - (AVERAGE_DAYS - 1)..e).mapNotNull { daily[it] }
            if (window.isEmpty()) null else WeightPoint(d.date, window.average())
        }

        val barDays = if (days.size <= 31) 1 else 7
        // Buckets end on today, so the latest bar is always complete up to now.
        val bars = days.reversed().chunked(barDays).map { chunk ->
            val logged = chunk.mapNotNull { it.eatenKcal }
            val targets = chunk.mapNotNull { it.targetKcal }
            CalorieBar(
                start = chunk.last().date, end = chunk.first().date,
                eatenKcal = logged.takeIf { it.isNotEmpty() }?.average(),
                targetKcal = targets.takeIf { it.isNotEmpty() }?.average(),
                loggedDays = logged.size,
            )
        }.reversed()

        val heartRates = days.mapNotNull { d -> d.restingBpm?.let { ValuePoint(d.date, it.toDouble()) } }
        val heartRateAverage = days.mapNotNull { d ->
            val e = d.date.toEpochDay()
            val window = (e - (AVERAGE_DAYS - 1)..e).mapNotNull { bpm[it] }
            if (window.isEmpty()) null else ValuePoint(d.date, window.average())
        }

        return History(
            range, from, to, days, weighIns, average, bars, barDays, settings.goal.targetWeightKg,
            waists = days.mapNotNull { d -> d.waistCm?.let { ValuePoint(d.date, it) } },
            waistGuideCm = settings.profile.heightCm?.let { it / 2 },
            heartRates = heartRates,
            heartRateAverage = heartRateAverage,
        )
    }
}
