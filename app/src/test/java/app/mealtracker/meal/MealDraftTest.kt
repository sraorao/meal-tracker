package app.mealtracker.meal

import app.mealtracker.ai.ParseResult
import app.mealtracker.ai.ReplyParser
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealDraftTest {
    private val base = Meal(epochDay = 1, timestamp = 2, name = "", totalKcal = 0.0, source = MealSource.CLAUDE)

    private fun parsed(json: String) = (ReplyParser.parse(json) as ParseResult.Ok).meal

    @Test fun fromAnswerAndSave() {
        val d = MealDraft.fromParsed(
            parsed(
                """{"meal_name":"Curry and rice","scale_reading_g":412,"items":[
                {"name":"chicken curry","grams":252,"kcal":340,"protein_g":30,"fat_g":19,"confidence":"med"},
                {"name":"rice","grams":150,"kcal":195,"protein_g":4}],"total_kcal":535,"notes":"Bowl subtracted."}""",
            ),
        )
        assertEquals("Curry and rice", d.name)
        assertEquals("252", d.items[0].grams)
        assertEquals("340", d.items[0].kcal)
        assertEquals(535.0, d.totalKcal, 0.0)
        assertNull(d.aiTotalKcal)

        val ok = d.check(base) as MealDraft.Check.Ok
        assertEquals(535.0, ok.meal.totalKcal, 0.0)
        assertEquals(34.0, ok.meal.proteinG!!, 0.0)
        assertEquals(19.0, ok.meal.fatG!!, 0.0)
        assertNull(ok.meal.carbsG)
        assertEquals(412.0, ok.meal.scaleReadingG!!, 0.0)
        assertEquals("Bowl subtracted.", ok.meal.notes)
        assertEquals(listOf("chicken curry", "rice"), ok.items.map { it.name })
    }

    @Test fun changingGramsRescalesKcalAndMacros() {
        val d = MealDraft.fromParsed(parsed("""{"items":[{"name":"pasta","grams":200,"kcal":300,"protein_g":10}]}"""))
        val bigger = d.items[0].withGrams("300")
        assertEquals("450", bigger.kcal)
        assertEquals(15.0, bigger.proteinG!!, 1e-9)
        // Then again from the new weight.
        assertEquals("150", bigger.withGrams("100").kcal)
        // Half-typed numbers leave the kcal alone.
        assertEquals("450", bigger.withGrams("").kcal)
        // Typing kcal by hand stops the rescaling.
        val manual = bigger.withKcal("500").withGrams("50")
        assertEquals("500", manual.kcal)
        assertEquals("50", manual.grams)
    }

    @Test fun totalOnlyAnswerBecomesOneItem() {
        val d = MealDraft.fromParsed((ReplyParser.parse("Total: about 600 kcal") as ParseResult.Ok).meal)
        assertEquals(1, d.items.size)
        assertEquals("Meal", d.items[0].name)
        assertEquals("600", d.items[0].kcal)
    }

    @Test fun mismatchKeepsAiTotalForDisplay() {
        val d = MealDraft.fromParsed(parsed("""{"items":[{"name":"a","kcal":100}],"total_kcal":200}"""))
        assertEquals(200.0, d.aiTotalKcal!!, 0.0)
        assertEquals(100.0, d.totalKcal, 0.0)
    }

    @Test fun noFoodDetected() {
        assertTrue(MealDraft.isNoFood(parsed("""{"meal_name":"Lawn","items":[],"total_kcal":0,"notes":"No food visible"}""")))
        assertFalse(MealDraft.isNoFood(parsed("""{"items":[{"name":"apple","kcal":80}],"total_kcal":0}""")))
    }

    @Test fun validation() {
        val bad = MealDraft(items = listOf(ItemDraft("toast", "", "160"), ItemDraft("butter", "abc", "75"), ItemDraft("jam", "", "")))
        val r = bad.check(base) as MealDraft.Check.Invalid
        assertEquals(setOf(1, 2), r.badItems)

        assertTrue(MealDraft(items = emptyList()).check(base) is MealDraft.Check.Invalid)
        assertTrue(MealDraft(items = listOf(ItemDraft("water", "", "0"))).check(base) is MealDraft.Check.Invalid)

        // Blank names get sensible defaults; comma decimals are accepted.
        val ok = MealDraft(items = listOf(ItemDraft("", "12,5", "90"))).check(base) as MealDraft.Check.Ok
        assertEquals("Item", ok.meal.name)
        assertEquals(12.5, ok.items[0].grams!!, 0.0)
        val one = MealDraft(items = listOf(ItemDraft("Banana", "", "105"))).check(base) as MealDraft.Check.Ok
        assertEquals("Banana", one.meal.name)
    }

    @Test fun gramStepsScaleCaloriesAndSnap() {
        val rice = ItemDraft(name = "Rice", grams = "150", kcal = "195", kcalPerGram = 1.3, gramsBasis = 150.0)
        val more = rice.stepGrams(up = true)
        assertEquals("160", more.grams); assertEquals("208", more.kcal)
        assertEquals("140", rice.stepGrams(up = false).grams)
        assertEquals("100", ItemDraft(grams = "103").stepGrams(up = false).grams)   // snaps to the step
        assertEquals("95", ItemDraft(grams = "100").stepGrams(up = false).grams)
        assertEquals("325", ItemDraft(grams = "300").stepGrams(up = true).grams)
        assertEquals("0", ItemDraft(grams = "3").stepGrams(up = false).grams)
        assertEquals("5", ItemDraft(grams = "").stepGrams(up = true).grams)
    }

    @Test fun confidenceInWords() {
        assertEquals("Sure", ItemDraft(confidence = "high").confidenceWords)
        assertEquals("Fairly sure", ItemDraft(confidence = "med").confidenceWords)
        assertEquals("A guess: check it", ItemDraft(confidence = "LOW").confidenceWords)
        assertEquals(null, ItemDraft().confidenceWords)
    }
}
