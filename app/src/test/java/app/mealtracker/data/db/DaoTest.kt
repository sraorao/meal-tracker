package app.mealtracker.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DaoTest {
    private lateinit var db: MealTrackerDatabase
    private val day = 20_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    private fun meal(kcal: Double, epochDay: Long = day, ts: Long = 1L) =
        Meal(epochDay = epochDay, timestamp = ts, name = "Meal", totalKcal = kcal, source = MealSource.MANUAL)

    @Test fun mealWithItemsRoundTrip() = runTest {
        val id = db.mealDao().insertWithItems(
            meal(650.0),
            listOf(MealItem(name = "Rice", grams = 200.0, kcal = 260.0), MealItem(name = "Curry", kcal = 390.0)),
        )
        val loaded = db.mealDao().get(id)!!
        assertEquals(2, loaded.items.size)
        assertTrue(loaded.items.all { it.mealId == id })
    }

    @Test fun dayTotalsOnlyCountThatDay() = runTest {
        db.mealDao().insertWithItems(meal(500.0), emptyList())
        db.mealDao().insertWithItems(meal(300.0, ts = 2), emptyList())
        db.mealDao().insertWithItems(meal(999.0, epochDay = day + 1), emptyList())
        assertEquals(800.0, db.mealDao().observeKcalForDay(day).first(), 0.001)
        assertEquals(0.0, db.mealDao().observeKcalForDay(day - 1).first(), 0.001)
        val daily = db.mealDao().observeDailyKcal(day, day + 1).first()
        assertEquals(listOf(DayKcal(day, 800.0), DayKcal(day + 1, 999.0)), daily)
    }

    @Test fun deletingMealDeletesItems() = runTest {
        val id = db.mealDao().insertWithItems(meal(100.0), listOf(MealItem(name = "Apple", kcal = 100.0)))
        db.mealDao().deleteMeal(db.mealDao().get(id)!!.meal)
        assertTrue(db.mealDao().allItems().isEmpty())
    }

    @Test fun updateWithItemsReplacesItems() = runTest {
        val id = db.mealDao().insertWithItems(meal(100.0), listOf(MealItem(name = "A", kcal = 100.0)))
        val m = db.mealDao().get(id)!!.meal.copy(totalKcal = 250.0)
        db.mealDao().updateWithItems(m, listOf(MealItem(name = "B", kcal = 150.0), MealItem(name = "C", kcal = 100.0)))
        val loaded = db.mealDao().get(id)!!
        assertEquals(250.0, loaded.meal.totalKcal, 0.001)
        assertEquals(listOf("B", "C"), loaded.items.map { it.name }.sorted())
    }

    @Test fun latestWeightIsMostRecent() = runTest {
        assertNull(db.weightDao().latest())
        db.weightDao().insert(WeightEntry(epochDay = day, timestamp = 10, weightKg = 80.0))
        db.weightDao().insert(WeightEntry(epochDay = day + 1, timestamp = 20, weightKg = 79.5))
        assertEquals(79.5, db.weightDao().observeLatest().first()!!.weightKg, 0.001)
    }

    @Test fun activityKcalAndPresetLogging() = runTest {
        val presetId = db.activityDao().insertPreset(ActivityPreset(name = "Cycle to work", met = 6.8, minutes = 25, daysMask = 0b11111, autoLog = true))
        assertFalse(db.activityDao().presetLoggedOn(presetId, day))
        db.activityDao().insertEntry(ActivityEntry(epochDay = day, timestamp = 1, description = "Cycle to work", met = 6.8, minutes = 25, kcal = 166.0, presetId = presetId, source = ActivitySource.PRESET_AUTO))
        db.activityDao().insertEntry(ActivityEntry(epochDay = day, timestamp = 2, description = "Walk", met = 3.5, minutes = 30, kcal = 100.0))
        assertTrue(db.activityDao().presetLoggedOn(presetId, day))
        assertEquals(266.0, db.activityDao().observeKcalForDay(day).first(), 0.001)
        assertEquals(1, db.activityDao().autoPresets().size)
    }

    @Test fun deletingPresetKeepsEntries() = runTest {
        val presetId = db.activityDao().insertPreset(ActivityPreset(name = "Swim", met = 6.0, minutes = 30))
        db.activityDao().insertEntry(ActivityEntry(epochDay = day, timestamp = 1, description = "Swim", met = 6.0, minutes = 30, kcal = 200.0, presetId = presetId))
        db.activityDao().deletePreset(db.activityDao().allPresets().single())
        val entry = db.activityDao().allEntries().single()
        assertNull(entry.presetId)
    }
}
