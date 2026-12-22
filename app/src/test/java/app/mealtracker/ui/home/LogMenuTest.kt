package app.mealtracker.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.mealtracker.ui.theme.MealTrackerTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LogMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test fun eachChoiceOpensItsThingAndClosesTheMenu() {
        val picked = mutableListOf<String>()
        compose.setContent {
            MealTrackerTheme {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    if (!open) LogButton { open = true }
                    LogMenu(open, logChoices({ picked += it.name }, { picked += "activity" }, { picked += "weight" }, { picked += "waist" }, { picked += "heart" }, { picked += "feeling" })) { open = false }
                }
            }
        }
        for (tag in listOf("photo", "hand", "weight", "heart", "feeling")) {
            compose.onNodeWithTag("logButton").performClick()
            compose.onNodeWithTag("log_$tag").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("logMenu").assertDoesNotExist()
        }
        assertEquals(listOf("PHOTO", "HAND", "weight", "heart", "feeling"), picked)
    }
}
