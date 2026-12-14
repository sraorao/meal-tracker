package app.mealtracker.activity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ActivityTextParserTest {
    companion object {
        // Unit tests run with the module directory as working directory.
        val catalog = ActivityCatalog.parse(File("src/main/assets/met_activities.json").readText())
        val parser = ActivityTextParser(catalog)
    }

    private fun best(text: String) = parser.parse(text).matches.firstOrNull()?.activity

    @Test fun catalogLoadsWithUniqueCodesAndPlausibleMets() {
        assertTrue(catalog.activities.size >= 150)
        assertEquals(catalog.activities.size, catalog.activities.map { it.code }.toSet().size)
        assertTrue(catalog.activities.all { it.met in 1.5..20.0 })
        assertTrue(catalog.citation.contains("Compendium"))
    }

    @Test fun spokenExampleFromThePlan() {
        val p = parser.parse("forty minutes brisk walking")
        assertEquals(40, p.minutes)
        assertEquals("17200", p.matches.first().activity.code)   // Walking, brisk, 4.8 MET
        assertEquals(4.8, p.matches.first().activity.met, 1e-9)
    }

    @Test fun durations() {
        assertEquals(45, parser.parse("45 min swim").minutes)
        assertEquals(45, parser.parse("45min swim").minutes)
        assertEquals(90, parser.parse("1.5 hours gardening").minutes)
        assertEquals(90, parser.parse("one and a half hours gardening").minutes)
        assertEquals(90, parser.parse("an hour and a half of tennis").minutes)
        assertEquals(60, parser.parse("an hour of yoga").minutes)
        assertEquals(30, parser.parse("half an hour hoovering").minutes)
        assertEquals(15, parser.parse("quarter of an hour skipping").minutes)
        assertEquals(75, parser.parse("1 hour 15 minutes cycling").minutes)
        assertEquals(20, parser.parse("20-minute run").minutes)
        assertNull(parser.parse("went swimming").minutes)
    }

    @Test fun commonDescriptions() {
        assertEquals("12145", best("went for a run")?.code)
        assertEquals("12145", best("ran for 30 minutes")?.code)
        assertEquals("01011", best("cycled to work")?.code)
        assertEquals("01200", best("exercise bike 30 min")?.code)
        assertEquals("18240", best("swimming 45 minutes")?.code)
        assertEquals("05043", best("30 mins hoovering")?.code)
        assertEquals("08095", best("mowing the lawn")?.code)
        assertEquals("02054", best("weights at the gym")?.code)
        assertEquals("15652", best("squash")?.code)
        assertEquals("17165", best("walked the dog for an hour")?.code)
        assertEquals("02105", best("pilates class")?.code)
        assertEquals("17190", best("walking")?.code)
    }

    @Test fun intensityWordsPickTheRightVariant() {
        assertEquals("17220", best("very brisk walk")?.code)
        assertEquals("01017", best("hard bike ride")?.code)
        assertEquals("15605", best("competitive football match")?.code)
        assertEquals("19100", best("vigorous cross country skiing")?.code)
    }

    @Test fun typoTolerance() {
        assertEquals("05030", best("hosework")?.code)   // housework
    }

    @Test fun unknownTextGivesNoMatch() {
        assertTrue(parser.parse("xyzzy 20 minutes").matches.isEmpty())
    }

    @Test fun stemming() {
        assertEquals("walk", ActivityTextParser.stem("walking"))
        assertEquals("swim", ActivityTextParser.stem("swimming"))
        assertEquals(ActivityTextParser.stem("cycle"), ActivityTextParser.stem("cycling"))
        assertEquals("stair", ActivityTextParser.stem("stairs"))
    }

    @Test fun pickerSearch() {
        assertTrue(catalog.search("tennis").all { "tennis" in it.name.lowercase() || "tennis" in it.keywords })
        assertEquals(catalog.activities.size, catalog.search("").size)
    }
}
