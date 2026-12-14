package app.mealtracker.domain

import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions as U
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConversionsTest {
    @Test fun poundsAndKilos() {
        assertEquals(72.574779, U.lbToKg(160.0), 1e-6)
        assertEquals(160.0, U.kgToLb(U.lbToKg(160.0)), 1e-9)
    }

    @Test fun stones() {
        assertEquals(U.lbToKg(160.0), U.stoneToKg(11.0, 6.0), 1e-9)   // 11 st 6 lb = 160 lb
        assertEquals(11 to 6.0, U.kgToStoneLb(U.lbToKg(160.0)))
        assertEquals(12 to 0.0, U.kgToStoneLb(U.lbToKg(167.99)))      // 13.99 lb rounds up into a stone
    }

    @Test fun feetAndInches() {
        assertEquals(175.26, U.ftInToCm(5.0, 9.0), 1e-9)
        assertEquals(5 to 9.0, U.cmToFtIn(175.26))
        assertEquals(6 to 0.0, U.cmToFtIn(182.8))                     // 71.97 in rounds to 72
    }

    @Test fun formatting() {
        assertEquals("72.4 kg", U.formatWeight(72.4, WeightUnit.KG))
        assertEquals("160 lb", U.formatWeight(U.lbToKg(160.0), WeightUnit.LB))
        assertEquals("11 st 6 lb", U.formatWeight(U.lbToKg(160.0), WeightUnit.STONE))
        assertEquals("175 cm", U.formatHeight(175.26, HeightUnit.CM))
        assertEquals("5 ft 9 in", U.formatHeight(175.26, HeightUnit.FEET_INCHES))
        assertEquals("80", U.num(80.04))
    }
}
