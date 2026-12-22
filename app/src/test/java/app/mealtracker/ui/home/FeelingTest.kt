package app.mealtracker.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.FeelingEntry
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.testutil.waitForMain
import app.mealtracker.ui.theme.MealTrackerTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class FeelingTest {
    @get:Rule val tmp = TemporaryFolder()
    @get:Rule val compose = createComposeRule()
    private lateinit var db: MealTrackerDatabase
    /** Made on first use, so tests of the words and the card alone leave nothing loading. */
    private val vm: HomeViewModel by lazy {
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        HomeViewModel(
            settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today,
            feelings = db.feelingDao(), now = { clock },
        ).also { it.state.launchIn(CoroutineScope(Dispatchers.Main)) }
    }
    private val today = LocalDate.of(2026, 12, 14)
    private var clock = 1_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    private fun shown() = vm.state.value?.feelings.orEmpty()

    @Test fun wordsAreAddedAndRemovedWithoutTouchingTheRest() {
        assertEquals("Bloated", FeelingWords.toggle("", "Bloated"))
        assertEquals("Bloated, tired", FeelingWords.toggle("Bloated", "Tired"))
        assertEquals("a bit slow, low", FeelingWords.toggle("a bit slow", "Low"))
        assertEquals("a bit slow", FeelingWords.toggle("a bit slow, low", "Low"))
        assertEquals("sore knee, tired", FeelingWords.toggle("sore knee, bloated, tired", "Bloated"))
        assertEquals("sore knee, tired", FeelingWords.toggle("sore knee, ", "Tired"))
        assertFalse(FeelingWords.has("slow", "Low"))
        assertTrue(FeelingWords.has("calm, LOW", "Low"))
    }

    @Test fun saveEditDeleteAndUndo() {
        vm.saveFeeling()   // both empty: nothing saved
        vm.feelingForm.physical = " Bloated "
        vm.saveFeeling()
        clock = 2_000
        vm.feelingForm.mental = "Calm"
        vm.saveFeeling()
        waitForMain { shown().size == 2 }
        assertEquals(listOf("Bloated" to null, null to "Calm"), shown().map { it.physical to it.mental })
        assertFalse(vm.feelingForm.canSave)
        assertEquals(setOf(today), vm.state.value!!.loggedDays)

        clock = 3_000
        val first = shown().first()
        vm.feelingForm.edit(first)
        vm.feelingForm.mental = "Stressed"
        vm.saveFeeling()
        waitForMain { shown().first().mental == "Stressed" }
        assertEquals(first.copy(mental = "Stressed"), shown().first())   // same entry and time
        assertEquals(2, shown().size)

        val gone = shown().first()
        vm.feelingForm.edit(gone)
        vm.deleteFeeling(gone)
        waitForMain { shown().size == 1 && vm.deleted != null }
        assertNull(vm.feelingForm.editing)
        runBlocking { vm.deleted!!.undo() }
        waitForMain { shown().size == 2 }
        assertEquals(gone, shown().first())
    }

    @Test fun entriesBelongToTheDayShownAndUnsavedTextGoesWithIt() {
        vm.feelingForm.physical = "Bloated"
        vm.selectDay(today)   // the same day keeps the text
        assertEquals("Bloated", vm.feelingForm.physical)
        vm.selectDay(today.minusDays(2))
        assertEquals("", vm.feelingForm.physical)
        vm.feelingForm.mental = "Low"
        vm.saveFeeling()
        waitForMain { shown().size == 1 }
        assertEquals(today.minusDays(2).toEpochDay(), shown().single().epochDay)
        assertEquals(setOf(today.minusDays(2)), vm.state.value!!.loggedDays)
        vm.selectDay(today)
        waitForMain { vm.state.value?.day == today }
        assertTrue(shown().isEmpty())
    }

    @Test fun cardTakesTypedAndTappedWordsAndOffersEditAndDelete() {
        val form = FeelingForm()
        var saved = 0
        val deleted = mutableListOf<Long>()
        val entry = FeelingEntry(id = 7, epochDay = 1, timestamp = 1, physical = "Headache", mental = "Foggy")
        compose.setContent {
            MealTrackerTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FeelingPage(listOf(entry), form, { saved++ }, { deleted += it.id })
                }
            }
        }
        compose.onNodeWithTag("feelingSave").assertIsNotEnabled()
        compose.onNodeWithTag("feelingPhysical").performTextInput("Sore knee")
        compose.onNodeWithTag("wordBloated").performScrollTo().performClick()
        compose.onNodeWithTag("wordBloated").assertIsSelected()
        assertEquals("Sore knee, bloated", form.physical)
        compose.onNodeWithTag("wordBloated").performClick()
        compose.onNodeWithTag("wordBloated").assertIsNotSelected()
        assertEquals("Sore knee", form.physical)
        compose.onNodeWithTag("feelingSave").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, saved)

        compose.onNodeWithTag("feeling7").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Edit").performClick()
        assertEquals("Headache" to "Foggy", form.physical to form.mental)
        compose.onNodeWithText("Save changes").assertExists()
        compose.onNodeWithTag("feeling7").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf(7L), deleted)
    }
}
