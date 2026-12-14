package app.mealtracker.activity

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class ActivityLoggerTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var logger: ActivityLogger
    private val monday = LocalDate.of(2026, 12, 14)
    private val saturday = LocalDate.of(2026, 12, 19)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        logger = ActivityLogger(db.activityDao(), db.weightDao(), settings)
    }

    @After fun tearDown() = db.close()

    @Test fun kcalUsesLatestWeightThenStartWeight() = runBlocking {
        assertFalse(logger.log("Walk", 4.8, 40, monday))   // no weight known
        settings.update { it.copy(goal = Goal(startWeightKg = 80.0)) }
        assertTrue(logger.log("Walk", 4.8, 60, monday))
        db.weightDao().insert(WeightEntry(epochDay = monday.toEpochDay(), timestamp = 1, weightKg = 70.0))
        assertTrue(logger.log("Walk", 4.8, 60, monday))
        val kcals = db.activityDao().allEntries().map { it.kcal }
        assertEquals(listOf(3.8 * 80, 3.8 * 70), kcals)
    }

    @Test fun manualKcalOverridesCalculation() = runBlocking {
        assertTrue(logger.log("Class", 0.0, 45, monday, kcalOverride = 321.0))
        assertEquals(321.0, db.activityDao().allEntries().single().kcal, 1e-9)
    }

    @Test fun autoLogRunsOnChosenDaysOnlyOnce() = runBlocking {
        db.weightDao().insert(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))
        db.activityDao().insertPreset(ActivityPreset(name = "Cycle to work", met = 6.8, minutes = 25, daysMask = Weekdays.WEEKDAYS, autoLog = true))
        db.activityDao().insertPreset(ActivityPreset(name = "Tap only", met = 3.0, minutes = 10, daysMask = Weekdays.WEEKDAYS, autoLog = false))
        assertEquals(1, logger.autoLog(monday))
        assertEquals(0, logger.autoLog(monday))      // already logged today
        assertEquals(0, logger.autoLog(saturday))    // not a chosen day
        val e = db.activityDao().allEntries().single()
        assertEquals(ActivitySource.PRESET_AUTO, e.source)
        assertEquals(5.8 * 70 * 25 / 60, e.kcal, 1e-9)
    }

    @Test fun weekdayDescriptions() {
        assertEquals("Mon–Fri", Weekdays.describe(Weekdays.WEEKDAYS))
        assertEquals("Every day", Weekdays.describe(Weekdays.EVERY_DAY))
        assertEquals("Mon, Wed", Weekdays.describe(0b101))
        assertTrue(ActivityPreset(name = "x", met = 1.0, minutes = 1, daysMask = 1).runsOn(monday))
    }
}
