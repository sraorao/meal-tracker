package app.mealtracker.ui.history

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.Sex
import app.mealtracker.history.HistoryRange
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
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

@RunWith(RobolectricTestRunner::class)
class HistoryViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private val today = LocalDate.of(2026, 12, 14)
    private val t = today.toEpochDay()

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        settings.update {
            it.copy(
                profile = Profile(Sex.MALE, LocalDate.of(1985, 3, 2), 180.0),
                goal = Goal(startWeightKg = 90.0, targetWeightKg = 80.0),
                onboardingComplete = true,
            )
        }
        db.weightDao().insert(WeightEntry(epochDay = t - 1, timestamp = 1, weightKg = 86.0))
        db.mealDao().insertWithItems(Meal(epochDay = t - 1, timestamp = 1, name = "A", totalKcal = 600.0, source = MealSource.MANUAL), emptyList())
        db.mealDao().insertWithItems(Meal(epochDay = t - 1, timestamp = 2, name = "B", totalKcal = 900.0, source = MealSource.MANUAL), emptyList())
        db.mealDao().insertWithItems(Meal(epochDay = t - 100, timestamp = 1, name = "Old", totalKcal = 2000.0, source = MealSource.MANUAL), emptyList())
        db.activityDao().insertEntry(ActivityEntry(epochDay = t - 1, timestamp = 1, description = "Walk", met = 4.0, minutes = 30, kcal = 150.0))
        db.activityDao().insertEntry(ActivityEntry(epochDay = t - 1, timestamp = 2, description = "Cycle", met = 6.8, minutes = 20, kcal = 100.0))
        Unit
    }

    @After fun tearDown() = db.close()

    @Test fun combinesRecordsAndSwitchesRange() {
        val vm = HistoryViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today)
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value != null }
        val yesterday = vm.state.value!!.history.days.single { it.date == today.minusDays(1) }
        assertEquals(1500.0, yesterday.eatenKcal!!, 0.0)
        assertEquals(250.0, yesterday.activityKcal, 0.0)
        assertEquals(86.0, yesterday.weightKg!!, 0.0)
        assertEquals(30, vm.state.value!!.history.days.size)

        vm.range.value = HistoryRange.ALL
        waitForMain { vm.state.value?.history?.range == HistoryRange.ALL }
        assertEquals(today.minusDays(100), vm.state.value!!.history.from)
    }

    @Test fun aDayWithOnlyAFeelingIsListedAndShowsIt() {
        val d = today.minusDays(20)
        runBlocking { db.feelingDao().insert(app.mealtracker.data.db.FeelingEntry(epochDay = d.toEpochDay(), timestamp = 1, physical = "Bloated")) }
        val vm = HistoryViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today, feelings = db.feelingDao())
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value != null }
        val day = vm.state.value!!.history.days.single { it.date == d }
        assertEquals(true, day.feelingNoted && day.hasData)

        val dayVm = DayViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), d, db.feelingDao())
        dayVm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { dayVm.state.value != null }
        assertEquals(listOf("Bloated"), dayVm.state.value!!.feelings.map { it.physical })
    }

    @Test fun dayScreenUsesThatDaysWeightAndActivities() {
        val vm = DayViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today.minusDays(1))
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value?.meals?.size == 2 }
        val s = vm.state.value!!
        assertEquals(1500.0, s.eatenKcal, 0.0)
        assertEquals(250.0, s.plan!!.activityKcal, 0.0)
        assertEquals(1, s.weights.size)
    }

    @Test fun trendsMoveOnWithTheDay() {
        val vm = HistoryViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today)
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value != null }
        vm.onToday(today.plusDays(1))
        waitForMain { vm.state.value!!.history.days.any { it.date == today.plusDays(1) } }
    }
}
