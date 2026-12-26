package app.mealtracker.ui.meal

import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.ai.AiSharer
import app.mealtracker.ai.ReplyInbox
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** Drives the real add-meal screen. */
@RunWith(RobolectricTestRunner::class)
class AddMealFlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var vm: AddMealViewModel
    private val sharer = AiSharer(ApplicationProvider.getApplicationContext())
    private var done = false

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        vm = AddMealViewModel(SavedStateHandle(), settings, db.mealDao(), tmp.newFolder("photos"), today = { LocalDate.of(2026, 12, 14) })
        compose.setContent { AddMealScreen(vm, sharer, ReplyInbox(), onDone = { done = true }, onBack = {}) }
    }

    @After fun tearDown() = db.close()

    @Test fun typedMealEnteredByHand() {
        // Neither AI app is installed in the test environment.
        compose.onNodeWithText("Claude (not installed)").assertIsDisplayed()
        compose.onNodeWithTag("note").performTextInput("porridge")
        compose.onNodeWithText("Enter calories myself").performScrollTo().performClick()

        compose.onNodeWithTag("kcal0").performScrollTo().performTextInput("310")
        compose.onNodeWithTag("total").assertTextEquals("310", "kcal")
        compose.onNodeWithTag("save").performClick()

        waitForMain { vm.done }
        compose.waitUntil(5_000) { done }
        val saved = runBlocking { db.mealDao().allMeals() }.single()
        assertEquals("porridge", saved.name)
        assertEquals(310.0, saved.totalKcal, 0.0)
    }

    @Test fun pastedAnswerIsReviewedAndGramsRescale() {
        compose.onNodeWithTag("note").performTextInput("pasta")
        vm.onSent()  // as if the AI app had been opened
        compose.onNodeWithTag("pasteBox").performScrollTo()
            .performTextInput("""{"meal_name":"Pasta","items":[{"name":"pasta","grams":200,"kcal":300}],"total_kcal":300}""")
        compose.onNodeWithText("Use pasted answer").performScrollTo().performClick()

        compose.onNodeWithTag("mealName").assertTextEquals("Meal", "Pasta")
        compose.onNodeWithTag("grams0").performScrollTo().performTextClearance()
        compose.onNodeWithTag("grams0").performTextInput("100")
        compose.onNodeWithTag("total").assertTextEquals("150", "kcal")
    }

    @Test fun tappingOutsideTheDescriptionHidesTheKeyboard() {
        compose.onNodeWithTag("note").performClick().performTextInput("porridge")
        compose.onNodeWithTag("note").assertIsFocused()
        compose.onNodeWithText("Estimate with").performClick()  // plain text, not a control
        compose.onNodeWithTag("note").assertIsNotFocused()
        assertEquals("porridge", vm.note)

        // Tapping the box again brings it back, and buttons work on the first tap.
        compose.onNodeWithTag("note").performClick().assertIsFocused()
        compose.onNodeWithText("Enter calories myself").performScrollTo().performClick()
        compose.onNodeWithTag("mealName").assertExists()
    }
}
