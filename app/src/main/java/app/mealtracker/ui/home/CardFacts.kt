package app.mealtracker.ui.home

import app.mealtracker.data.db.MealWithItems
import app.mealtracker.history.WeightPoint
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

/** The figures the Today cards show beyond the raw records. Plain functions, unit-tested. */
object CardFacts {

    /**
     * Change in the 7-day average weight over the last week: the latest average against the one a
     * week before it (or the nearest earlier one, up to 10 days back). Null without both.
     */
    fun weekChange(average: List<WeightPoint>): Double? {
        val last = average.maxByOrNull { it.date } ?: return null
        val weekAgo = last.date.minusDays(7)
        val before = average.filter { !it.date.isAfter(weekAgo) && !it.date.isBefore(last.date.minusDays(10)) }
            .maxByOrNull { it.date } ?: return null
        return last.kg - before.kg
    }

    /** Protein, carbs and fat eaten, from the meals that have them. */
    data class Macros(val proteinG: Double, val carbsG: Double, val fatG: Double, val mealsWith: Int, val meals: Int) {
        val proteinKcal get() = proteinG * 4
        val carbsKcal get() = carbsG * 4
        val fatKcal get() = fatG * 9
        val totalKcal get() = proteinKcal + carbsKcal + fatKcal
    }

    /** Null when no meal has any of the three (e.g. all entered by hand). */
    fun macros(meals: List<MealWithItems>): Macros? {
        var p = 0.0; var c = 0.0; var f = 0.0; var with = 0
        for (m in meals) {
            val meal = m.meal
            val mp = meal.proteinG ?: m.items.mapNotNull { it.proteinG }.takeIf { it.isNotEmpty() }?.sum()
            val mc = meal.carbsG ?: m.items.mapNotNull { it.carbsG }.takeIf { it.isNotEmpty() }?.sum()
            val mf = meal.fatG ?: m.items.mapNotNull { it.fatG }.takeIf { it.isNotEmpty() }?.sum()
            if (mp == null && mc == null && mf == null) continue
            with++
            p += mp ?: 0.0; c += mc ?: 0.0; f += mf ?: 0.0
        }
        if (with == 0 || p + c + f <= 0.0) return null
        return Macros(p, c, f, with, meals.size)
    }

    /** When the target would be reached at the planned rate. */
    fun goalDate(today: LocalDate, weeksToGo: Double): LocalDate = today.plusDays(ceil(weeksToGo * 7).toLong())

    /** "early March", "mid April 2028" (the year only when it isn't this year's). */
    fun roughly(date: LocalDate, today: LocalDate): String {
        val part = when (date.dayOfMonth) { in 1..10 -> "early"; in 11..20 -> "mid"; else -> "late" }
        val month = date.month.getDisplayName(TextStyle.FULL, Locale.UK)
        return "$part $month" + if (date.year != today.year) " ${date.year}" else ""
    }

    /** The Calories card's chip: on track, or over by how much. */
    data class Status(val text: String, val over: Boolean)

    fun calorieStatus(eatenKcal: Double, targetKcal: Double): Status {
        val over = (eatenKcal - targetKcal).roundToLong()
        return if (over > 0) Status("Over by ${"%,d".format(over)} kcal", true) else Status("On track", false)
    }
}
