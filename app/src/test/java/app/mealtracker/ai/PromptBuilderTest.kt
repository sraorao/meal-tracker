package app.mealtracker.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    @Test fun photoPromptAsksForScaleReadingAndJson() {
        val p = PromptBuilder.build("chicken curry, bowl is 160 g", hasPhoto = true)
        assertTrue(p.startsWith(PromptBuilder.HEADER))
        assertTrue(p.contains("in this photo"))
        assertTrue(p.contains("scale display"))
        assertTrue(p.contains("\"chicken curry, bowl is 160 g\""))
        assertTrue(p.contains("```json"))
        assertTrue(p.contains(PromptBuilder.JSON_EXAMPLE))
    }

    @Test fun textOnlyPromptHasNoPhotoWording() {
        val p = PromptBuilder.build("two slices of toast with butter", hasPhoto = false)
        assertFalse(p.contains("photo"))
        assertFalse(p.contains("scale display"))
        assertTrue(p.contains("toast"))
    }

    @Test fun blankNoteIsLeftOut() {
        val p = PromptBuilder.build("   ", hasPhoto = true)
        assertFalse(p.contains("My description"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun needsPhotoOrDescription() {
        PromptBuilder.build(" ", hasPhoto = false)
    }

    @Test fun recognisesOwnPrompt() {
        assertTrue(PromptBuilder.isOwnPrompt("  " + PromptBuilder.build("soup", hasPhoto = false)))
        assertFalse(PromptBuilder.isOwnPrompt("Here is my estimate: 300 kcal"))
    }
}
