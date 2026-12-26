package app.mealtracker.ui.activity

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.activity.ActivityTextParser
import app.mealtracker.activity.Weekdays
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class ActivitiesViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var vm: ActivitiesViewModel
    private val monday = LocalDate.of(2026, 12, 14)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        runBlocking { db.weightDao().insert(WeightEntry(epochDay = monday.toEpochDay(), timestamp = 1, weightKg = 70.0)) }
        val catalog = ActivityCatalog.parse(File("src/main/assets/met_activities.json").readText())
        vm = ActivitiesViewModel(
            catalog, ActivityTextParser(catalog),
            ActivityLogger(db.activityDao(), db.weightDao(), settings), db.activityDao(), today = { monday },
        )
        waitForMain { vm.weightKg != null }
    }

    @After fun tearDown() = db.close()

    @Test fun spokenActivityIsMatchedPreviewedAndLogged() {
        vm.onInput("forty minutes brisk walking")
        assertEquals("17200", vm.selected?.code)
        assertEquals("40", vm.minutes)
        assertEquals(3.8 * 70 * 40 / 60, vm.previewKcal!!, 1e-9)
        vm.add()
        waitForMain { vm.entries.value.size == 1 }
        assertEquals("Walking, brisk (3.5–3.9 mph)", vm.entries.value.single().description)
        assertEquals("", vm.input)
    }

    @Test fun choosingAnAlternativeChangesKcal() {
        vm.onInput("30 min walk")
        val other = vm.matches[1]
        vm.select(other)
        assertEquals((other.met - 1) * 70 * 30 / 60, vm.previewKcal!!, 1e-9)
    }

    @Test fun needsMinutes() {
        vm.onInput("swimming")
        assertFalse(vm.canAdd)
        vm.onMinutes("45")
        assert(vm.canAdd)
    }

    @Test fun savingAutomaticPresetLogsItTodayOnMatchingDay() {
        vm.onInput("cycled to work 25 minutes")
        vm.newPreset()
        vm.editDraft { it.copy(name = "Cycle to work", daysMask = Weekdays.WEEKDAYS, autoLog = true) }
        vm.saveDraft()
        waitForMain { vm.presets.value.size == 1 && vm.entries.value.size == 1 }
        assertEquals(25, vm.presets.value.single().minutes)
        assertEquals(6.8, vm.presets.value.single().met, 1e-9)
        assertEquals("Cycle to work", vm.entries.value.single().description)
    }

    @Test fun activitiesGoToTheNewDayAfterMidnight() {
        val tuesday = monday.plusDays(1)
        vm.onToday(tuesday)
        vm.onInput("40 min brisk walking")
        vm.add()
        waitForMain { vm.entries.value.size == 1 }
        assertEquals(tuesday.toEpochDay(), vm.entries.value.single().epochDay)
    }

    @Test fun anActivityHalfEnteredAtMidnightKeepsItsDay() {
        vm.onInput("40 min brisk walking")
        vm.onToday(monday.plusDays(1))
        assertEquals(monday, vm.day)
    }
}
