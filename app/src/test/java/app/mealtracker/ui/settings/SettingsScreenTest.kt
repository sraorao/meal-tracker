package app.mealtracker.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.mealtracker.backup.AutoBackupStatus
import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.Sex
import app.mealtracker.ui.theme.MealTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsCurrentSettingsAndOpensEachPlace() {
        val opened = mutableListOf<String>()
        val s = Settings(
            profile = Profile(Sex.FEMALE, LocalDate.of(1980, 5, 1), 165.0),
            goal = Goal(startWeightKg = 70.0, targetWeightKg = 64.0),
            aiApp = AiApp.CHATGPT,
            onboardingComplete = true,
        )
        compose.setContent {
            MealTrackerTheme {
                SettingsScreen(
                    s, AutoBackupStatus(),
                    SettingsActions({ opened += "profile" }, { opened += "band" }, { opened += "backup" }, { opened += "ai" }, { opened += "check" }),
                )
            }
        }
        compose.onNodeWithText("165 cm · target 64 kg · 0.5 kg a week").assertIsDisplayed()
        compose.onNodeWithText("ChatGPT").assertIsDisplayed()
        compose.onNodeWithText("Automatic backup is off").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settingsProfile").performScrollTo().performClick()
        compose.onNodeWithTag("settingsBand").performScrollTo().performClick()
        compose.onNodeWithTag("settingsBackup").performScrollTo().performClick()
        compose.onNodeWithText("AI link test").performScrollTo().performClick()
        assertEquals(listOf("profile", "band", "backup", "ai"), opened)
    }
}
