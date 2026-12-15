package app.mealtracker.domain

import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.WeightUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/** Conversions between stored metric values and display units. Everything is stored in kg and cm. */
object UnitConversions {
    const val KG_PER_LB = 0.45359237
    const val LB_PER_STONE = 14
    const val CM_PER_INCH = 2.54
    const val INCHES_PER_FOOT = 12

    fun lbToKg(lb: Double) = lb * KG_PER_LB
    fun kgToLb(kg: Double) = kg / KG_PER_LB
    fun stoneToKg(stone: Double, lb: Double) = lbToKg(stone * LB_PER_STONE + lb)

    /** Whole stones and remaining pounds (rounded to 0.1 lb, carrying 14 lb into a stone). */
    fun kgToStoneLb(kg: Double): Pair<Int, Double> {
        val totalLb = (kgToLb(kg) * 10).roundToInt() / 10.0
        val st = floor(totalLb / LB_PER_STONE).toInt()
        return st to ((totalLb - st * LB_PER_STONE) * 10).roundToInt() / 10.0
    }

    fun ftInToCm(ft: Double, inches: Double) = (ft * INCHES_PER_FOOT + inches) * CM_PER_INCH

    /** Whole feet and remaining inches (rounded to 0.5 in). */
    fun cmToFtIn(cm: Double): Pair<Int, Double> {
        val totalIn = (cm / CM_PER_INCH * 2).roundToInt() / 2.0
        val ft = floor(totalIn / INCHES_PER_FOOT).toInt()
        return ft to totalIn - ft * INCHES_PER_FOOT
    }

    fun formatWeight(kg: Double, unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "${num(kg)} kg"
        WeightUnit.LB -> "${num(kgToLb(kg))} lb"
        WeightUnit.STONE -> kgToStoneLb(kg).let { (st, lb) -> "$st st ${num(lb)} lb" }
    }

    fun formatHeight(cm: Double, unit: HeightUnit): String = when (unit) {
        HeightUnit.CM -> "${cm.roundToInt()} cm"
        HeightUnit.FEET_INCHES -> cmToFtIn(cm).let { (ft, inch) -> "$ft ft ${num(inch)} in" }
    }

    /** Waist and other body measurements: cm, or inches alongside feet-and-inches heights. */
    fun formatLength(cm: Double, unit: HeightUnit): String = when (unit) {
        HeightUnit.CM -> "${num(cm)} cm"
        HeightUnit.FEET_INCHES -> "${num(cm / CM_PER_INCH)} in"
    }

    /** One decimal place, without a trailing ".0". */
    fun num(x: Double): String {
        val r = (x * 10).roundToInt() / 10.0
        return if (r == floor(r)) r.toInt().toString() else String.format(Locale.UK, "%.1f", r)
    }
}
