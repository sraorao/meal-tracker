package app.mealtracker.history

import app.mealtracker.data.db.DayKcal
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.Sex
import app.mealtracker.domain.CalorieEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryBuilderTest {
    private val today = LocalDate.of(2026, 12, 14)
    private val t = today.toEpochDay()
    private val profile = Profile(Sex.MALE, LocalDate.of(1985, 3, 2), 180.0)
    private val goal = Goal(startWeightKg = 90.0, startDate = LocalDate.of(2026, 9, 1), targetWeightKg = 80.0, rateKgPerWeek = 0.5)
    private val settings = Settings(profile = profile, goal = goal, onboardingComplete = true)

    private fun w(day: Long, kg: Double, ts: Long = 0) = WeightEntry(epochDay = day, timestamp = ts, weightKg = kg)

    @Test fun monthOfDays() {
        val h = HistoryBuilder.build(
            settings,
            weights = listOf(w(t - 40, 88.0), w(t - 2, 86.0, ts = 1), w(t - 2, 85.8, ts = 2), w(t, 85.6)),
            meals = listOf(DayKcal(t - 1, 1700.0), DayKcal(t, 650.0)),
            activities = listOf(DayKcal(t, 300.0)),
            range = HistoryRange.MONTH, today = today,
        )
        assertEquals(today.minusDays(29), h.from)
        assertEquals(30, h.days.size)
        assertEquals(1, h.barDays)
        assertEquals(30, h.bars.size)

        val last = h.days.last()
        assertEquals(650.0, last.eatenKcal!!, 0.0)
        assertEquals(300.0, last.activityKcal, 0.0)
        assertEquals(85.6, last.weightKg!!, 0.0)
        // Today's target matches the Today screen's calculation.
        assertEquals(CalorieEngine.dailyPlan(profile, goal, 85.6, 300.0, today)!!.intakeTarget, last.targetKcal!!, 1e-9)

        // Two weigh-ins on one day: the later one counts.
        assertEquals(85.8, h.days[h.days.size - 3].weightKg!!, 0.0)
        // A day with no weigh-in uses the latest earlier weight for its target (88 kg, 40 days ago).
        val early = h.days.first()
        assertNull(early.weightKg)
        assertEquals(CalorieEngine.dailyPlan(profile, goal, 88.0, 0.0, early.date)!!.intakeTarget, early.targetKcal!!, 1e-9)
        assertFalse(early.hasData)
        assertTrue(h.days.last().hasData)

        assertEquals(listOf(85.8, 85.6), h.weighIns.map { it.kg })
        // 7-day average: only days with a weigh-in in their window.
        assertEquals(today.minusDays(2), h.average.first().date)
        assertEquals((85.8 + 85.6) / 2, h.average.last().kg, 1e-9)
        assertEquals(80.0, h.targetWeightKg!!, 0.0)
    }

    @Test fun longerRangesUseWeeklyBarsEndingToday() {
        val meals = (0 until 14L).map { DayKcal(t - it, if (it < 7) 2000.0 else 1000.0) } + DayKcal(t - 20, 1500.0)
        val h = HistoryBuilder.build(settings, emptyList(), meals, emptyList(), HistoryRange.QUARTER, today)
        assertEquals(90, h.days.size)
        assertEquals(7, h.barDays)
        assertEquals(13, h.bars.size)  // 12 full weeks + 6 days
        val thisWeek = h.bars.last()
        assertEquals(today, thisWeek.end)
        assertEquals(today.minusDays(6), thisWeek.start)
        assertEquals(2000.0, thisWeek.eatenKcal!!, 0.0)
        assertEquals(1000.0, h.bars[11].eatenKcal!!, 0.0)
        // Only logged days count towards the weekly average.
        assertEquals(1500.0, h.bars[10].eatenKcal!!, 0.0)
        assertEquals(1, h.bars[10].loggedDays)
        assertNull(h.bars[0].eatenKcal)
    }

    @Test fun allStartsAtFirstRecordOrGoalStart() {
        val h = HistoryBuilder.build(settings, listOf(w(t - 200, 91.0)), emptyList(), emptyList(), HistoryRange.ALL, today)
        assertEquals(today.minusDays(200), h.from)
        val g = HistoryBuilder.build(settings, emptyList(), emptyList(), emptyList(), HistoryRange.ALL, today)
        assertEquals(goal.startDate, g.from)
        val none = HistoryBuilder.build(settings.copy(goal = goal.copy(startDate = null)), emptyList(), emptyList(), emptyList(), HistoryRange.ALL, today)
        assertEquals(today.minusDays(29), none.from)  // at least a month
    }

    @Test fun incompleteProfileHasNoTargets() {
        val h = HistoryBuilder.build(Settings(), listOf(w(t, 70.0)), emptyList(), emptyList(), HistoryRange.MONTH, today)
        assertTrue(h.days.all { it.targetKcal == null })
    }
}
