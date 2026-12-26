package app.mealtracker.ui.home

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
import app.mealtracker.domain.GoalMode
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
class HomeViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private val today = LocalDate.of(2026, 12, 14)
    private val day = today.toEpochDay()

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
    }

    @After fun tearDown() = db.close()

    @Test fun todayCombinesWeightMealsAndActivities() {
        runBlocking {
            settings.update {
                it.copy(
                    profile = Profile(Sex.MALE, LocalDate.of(1985, 3, 2), 180.0),
                    goal = Goal(startWeightKg = 90.0, targetWeightKg = 80.0, rateKgPerWeek = 0.5),
                    onboardingComplete = true,
                )
            }
            db.weightDao().insert(WeightEntry(epochDay = day, timestamp = 1, weightKg = 85.0))
            db.mealDao().insertWithItems(Meal(epochDay = day, timestamp = 1, name = "Lunch", totalKcal = 600.0, source = MealSource.MANUAL), emptyList())
            db.mealDao().insertWithItems(Meal(epochDay = day - 1, timestamp = 1, name = "Old", totalKcal = 999.0, source = MealSource.MANUAL), emptyList())
            db.activityDao().insertEntry(ActivityEntry(epochDay = day, timestamp = 1, description = "Walk", met = 4.0, minutes = 30, kcal = 300.0))
        }
        val vm = HomeViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today)
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))   // WhileSubscribed needs a collector
        waitForMain { vm.state.value?.latestWeight != null && vm.state.value?.plan?.activityKcal == 300.0 }
        val s = vm.state.value!!
        assertEquals(600.0, s.eatenKcal, 1e-9)
        assertEquals(GoalMode.LOSE, s.plan!!.mode)
        assertEquals(1880.0, s.plan!!.intakeTarget, 1e-9)   // matches CalorieEngineTest
        assertEquals(0.5, s.progress!!.fraction, 1e-9)
    }

    @Test fun aPastDayShowsItsOwnRecordsAndTheWeightAsItWasThen() {
        runBlocking {
            settings.update { it.copy(goal = Goal(startWeightKg = 90.0, targetWeightKg = 80.0), onboardingComplete = true) }
            db.weightDao().insert(WeightEntry(epochDay = day - 5, timestamp = 1, weightKg = 87.0))
            db.weightDao().insert(WeightEntry(epochDay = day, timestamp = 2, weightKg = 85.0))
            db.mealDao().insertWithItems(Meal(epochDay = day, timestamp = 1, name = "Lunch", totalKcal = 600.0, source = MealSource.MANUAL), emptyList())
            db.mealDao().insertWithItems(Meal(epochDay = day - 2, timestamp = 1, name = "Old", totalKcal = 999.0, source = MealSource.MANUAL), emptyList())
        }
        val vm = HomeViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today)
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value?.eatenKcal == 600.0 }
        assertEquals(setOf(today, today.minusDays(2), today.minusDays(5)), vm.state.value!!.loggedDays)

        vm.selectDay(today.minusDays(2))
        waitForMain { vm.state.value?.day == today.minusDays(2) }
        val s = vm.state.value!!
        assertEquals(listOf("Old"), s.meals.map { it.meal.name })
        assertEquals(87.0, s.latestWeight!!.weightKg, 1e-9)   // the weigh-in before that day, not today's

        vm.selectDay(today.plusDays(3))   // no future days
        waitForMain { vm.state.value?.day == today }
    }

    @Test fun weekStripFollowsTheDayShown() {
        assertEquals(today, WeekStrip.end(today.minusDays(6), today))
        assertEquals(today.minusDays(7), WeekStrip.end(today.minusDays(10), today))
        assertEquals((8..14).map { LocalDate.of(2026, 12, it) }, WeekStrip.days(today, today))
    }

    @Test fun leftOpenOvernightTheCardsMoveToTheNewDay() {
        val synced = mutableListOf<LocalDate>()
        val vm = HomeViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today, bandSync = { synced += it })
        vm.state.launchIn(CoroutineScope(Dispatchers.Main))
        waitForMain { vm.state.value?.day == today }

        val next = today.plusDays(1)
        vm.onToday(next)
        waitForMain { vm.state.value?.day == next && synced == listOf(today, next) }
        // The old day and the new one can both be picked.
        vm.selectDay(today)
        assertEquals(today, vm.day.value)
        vm.selectDay(next)
        assertEquals(next, vm.day.value)
    }

    @Test fun aPastDayPickedOnPurposeStaysWhenTheDayChanges() {
        val vm = HomeViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today)
        vm.selectDay(today.minusDays(2))
        vm.onToday(today.plusDays(1))
        assertEquals(today.minusDays(2), vm.day.value)
        vm.selectDay(today.plusDays(1))
        assertEquals(today.plusDays(1), vm.day.value)
    }

    @Test fun aFeelingBeingWrittenKeepsItsDay() {
        val vm = HomeViewModel(settings, db.weightDao(), db.mealDao(), db.activityDao(), today = today)
        vm.feelingForm.physical = "Tired"
        vm.onToday(today.plusDays(1))
        assertEquals(today, vm.day.value)
        assertEquals("Tired", vm.feelingForm.physical)
    }
}
