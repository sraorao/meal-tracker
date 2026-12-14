package app.mealtracker.domain

import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalorieEngineTest {
    private val today = LocalDate.of(2026, 12, 14)
    // 41 years old on `today`.
    private val woman = Profile(Sex.FEMALE, LocalDate.of(1985, 3, 2), 165.0)
    private val man = Profile(Sex.MALE, LocalDate.of(1985, 3, 2), 180.0)

    @Test fun mifflinStJeorMatchesHandCalculation() {
        // 10×70 + 6.25×165 − 5×41 − 161 = 700 + 1031.25 − 205 − 161
        assertEquals(1365.25, CalorieEngine.bmr(Sex.FEMALE, 70.0, 165.0, 41), 1e-9)
        // 10×85 + 6.25×180 − 5×41 + 5 = 850 + 1125 − 205 + 5
        assertEquals(1775.0, CalorieEngine.bmr(Sex.MALE, 85.0, 180.0, 41), 1e-9)
    }

    @Test fun activityIsNetOfResting() {
        // Brisk walk 4.3 MET, 70 kg, 40 min: 3.3 × 70 × 2/3 = 154
        assertEquals(154.0, CalorieEngine.activityKcal(4.3, 70.0, 40.0), 1e-9)
        assertEquals(0.0, CalorieEngine.activityKcal(1.0, 70.0, 60.0), 1e-9)
        assertEquals(0.0, CalorieEngine.activityKcal(0.8, 70.0, 60.0), 1e-9)   // never negative
    }

    @Test fun halfKiloPerWeekIs550KcalPerDay() {
        assertEquals(550.0, CalorieEngine.dailyAdjustment(0.5), 1e-9)
    }

    @Test fun losingPlanSubtractsDeficitAndAddsActivity() {
        val goal = Goal(startWeightKg = 90.0, targetWeightKg = 80.0, rateKgPerWeek = 0.5)
        val p = CalorieEngine.dailyPlan(man, goal, currentKg = 85.0, activityKcal = 300.0, date = today)!!
        assertEquals(1775.0, p.bmr, 1e-9)
        assertEquals(2130.0, p.baseline, 1e-9)
        assertEquals(2430.0, p.requirement, 1e-9)
        assertEquals(GoalMode.LOSE, p.mode)
        assertEquals(1880.0, p.intakeTarget, 1e-9)
        assertFalse(p.floorApplied)
    }

    @Test fun floorStopsTargetGoingTooLow() {
        val goal = Goal(startWeightKg = 60.0, targetWeightKg = 50.0, rateKgPerWeek = 0.75, kcalFloor = 1200)
        val small = Profile(Sex.FEMALE, LocalDate.of(1950, 1, 1), 150.0)
        val p = CalorieEngine.dailyPlan(small, goal, currentKg = 58.0, activityKcal = 0.0, date = today)!!
        // BMR 10×58 + 937.5 − 380 − 161 = 976.5; baseline 1171.8; minus 825 = 346.8 → floor
        assertEquals(1200.0, p.intakeTarget, 1e-9)
        assertTrue(p.floorApplied)
    }

    @Test fun modeDependsOnStartAndTolerance() {
        val loss = Goal(startWeightKg = 90.0, targetWeightKg = 80.0)
        assertEquals(GoalMode.LOSE, CalorieEngine.mode(loss, 80.6))
        assertEquals(GoalMode.MAINTAIN, CalorieEngine.mode(loss, 80.4))
        assertEquals(GoalMode.MAINTAIN, CalorieEngine.mode(loss, 77.0))   // overshoot: maintain, don't gain
        val gain = Goal(startWeightKg = 55.0, targetWeightKg = 60.0)
        assertEquals(GoalMode.GAIN, CalorieEngine.mode(gain, 57.0))
        assertEquals(GoalMode.MAINTAIN, CalorieEngine.mode(gain, 61.0))
        assertEquals(GoalMode.MAINTAIN, CalorieEngine.mode(Goal(), 70.0))  // no target
    }

    @Test fun gainingPlanAddsSurplus() {
        val goal = Goal(startWeightKg = 55.0, targetWeightKg = 60.0, rateKgPerWeek = 0.25)
        val p = CalorieEngine.dailyPlan(woman, goal, currentKg = 56.0, activityKcal = 0.0, date = today)!!
        assertEquals(GoalMode.GAIN, p.mode)
        assertEquals(p.requirement + 275.0, p.intakeTarget, 1e-9)
    }

    @Test fun incompleteProfileGivesNoPlan() {
        assertNull(CalorieEngine.dailyPlan(Profile(), Goal(), 70.0, 0.0, today))
    }

    @Test fun progressFromStartToTarget() {
        val goal = Goal(startWeightKg = 90.0, targetWeightKg = 80.0, rateKgPerWeek = 0.5)
        val p = CalorieEngine.progress(goal, 86.0)!!
        assertEquals(0.4, p.fraction, 1e-9)
        assertEquals(6.0, p.remainingKg, 1e-9)
        assertEquals(12.0, p.weeksToGo!!, 1e-9)
        assertFalse(p.reached)
        assertEquals(0.0, CalorieEngine.progress(goal, 92.0)!!.fraction, 1e-9)  // above start: clamp
        assertTrue(CalorieEngine.progress(goal, 80.2)!!.reached)
        assertEquals(1.0, CalorieEngine.progress(goal, 80.2)!!.fraction, 1e-9)
    }

    @Test fun progressWorksForGain() {
        val p = CalorieEngine.progress(Goal(startWeightKg = 55.0, targetWeightKg = 60.0), 57.0)!!
        assertEquals(0.4, p.fraction, 1e-9)
    }

    @Test fun displayRoundsToTens() {
        assertEquals(1880, CalorieEngine.display(1876.0))
        assertEquals(1370, CalorieEngine.display(1365.25))
    }
}
