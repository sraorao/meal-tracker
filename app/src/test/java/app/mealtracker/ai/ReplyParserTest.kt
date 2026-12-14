package app.mealtracker.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyParserTest {

    private fun ok(reply: String): ParsedMeal {
        val r = ReplyParser.parse(reply)
        assertTrue("expected Ok, got $r", r is ParseResult.Ok)
        return (r as ParseResult.Ok).meal
    }

    @Test fun claudeStyleReplyWithFencedJson() {
        val reply = """
            Here's my estimate. The scale shows **412 g**, and you mentioned the bowl weighs 160 g, so the food is about 252 g.

            | Food | Weight | kcal |
            |---|---|---|
            | Chicken curry | 252 g | 340 |

            ```json
            {
              "meal_name": "Chicken curry",
              "scale_reading_g": 412,
              "items": [
                {"name": "chicken curry", "grams": 252, "kcal": 340, "protein_g": 30, "carbs_g": 12, "fat_g": 19, "confidence": "med"}
              ],
              "total_kcal": 340,
              "notes": "Bowl weight subtracted."
            }
            ```
        """.trimIndent()
        val m = ok(reply)
        assertTrue(m.fromJson)
        assertEquals("Chicken curry", m.mealName)
        assertEquals(412.0, m.scaleReadingG!!, 0.0)
        assertEquals(1, m.items.size)
        assertEquals(252.0, m.items[0].grams!!, 0.0)
        assertEquals(340.0, m.totalKcal, 0.0)
        assertEquals("med", m.items[0].confidence)
        assertFalse(m.totalMismatch)
    }

    @Test fun chatGptStyleCopyWithSmartQuotesTrailingCommaAndUnits() {
        // Copying from some chat apps turns quotes curly; models sometimes add units or trailing commas.
        val reply = """
            Estimated total: about 650 kcal.

            {“meal_name”: “Toast and eggs”, “scale_reading_g”: null,
             “items”: [
               {“name”: “toast”, “grams”: “60 g”, “kcal”: “160 kcal”, “confidence”: “high”},
               {“name”: “fried eggs”, “grams”: 100, “kcal”: 190,},
               {“name”: “butter”, “grams”: 10, “kcal”: 75}
             ],
             “total_kcal”: 425,
             “notes”: null}
        """.trimIndent()
        val m = ok(reply)
        assertTrue(m.fromJson)
        assertNull(m.scaleReadingG)
        assertEquals(3, m.items.size)
        assertEquals(60.0, m.items[0].grams!!, 0.0)
        assertEquals(160.0, m.items[0].kcal!!, 0.0)
        assertEquals(425.0, m.totalKcal, 0.0)
        assertNull(m.notes)
    }

    @Test fun missingTotalUsesSumOfItems() {
        val m = ok("""{"items":[{"name":"apple","kcal":80},{"name":"yoghurt","kcal":"120"}]}""")
        assertEquals(200.0, m.totalKcal, 0.0)
        assertEquals("apple", m.items[0].name)
    }

    @Test fun mismatchBetweenTotalAndItemsIsFlagged() {
        val m = ok("""{"items":[{"name":"a","kcal":100},{"name":"b","kcal":100}],"total_kcal":300}""")
        assertEquals(300.0, m.totalKcal, 0.0)
        assertTrue(m.totalMismatch)
    }

    @Test fun skipsUnrelatedBracesAndPromptExample() {
        val reply = PromptBuilder.build("porridge", hasPhoto = false) +
            "\n\nSure! {not json} Here you go:\n```json\n{\"meal_name\":\"Porridge\",\"items\":[],\"total_kcal\":310}\n```"
        val m = ok(reply)
        assertEquals("Porridge", m.mealName)
        assertEquals(310.0, m.totalKcal, 0.0)
    }

    @Test fun ownPromptAloneIsRecognised() {
        val r = ReplyParser.parse(PromptBuilder.build(null, hasPhoto = true))
        assertTrue(r is ParseResult.Failed)
        assertTrue((r as ParseResult.Failed).reason.contains("prompt"))
    }

    @Test fun fallsBackToTotalLine() {
        val m = ok("I can't be precise, but the total comes to roughly 550–650 kcal for the whole plate.")
        assertFalse(m.fromJson)
        assertEquals(600.0, m.totalKcal, 0.0)
        assertTrue(m.items.isEmpty())
    }

    @Test fun fallbackUsesLastTotalAndThousandsSeparator() {
        val m = ok("Starter total: 300 kcal\nMain: 900 kcal\nTotal: 1,200 calories")
        assertEquals(1200.0, m.totalKcal, 0.0)
    }

    @Test fun nothingUsable() {
        assertTrue(ReplyParser.parse("") is ParseResult.Failed)
        assertTrue(ReplyParser.parse("Looks delicious! Enjoy your meal.") is ParseResult.Failed)
        assertTrue(ReplyParser.parse("""{"meal_name":"soup"}""") is ParseResult.Failed)
    }

    @Test fun numbersInText() {
        assertEquals(450.0, ReplyParser.numberIn("~450 kcal")!!, 0.0)
        assertEquals(12.5, ReplyParser.numberIn("12,5")!!, 0.0)
        assertEquals(1200.0, ReplyParser.numberIn("1,200")!!, 0.0)
        assertEquals(450.0, ReplyParser.numberIn("400-500")!!, 0.0)
        assertNull(ReplyParser.numberIn("none"))
    }

    // A reply cut off part-way, as reported on the phone: only the first item was being used.
    private val cutOff = """{"meal_name": "Oats in milk", "scale_reading_g": 253, "items": [{"name": "rolled oats", "grams": 43, "kcal": 161, "protein_g": 4.7, "carbs_g": 25.8, "fat_g": 3.4, "confidence": "high"}, {"name": "semi-skimmed milk", "grams": 210, "kcal": 97, "protein_g": 7.6, "carbs_g": 10.1, "fat_g": 3.6, "confidence": "med"}], "total_kcal": 258, "notes": "Scale appears tar"""

    @Test fun cutOffReplyKeepsEveryItem() {
        val m = ok("Here's my estimate:\n\n```json\n$cutOff")
        assertEquals(listOf("rolled oats", "semi-skimmed milk"), m.items.map { it.name })
        assertEquals(258.0, m.totalKcal, 0.0)
        assertEquals(253.0, m.scaleReadingG!!, 0.0)
        assertEquals("Scale appears tar", m.notes)
        assertTrue(m.truncated)
    }

    @Test fun cutOffInsideAKeyOrAnItem() {
        val inKey = ok(cutOff.substringBefore(", \"notes\"") + ", \"no")
        assertEquals(2, inKey.items.size)
        assertEquals(258.0, inKey.totalKcal, 0.0)

        val inItem = ok(cutOff.substringBefore("\"grams\": 210") + "\"gra")
        assertEquals(listOf("rolled oats", "semi-skimmed milk"), inItem.items.map { it.name })
        assertTrue(inItem.truncated)
    }

    @Test fun completeReplyIsNotMarkedCutOff() {
        val m = ok("$cutOff\"}")
        assertFalse(m.truncated)
        assertEquals(2, m.items.size)
    }
}
