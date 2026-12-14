package app.mealtracker.domain

import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.data.settings.WeightUnit.KG
import app.mealtracker.data.settings.WeightUnit.LB
import app.mealtracker.data.settings.WeightUnit.STONE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightParserTest {
    private fun kg(text: String, unit: WeightUnit = KG): Double {
        val r = WeightParser.parse(text, unit)
        assertTrue("\"$text\" gave $r", r is WeightParser.Result.Ok)
        return (r as WeightParser.Result.Ok).kg
    }

    private fun lb(x: Double) = UnitConversions.lbToKg(x)

    @Test fun plainNumbersUseDefaultUnit() {
        assertEquals(72.4, kg("72.4"), 1e-9)
        assertEquals(72.4, kg("72,4"), 1e-9)
        assertEquals(lb(160.0), kg("160", LB), 1e-9)
        assertEquals(lb(154.0), kg("11", STONE), 1e-9)
        assertEquals(lb(160.0), kg("11 6", STONE), 1e-9)
    }

    @Test fun explicitUnitsWinOverDefault() {
        assertEquals(72.4, kg("72.4 kg", LB), 1e-9)
        assertEquals(72.4, kg("72.4kg", STONE), 1e-9)
        assertEquals(lb(160.0), kg("160 lbs", KG), 1e-9)
        assertEquals(lb(160.0), kg("11st 6lb", KG), 1e-9)
        assertEquals(lb(160.0), kg("11 stone 6 pounds", KG), 1e-9)
        assertEquals(lb(160.0), kg("11 stone and 6 pounds", KG), 1e-9)
        assertEquals(lb(154.0), kg("11 stone", KG), 1e-9)
    }

    @Test fun spokenNumbers() {
        assertEquals(72.4, kg("seventy two point four kilos"), 1e-9)
        assertEquals(72.4, kg("Seventy-two point four"), 1e-9)
        assertEquals(lb(160.0), kg("eleven stone six"), 1e-9)
        assertEquals(lb(160.0), kg("one hundred and sixty pounds"), 1e-9)
        assertEquals(lb(165.5), kg("a hundred and sixty five and a half pounds"), 1e-9)
        assertEquals(80.25, kg("eighty point two five kilograms"), 1e-9)
    }

    @Test fun numberInsideSentence() {
        assertEquals(72.4, kg("I weigh 72.4 kilos today"), 1e-9)
        assertEquals(72.4, kg("my weight is seventy two point four"), 1e-9)
    }

    @Test fun rejectsNonsenseAndImplausibleValues() {
        assertTrue(WeightParser.parse("", KG) is WeightParser.Result.Error)
        assertTrue(WeightParser.parse("heavy", KG) is WeightParser.Result.Error)
        assertTrue(WeightParser.parse("7.24", KG) is WeightParser.Result.Error)       // slip of the decimal
        assertTrue(WeightParser.parse("724", KG) is WeightParser.Result.Error)
        assertTrue(WeightParser.parse("70 or 71", KG) is WeightParser.Result.Error)   // ambiguous
    }

    @Test fun numberWordsLeaveOtherTextAlone() {
        assertEquals("i ate 2 eggs", NumberWords.toDigits("I ate two eggs"))
        assertEquals("130 g", NumberWords.toDigits("one hundred and thirty g"))
        assertEquals("rice and 2 eggs", NumberWords.toDigits("rice and two eggs"))
    }
}
