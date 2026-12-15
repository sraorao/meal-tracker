package app.mealtracker.ui.home

import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealItem
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealWithItems
import app.mealtracker.history.WeightPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CardFactsTest {
    private val d = LocalDate.of(2026, 12, 14)

    @Test fun weekChangeComparesWithAWeekBefore() {
        val avg = (0..14).map { WeightPoint(d.minusDays(it.toLong()), 86.0 + it * 0.1) }
        assertEquals(-0.7, CardFacts.weekChange(avg)!!, 1e-9)
        // Nearest earlier point when the exact day is missing; nothing if more than 10 days back.
        assertEquals(-0.9, CardFacts.weekChange(listOf(WeightPoint(d, 86.0), WeightPoint(d.minusDays(9), 86.9)))!!, 1e-9)
        assertNull(CardFacts.weekChange(listOf(WeightPoint(d, 86.0), WeightPoint(d.minusDays(12), 87.0))))
        assertNull(CardFacts.weekChange(listOf(WeightPoint(d, 86.0))))
    }

    private fun meal(p: Double?, c: Double?, f: Double?, items: List<MealItem> = emptyList()) = MealWithItems(
        Meal(epochDay = 1, timestamp = 1, name = "x", totalKcal = 300.0, proteinG = p, carbsG = c, fatG = f, source = MealSource.CLAUDE), items,
    )

    @Test fun macrosFromMealsOrTheirItems() {
        val m = CardFacts.macros(listOf(
            meal(20.0, 40.0, 10.0),
            meal(null, null, null, listOf(MealItem(name = "a", kcal = 1.0, proteinG = 5.0, fatG = 2.0), MealItem(name = "b", kcal = 1.0, proteinG = 4.0))),
            meal(null, null, null),
        ))!!
        assertEquals(29.0, m.proteinG, 1e-9); assertEquals(40.0, m.carbsG, 1e-9); assertEquals(12.0, m.fatG, 1e-9)
        assertEquals(2, m.mealsWith); assertEquals(3, m.meals)
        assertEquals(29 * 4 + 40 * 4 + 12 * 9.0, m.totalKcal, 1e-9)
        assertNull(CardFacts.macros(listOf(meal(null, null, null))))
    }

    @Test fun goalDateInWords() {
        assertEquals(LocalDate.of(2027, 3, 8), CardFacts.goalDate(d, 12.0))
        assertEquals("early March 2027", CardFacts.roughly(LocalDate.of(2027, 3, 8), d))
        assertEquals("late December", CardFacts.roughly(LocalDate.of(2026, 12, 28), d))
    }

    @Test fun calorieStatus() {
        assertEquals(CardFacts.Status("On track", false), CardFacts.calorieStatus(1500.0, 1770.0))
        assertEquals(CardFacts.Status("Over by 1,230 kcal", true), CardFacts.calorieStatus(3000.0, 1770.0))
    }
}
