package app.mealtracker.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealItem
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.WeightEntry
import kotlinx.coroutines.flow.first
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

@RunWith(RobolectricTestRunner::class)
class DeletionsTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun mealUndoRestoresItemsAndPhotoGoesOnlyAfterwards() = runBlocking {
        val dao = db.mealDao()
        val photo = tmp.newFile("p1.jpg")
        val id = dao.insertWithItems(
            Meal(epochDay = 20_000, timestamp = 1, name = "Porridge with banana", photoFile = "p1.jpg", totalKcal = 390.0, source = MealSource.MANUAL),
            listOf(MealItem(name = "Oats", grams = 50.0, kcal = 190.0), MealItem(name = "Banana", grams = 120.0, kcal = 200.0)),
        )
        val before = dao.get(id)!!

        val d = dao.deleteUndoably(before, tmp.root)
        assertEquals(null, dao.get(id))
        assertTrue(photo.exists())
        d.undo()
        assertEquals(before, dao.get(id))

        dao.deleteUndoably(dao.get(id)!!, tmp.root).finish()
        assertFalse(photo.exists())
    }

    @Test fun deletedStepsStayAwayUntilUndone() = runBlocking {
        val dao = db.activityDao()
        val e = ActivityEntry(
            epochDay = 20_000, timestamp = 1, description = "Steps: 8,200", met = 0.0, minutes = 0, kcal = 115.0,
            source = ActivitySource.STEPS, externalId = "steps:2024-10-04",
        )
        val saved = e.copy(id = dao.insertEntry(e))
        val d = dao.deleteUndoably(saved) { 5L }
        assertEquals(listOf("steps:2024-10-04"), dao.dismissedIds())
        d.undo()
        assertEquals(emptyList<String>(), dao.dismissedIds())
        assertEquals(listOf(saved), dao.observeDayOnce(20_000))
    }

    @Test fun weightAndBandHeartRateComeBack() = runBlocking {
        val w = db.weightDao()
        val entry = WeightEntry(epochDay = 20_000, timestamp = 1, weightKg = 86.0).let { it.copy(id = w.insert(it)) }
        w.deleteUndoably(entry).undo()
        assertEquals(listOf(entry), w.observeAll().first())

        val body = db.bodyDao()
        val hr = RestingHeartRate(epochDay = 20_000, timestamp = 1, bpm = 58, source = HeartRateSource.BAND, externalId = "rhr:2024-10-04")
            .let { it.copy(id = body.insertHeartRate(it)) }
        val d = body.deleteUndoably(hr) { 5L }
        assertEquals(listOf("rhr:2024-10-04"), body.dismissedIds())
        d.undo()
        assertEquals(emptyList<String>(), body.dismissedIds())
        assertEquals(listOf(hr), body.observeHeartRates().first())
    }
}
