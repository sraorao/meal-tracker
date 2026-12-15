package app.mealtracker.history

/** The figures under the Trends chart, for the period shown. */
data class TrendSummary(
    /** Mean kcal eaten on days with meals logged. */
    val averageEatenKcal: Double?,
    val daysLogged: Int,
    val days: Int,
    /** Latest minus earliest: 7-day averages when there are two, else weigh-ins. */
    val weightChangeKg: Double?,
    val waistChangeCm: Double?,
    val averageHeartRate: Double?,
) {
    companion object {
        fun of(h: History): TrendSummary {
            val eaten = h.days.mapNotNull { it.eatenKcal }
            val weights = h.average.takeIf { it.size >= 2 } ?: h.weighIns
            return TrendSummary(
                averageEatenKcal = eaten.takeIf { it.isNotEmpty() }?.average(),
                daysLogged = eaten.size,
                days = h.days.size,
                weightChangeKg = weights.takeIf { it.size >= 2 }?.let { w -> w.maxBy { it.date }.kg - w.minBy { it.date }.kg },
                waistChangeCm = h.waists.takeIf { it.size >= 2 }?.let { w -> w.maxBy { it.date }.value - w.minBy { it.date }.value },
                averageHeartRate = h.heartRates.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
            )
        }
    }
}
