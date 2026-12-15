package app.mealtracker.domain

import app.mealtracker.data.settings.HeightUnit

/** The result of reading a typed or spoken measurement. */
sealed interface Parsed {
    data class Ok(val value: Double) : Parsed
    data class Error(val message: String) : Parsed
}

/**
 * Understands a typed or spoken waist measurement or resting heart rate, e.g.
 * "92", "92.5 cm", "36 inches", "36\"", "thirty six and a half inches", "58 bpm",
 * "fifty eight beats per minute".
 */
object MeasureParser {
    private const val NUM = "(\\d+(?:\\.\\d+)?)"
    private val INCHES = Regex("$NUM\\s*(?:(?:in|ins|inch|inches)\\b|\"|”|'')")
    private val CM = Regex("$NUM\\s*(?:cm|cms|centimet(?:re|er)s?)\\b")
    private val NUMBER = Regex(NUM)

    const val MIN_WAIST_CM = 40.0
    const val MAX_WAIST_CM = 200.0
    const val MIN_BPM = 25
    const val MAX_BPM = 150

    /** Waist in cm. A number without a unit is read in cm, or inches if heights are in feet and inches. */
    fun waist(input: String, unit: HeightUnit): Parsed {
        val text = NumberWords.toDigits(input.trim())
        if (text.isBlank()) return Parsed.Error("Enter or say a measurement")
        val cm = INCHES.find(text)?.let { it.groupValues[1].toDouble() * UnitConversions.CM_PER_INCH }
            ?: CM.find(text)?.let { it.groupValues[1].toDouble() }
            ?: single(text)?.let { if (unit == HeightUnit.CM) it else it * UnitConversions.CM_PER_INCH }
            ?: return Parsed.Error("Couldn't find one measurement in \"$input\"")
        return if (cm in MIN_WAIST_CM..MAX_WAIST_CM) Parsed.Ok(cm)
        else Parsed.Error("${UnitConversions.num(cm)} cm is outside ${MIN_WAIST_CM.toInt()}–${MAX_WAIST_CM.toInt()} cm; check the unit")
    }

    /** Beats per minute, rounded to a whole number. */
    fun heartRate(input: String): Parsed {
        val text = NumberWords.toDigits(input.trim())
        if (text.isBlank()) return Parsed.Error("Enter or say your resting heart rate")
        val bpm = single(text)?.let { Math.round(it).toInt() }
            ?: return Parsed.Error("Couldn't find one number in \"$input\"")
        return if (bpm in MIN_BPM..MAX_BPM) Parsed.Ok(bpm.toDouble())
        else Parsed.Error("$bpm is outside $MIN_BPM–$MAX_BPM beats a minute")
    }

    /** The only number in [text], or null if there are none or several ("58 or 60"). */
    private fun single(text: String): Double? =
        NUMBER.findAll(text).map { it.value.toDouble() }.toList().singleOrNull()
}
