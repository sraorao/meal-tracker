package app.mealtracker.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TrendSummaryTest {
    private val d = LocalDate.of(2026, 12, 14)

    private fun history(
        days: List<DaySummary>, weighIns: List<WeightPoint> = emptyList(), average: List<WeightPoint> = emptyList(),
        waists: List<ValuePoint> = emptyList(), rates: List<ValuePoint> = emptyList(),
    ) = History(HistoryRange.MONTH, d.minusDays(29), d, days, weighIns, average, emptyList(), 1, null, waists, null, rates)

    @Test fun figuresForThePeriod() {
        val days = (0..29).map { i ->
            DaySummary(d.minusDays(i.toLong()), eatenKcal = if (i < 3) 1500.0 + i * 100 else null, activityKcal = 0.0, weightKg = null, targetKcal = null)
        }
        val s = TrendSummary.of(history(
            days,
            weighIns = listOf(WeightPoint(d.minusDays(20), 88.0), WeightPoint(d, 86.0)),
            average = listOf(WeightPoint(d.minusDays(14), 87.5), WeightPoint(d, 86.1)),
            waists = listOf(ValuePoint(d.minusDays(28), 97.0), ValuePoint(d, 94.6)),
            rates = listOf(ValuePoint(d, 58.0), ValuePoint(d.minusDays(1), 62.0)),
        ))
        assertEquals(1600.0, s.averageEatenKcal!!, 1e-9)
        assertEquals(3, s.daysLogged); assertEquals(30, s.days)
        assertEquals(-1.4, s.weightChangeKg!!, 1e-9)   // from the 7-day averages
        assertEquals(-2.4, s.waistChangeCm!!, 1e-9)
        assertEquals(60.0, s.averageHeartRate!!, 1e-9)
    }

    @Test fun emptyPeriod() {
        val s = TrendSummary.of(history(emptyList(), weighIns = listOf(WeightPoint(d, 86.0))))
        assertNull(s.averageEatenKcal); assertNull(s.weightChangeKg); assertNull(s.waistChangeCm); assertNull(s.averageHeartRate)
    }
}
