package app.mealtracker.domain

import app.mealtracker.data.settings.WeightUnit

/**
 * Understands a typed or spoken weight, e.g. "72.4", "72,4 kg", "seventy two point four kilos",
 * "160 lb", "11 st 6", "eleven stone six pounds", "I weigh 72.4 kilos today".
 * A number without a unit is read in the user's [defaultUnit].
 */
object WeightParser {
    sealed interface Result {
        data class Ok(val kg: Double) : Result
        data class Error(val message: String) : Result
    }

    private const val NUM = "(\\d+(?:\\.\\d+)?)"
    private val STONE = Regex("$NUM\\s*(?:st|sts|stone|stones)\\b(?:\\s*(?:and\\s+)?$NUM\\s*(?:lb|lbs|pound|pounds)?\\b)?")
    private val POUNDS = Regex("$NUM\\s*(?:lb|lbs|pound|pounds)\\b")
    private val KILOS = Regex("$NUM\\s*(?:kg|kgs|kilo|kilos|kilogram|kilograms|kilogrammes?)\\b")
    private val NUMBER = Regex(NUM)

    const val MIN_KG = 30.0
    const val MAX_KG = 300.0

    fun parse(input: String, defaultUnit: WeightUnit): Result {
        val text = NumberWords.toDigits(input.trim())
        if (text.isBlank()) return Result.Error("Enter or say a weight")

        val kg = STONE.find(text)?.let { m ->
            UnitConversions.stoneToKg(m.groupValues[1].toDouble(), m.groupValues[2].toDoubleOrNull() ?: 0.0)
        } ?: POUNDS.find(text)?.let { UnitConversions.lbToKg(it.groupValues[1].toDouble()) }
            ?: KILOS.find(text)?.let { it.groupValues[1].toDouble() }
            ?: bareNumbers(text, defaultUnit)
            ?: return Result.Error("Couldn't find a weight in \"$input\"")

        return if (kg in MIN_KG..MAX_KG) Result.Ok(kg)
        else Result.Error("${UnitConversions.num(kg)} kg is outside $MIN_KG–$MAX_KG kg; check the unit")
    }

    /** "72.4" in the default unit; with stones, "11 6" means 11 st 6 lb. */
    private fun bareNumbers(text: String, unit: WeightUnit): Double? {
        val nums = NUMBER.findAll(text).map { it.value.toDouble() }.toList()
        return when {
            nums.isEmpty() -> null
            unit == WeightUnit.STONE && nums.size >= 2 -> UnitConversions.stoneToKg(nums[0], nums[1])
            nums.size > 1 -> null   // ambiguous: "70 or 71"
            unit == WeightUnit.KG -> nums[0]
            unit == WeightUnit.LB -> UnitConversions.lbToKg(nums[0])
            else -> UnitConversions.stoneToKg(nums[0], 0.0)
        }
    }
}
