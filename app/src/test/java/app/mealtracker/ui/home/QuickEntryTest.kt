package app.mealtracker.ui.home

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.testutil.waitForMain
import app.mealtracker.ui.common.QuickEntryContent
import app.mealtracker.ui.theme.MealTrackerTheme
import app.mealtracker.ui.weight.WeightViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuickEntryTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun weightInPoundsSavedInKilograms() {
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        val vm = WeightViewModel(settings, db.weightDao())
        var closed = false
        compose.setContent {
            MealTrackerTheme { QuickEntryContent(weightEntry(vm) {}) { closed = true } }
        }
        compose.onNodeWithTag("quickSave").assertIsNotEnabled()
        compose.onNodeWithText("lb").performClick()
        assertEquals(WeightUnit.LB, vm.inputUnit)
        compose.onNodeWithTag("quickInput").performTextInput("190")
        compose.onNodeWithText("86.2").assertExists()  // shown large in the settings' unit (kg)
        compose.onNodeWithText("= 190 lb").assertExists()
        compose.onNodeWithTag("quickSave").assertIsEnabled().performClick()
        assertTrue(closed)
        waitForMain { vm.entries.value.size == 1 }
        assertEquals(86.18, vm.entries.value.single().weightKg, 0.01)
        compose.onNodeWithText("All weigh-ins").assertExists()
    }
}
