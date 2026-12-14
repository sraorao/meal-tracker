package app.mealtracker.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.Sex
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** Drives the real onboarding screen: fill in, save, check what was stored. */
@RunWith(RobolectricTestRunner::class)
class OnboardingFlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private val today = LocalDate.of(2026, 12, 14)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("settings.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
    }

    @After fun tearDown() = db.close()

    @Test fun completingOnboardingSavesProfileAndFirstWeight() {
        val vm = ProfileViewModel(settings, db.weightDao(), isOnboarding = true, today = { today })
        var done = false
        compose.setContent { ProfileScreen(vm, onDone = { done = true }) }
        waitForMain { vm.form != null }

        // The date picker dialog is platform UI; set the date directly.
        vm.edit { it.copy(birthDate = LocalDate.of(1980, 5, 1)) }
        compose.onNodeWithText("Female").performScrollTo().performClick()
        compose.onNodeWithTag("height").performScrollTo().performTextInput("165")
        compose.onNodeWithTag("currentWeight").performScrollTo().performTextInput("70")
        compose.onNodeWithTag("targetWeight").performScrollTo().performTextInput("64")
        compose.onNodeWithTag("save").performScrollTo().performClick()

        waitForMain { vm.saved }
        compose.waitUntil(5_000) { done }  // onDone runs on the next composition
        val saved = runBlocking { settings.current() }
        assertTrue(saved.onboardingComplete)
        assertEquals(Sex.FEMALE, saved.profile.sex)
        assertEquals(165.0, saved.profile.heightCm!!, 1e-9)
        assertEquals(64.0, saved.goal.targetWeightKg!!, 1e-9)
        assertEquals(70.0, runBlocking { db.weightDao().latest() }!!.weightKg, 1e-9)
    }

    @Test fun savingEmptyFormShowsErrors() {
        val vm = ProfileViewModel(settings, db.weightDao(), isOnboarding = true, today = { today })
        compose.setContent { ProfileScreen(vm, onDone = {}) }
        waitForMain { vm.form != null }
        compose.onNodeWithTag("save").performScrollTo().performClick()
        waitForMain { vm.errors.isNotEmpty() }
        compose.onNodeWithText("Please check the highlighted fields.").performScrollTo().assertIsDisplayed()
        assertTrue(!runBlocking { settings.current() }.onboardingComplete)
    }
}
