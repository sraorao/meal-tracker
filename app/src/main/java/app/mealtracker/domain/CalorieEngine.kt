package app.mealtracker.domain

import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Sex
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Which way the goal currently pushes intake. */
enum class GoalMode { LOSE, MAINTAIN, GAIN }

/** Everything the Today screen needs to show for one day. All energy values in kcal. */
data class DailyPlan(
    /** Basal metabolic rate (energy used at complete rest). */
    val bmr: Double,
    /** BMR × [CalorieEngine.SEDENTARY_FACTOR]: a day with no logged exercise. */
    val baseline: Double,
    /** Net kcal from today's logged activities. */
    val activityKcal: Double,
    /** baseline + activity: today's estimated total requirement. */
    val requirement: Double,
    val mode: GoalMode,
    /** Negative for a deficit (losing), positive for a surplus (gaining), 0 when maintaining. */
    val adjustment: Double,
    /** What to eat today: requirement + adjustment, never below the floor. */
    val intakeTarget: Double,
    /** True when the floor raised the target (the planned deficit was too large). */
    val floorApplied: Boolean,
)

data class WeightProgress(
    /** 0.0 at the start weight, 1.0 at the target. */
    val fraction: Double,
    /** Absolute kg still to go (0 when reached). */
    val remainingKg: Double,
    /** At the planned weekly rate; null when reached or the rate is 0. */
    val weeksToGo: Double?,
    val reached: Boolean,
)

/**
 * Calorie maths. Pure functions, no Android dependencies.
 *
 * - BMR: Mifflin–St Jeor (1990), the equation recommended by most dietetic bodies.
 * - Baseline: BMR × 1.2, the standard "sedentary" multiplier; exercise is then added
 *   explicitly from logged activities instead of being guessed with a bigger multiplier.
 * - Activity: (MET − 1) × kg × hours. MET values include resting energy, which BMR
 *   already counts, so 1 MET is subtracted.
 * - Weight change: 7700 kcal per kg of body weight.
 */
object CalorieEngine {
    const val SEDENTARY_FACTOR = 1.2
    const val KCAL_PER_KG = 7700.0
    /** Within this many kg of the target counts as reached. */
    const val TARGET_TOLERANCE_KG = 0.5

    fun bmr(sex: Sex, weightKg: Double, heightCm: Double, ageYears: Int): Double =
        10 * weightKg + 6.25 * heightCm - 5 * ageYears + if (sex == Sex.MALE) 5.0 else -161.0

    fun activityKcal(met: Double, weightKg: Double, minutes: Double): Double =
        max(0.0, met - 1) * weightKg * minutes / 60.0

    /** kcal per day needed for [kgPerWeek] of change. */
    fun dailyAdjustment(kgPerWeek: Double): Double = kgPerWeek * KCAL_PER_KG / 7

    /**
     * Loss or gain is decided from the start weight, so overshooting a loss target
     * switches to maintenance rather than to gaining.
     */
    fun mode(goal: Goal, currentKg: Double): GoalMode {
        val target = goal.targetWeightKg ?: return GoalMode.MAINTAIN
        val start = goal.startWeightKg ?: currentKg
        return when {
            start > target -> if (currentKg > target + TARGET_TOLERANCE_KG) GoalMode.LOSE else GoalMode.MAINTAIN
            start < target -> if (currentKg < target - TARGET_TOLERANCE_KG) GoalMode.GAIN else GoalMode.MAINTAIN
            else -> GoalMode.MAINTAIN
        }
    }

    /** Returns null until the profile is complete (sex, date of birth, height). */
    fun dailyPlan(
        profile: Profile,
        goal: Goal,
        currentKg: Double,
        activityKcal: Double,
        date: LocalDate,
    ): DailyPlan? {
        val sex = profile.sex ?: return null
        val height = profile.heightCm ?: return null
        val age = profile.ageOn(date) ?: return null

        val bmr = bmr(sex, currentKg, height, age)
        val baseline = bmr * SEDENTARY_FACTOR
        val requirement = baseline + activityKcal
        val mode = mode(goal, currentKg)
        val adjustment = when (mode) {
            GoalMode.LOSE -> -dailyAdjustment(goal.rateKgPerWeek)
            GoalMode.GAIN -> dailyAdjustment(goal.rateKgPerWeek)
            GoalMode.MAINTAIN -> 0.0
        }
        val planned = requirement + adjustment
        val floor = goal.kcalFloor.toDouble()
        return DailyPlan(
            bmr = bmr,
            baseline = baseline,
            activityKcal = activityKcal,
            requirement = requirement,
            mode = mode,
            adjustment = adjustment,
            intakeTarget = max(planned, floor),
            floorApplied = planned < floor,
        )
    }

    /** Returns null without a start and target weight. */
    fun progress(goal: Goal, currentKg: Double): WeightProgress? {
        val start = goal.startWeightKg ?: return null
        val target = goal.targetWeightKg ?: return null
        val total = start - target
        val reached = mode(goal, currentKg) == GoalMode.MAINTAIN
        val fraction = if (abs(total) < 1e-9) 1.0 else ((start - currentKg) / total).coerceIn(0.0, 1.0)
        val remaining = if (reached) 0.0 else abs(currentKg - target)
        return WeightProgress(
            fraction = if (reached) 1.0 else fraction,
            remainingKg = remaining,
            weeksToGo = if (reached || goal.rateKgPerWeek <= 0) null else remaining / goal.rateKgPerWeek,
            reached = reached,
        )
    }

    /** Rounds kcal for display, to the nearest 10. */
    fun display(kcal: Double): Int = (kcal / 10).roundToInt() * 10
}
