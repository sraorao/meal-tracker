package app.mealtracker.domain

import app.mealtracker.data.settings.HeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureParserTest {
    private fun cm(text: String, unit: HeightUnit = HeightUnit.CM) =
        (MeasureParser.waist(text, unit) as Parsed.Ok).value

    @Test fun waistInEitherUnit() {
        assertEquals(92.0, cm("92"), 1e-9)
        assertEquals(92.5, cm("92.5 cm"), 1e-9)
        assertEquals(92.5, cm("92,5 centimetres"), 1e-9)
        assertEquals(36 * 2.54, cm("36 inches"), 1e-9)
        assertEquals(36 * 2.54, cm("36\""), 1e-9)
        assertEquals(36.5 * 2.54, cm("thirty six and a half inches"), 1e-9)
        assertEquals(36 * 2.54, cm("36", HeightUnit.FEET_INCHES), 1e-9)
        assertEquals(92.0, cm("ninety two cm", HeightUnit.FEET_INCHES), 1e-9)
        assertEquals(92.0, cm("my waist is 92 cm today"), 1e-9)
    }

    @Test fun waistProblems() {
        assertTrue(MeasureParser.waist("", HeightUnit.CM) is Parsed.Error)
        assertTrue(MeasureParser.waist("about 90 or 92", HeightUnit.CM) is Parsed.Error)
        assertTrue(MeasureParser.waist("36", HeightUnit.CM) is Parsed.Error)    // 36 cm: probably meant inches
        assertTrue(MeasureParser.waist("big", HeightUnit.CM) is Parsed.Error)
    }

    @Test fun heartRate() {
        assertEquals(58.0, (MeasureParser.heartRate("58") as Parsed.Ok).value, 0.0)
        assertEquals(58.0, (MeasureParser.heartRate("fifty eight beats per minute") as Parsed.Ok).value, 0.0)
        assertEquals(62.0, (MeasureParser.heartRate("61.6 bpm") as Parsed.Ok).value, 0.0)
        assertTrue(MeasureParser.heartRate("5") is Parsed.Error)
        assertTrue(MeasureParser.heartRate("58 or 60") is Parsed.Error)
    }
}
