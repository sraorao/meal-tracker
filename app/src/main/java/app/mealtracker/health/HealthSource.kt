package app.mealtracker.health

import java.time.Instant
import java.time.LocalDate

/** A workout recorded by a fitness band (or another app) and stored in Health Connect. */
data class BandWorkout(
    /** Health Connect record id: used to offer each workout only once. */
    val id: String,
    val start: Instant,
    val end: Instant,
    /** ExerciseSessionRecord.EXERCISE_TYPE_* */
    val exerciseType: Int,
    val title: String?,
    val distanceM: Double?,
    /** Energy above resting, as the band estimated it. */
    val activeKcal: Double?,
    /** Including resting energy, if the band reported it. */
    val totalKcal: Double?,
    /** Package that wrote it, e.g. nodomain.freeyourgadget.gadgetbridge. */
    val origin: String,
) {
    val minutes: Int get() = ((end.toEpochMilli() - start.toEpochMilli()) / 60_000.0).let { Math.round(it).toInt() }
}

/** One day of the band-data check. */
data class DayCheck(
    val date: LocalDate,
    val steps: Long?,
    val activeKcal: Double?,
    val workouts: Int,
    val sources: Set<String>,
    /** The band's resting heart rate that day, if it records one. */
    val restingBpm: Long? = null,
    /** How many heart rate readings the band stored that day. */
    val heartRateReadings: Int = 0,
)

/** One heart rate value at a moment. */
data class HeartReading(val time: Instant, val bpm: Long)

enum class HealthAvailability { AVAILABLE, NEEDS_INSTALL_OR_UPDATE, UNAVAILABLE }

/** Read-only access to Health Connect; a fake replaces it in tests. */
interface HealthSource {
    fun availability(): HealthAvailability
    /** The permissions requested from Health Connect. */
    val permissions: Set<String>
    suspend fun granted(): Set<String>
    suspend fun workouts(from: Instant, to: Instant): List<BandWorkout>
    suspend fun steps(from: Instant, to: Instant): Long?
    suspend fun check(days: List<LocalDate>): List<DayCheck>
    /** Resting heart rates the band (or another app) stored; empty without permission. */
    suspend fun restingHeartRates(from: Instant, to: Instant): List<HeartReading> = emptyList()
    /** Ordinary heart rate readings; empty without permission. */
    suspend fun heartRateSamples(from: Instant, to: Instant): List<HeartReading> = emptyList()
}
