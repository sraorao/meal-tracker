package app.mealtracker.health

import app.mealtracker.data.db.BodyDao
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.RestingHeartRate
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps one resting heart rate per day from the band (via Health Connect), for recent days.
 * Uses the band's own resting heart rate when it records one; otherwise works it out from the
 * day's heart rate readings ([RestingEstimate]). Deleting a day's band reading stops that day
 * being added again; your own readings are never touched.
 */
class HeartRateSync(
    private val source: HealthSource,
    private val dao: BodyDao,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    data class DayRate(val date: LocalDate, val bpm: Int, val estimated: Boolean)

    /** Updates the last [days] days; returns what the band gave per day (newest first). */
    suspend fun sync(today: LocalDate, days: Int = DAYS): List<DayRate> {
        if (!canRead()) return emptyList()
        val dismissed = dao.dismissedIds().toSet()
        return (0 until days.toLong()).map { today.minusDays(it) }.mapNotNull { d ->
            val id = idFor(d)
            if (id in dismissed) return@mapNotNull null
            val from = d.atStartOfDay(zone).toInstant()
            val to = d.plusDays(1).atStartOfDay(zone).toInstant()
            val band = source.restingHeartRates(from, to).maxByOrNull { it.time }
            val rate = band?.let { DayRate(d, it.bpm.toInt(), estimated = false) }
                ?: RestingEstimate.fromSamples(source.heartRateSamples(from, to))?.let { DayRate(d, it, estimated = true) }
                ?: return@mapNotNull null
            val existing = dao.heartRateByExternalId(id)
            val entry = RestingHeartRate(
                id = existing?.id ?: 0,
                epochDay = d.toEpochDay(),
                timestamp = band?.time?.toEpochMilli()
                    ?: if (d == today) now() else d.atTime(23, 59).atZone(zone).toInstant().toEpochMilli(),
                bpm = rate.bpm,
                source = if (rate.estimated) HeartRateSource.BAND_ESTIMATE else HeartRateSource.BAND,
                externalId = id,
            )
            if (existing == null) dao.insertHeartRate(entry) else if (existing != entry) dao.updateHeartRate(entry)
            rate
        }
    }

    private suspend fun canRead(): Boolean =
        source.availability() == HealthAvailability.AVAILABLE &&
            runCatching { source.granted() }.getOrDefault(emptySet()).any { it.contains("HEART_RATE") }

    companion object {
        const val DAYS = 7
        const val PREFIX = "rhr:"
        fun idFor(d: LocalDate) = "$PREFIX$d"
    }
}

/**
 * Resting heart rate from a day of ordinary heart rate readings: the lowest average over any
 * 30 minutes. This is a common way of estimating it; it usually falls while you're asleep or
 * sitting still. Needs a reasonable number of readings, or there's no estimate.
 */
object RestingEstimate {
    val WINDOW: Duration = Duration.ofMinutes(30)
    const val MIN_READINGS = 12
    const val MIN_IN_WINDOW = 3

    fun fromSamples(samples: List<HeartReading>): Int? {
        val sorted = samples.filter { it.bpm in 25..220 }.sortedBy { it.time }
        if (sorted.size < MIN_READINGS) return null
        var best: Double? = null
        var end = 0
        var sum = 0L
        for (start in sorted.indices) {
            val limit = sorted[start].time.plus(WINDOW)
            while (end < sorted.size && sorted[end].time.isBefore(limit)) { sum += sorted[end].bpm; end++ }
            val count = end - start
            if (count >= MIN_IN_WINDOW) {
                val mean = sum.toDouble() / count
                if (best == null || mean < best) best = mean
            }
            sum -= sorted[start].bpm
        }
        return best?.let { Math.round(it).toInt() }
    }
}
