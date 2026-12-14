package app.mealtracker.health

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.StepSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Steps per whole day, plus steps inside a given workout window. */
private class StepsOnly(
    val perDay: MutableMap<LocalDate, Long>,
    val workoutWindow: Pair<Instant, Long>? = null,
    var granted: Set<String> = setOf("android.permission.health.READ_STEPS"),
) : HealthSource {
    override fun availability() = HealthAvailability.AVAILABLE
    override val permissions = setOf("android.permission.health.READ_STEPS")
    override suspend fun granted() = granted
    override suspend fun workouts(from: Instant, to: Instant) = emptyList<BandWorkout>()
    override suspend fun steps(from: Instant, to: Instant): Long? {
        workoutWindow?.let { (start, steps) -> if (from == start) return steps }
        return perDay[from.atZone(ZoneOffset.UTC).toLocalDate()]
    }
    override suspend fun check(days: List<LocalDate>) = emptyList<DayCheck>()
}

@RunWith(RobolectricTestRunner::class)
class StepSyncTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private val today = LocalDate.of(2026, 12, 14)
    private val days = mutableMapOf(today to 8784L, today.minusDays(1) to 2538L, today.minusDays(3) to 8661L)

    private fun sync(source: HealthSource) = StepSync(
        source, db.activityDao(), ActivityLogger(db.activityDao(), db.weightDao(), settings), settings,
        zone = ZoneOffset.UTC, now = { 1L },
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        runBlocking { db.weightDao().insert(WeightEntry(epochDay = today.toEpochDay(), timestamp = 1, weightKg = 70.0)) }
    }

    @After fun tearDown() = db.close()

    private fun stepEntries() = runBlocking { db.activityDao().allEntries() }.filter { it.source == ActivitySource.STEPS }

    @Test fun countsStepsAboveTheDailyLevelAsWalking() = runBlocking {
        val result = sync(StepsOnly(days)).sync(today)
        // 8,784 − 5,000 = 3,784 steps ≈ 37.8 min at (3.5 − 1) MET × 70 kg.
        val t = result.first()
        assertEquals(3784L, t.counted)
        assertEquals(2.5 * 70 * 37.84 / 60, t.kcal, 1e-9)

        val entries = stepEntries().associateBy { it.epochDay }
        assertEquals(setOf(today.toEpochDay(), today.minusDays(3).toEpochDay()), entries.keys) // 2,538 is under the level
        val e = entries.getValue(today.toEpochDay())
        assertEquals("Steps: 8,784 (3,784 above 5,000)", e.description)
        assertEquals("steps:2026-12-14", e.externalId)
        assertEquals(38, e.minutes)
    }

    @Test fun laterSyncUpdatesTheSameEntry() = runBlocking {
        val source = StepsOnly(days)
        sync(source).sync(today)
        source.perDay[today] = 10_000
        sync(source).sync(today)
        val todays = stepEntries().filter { it.epochDay == today.toEpochDay() }
        assertEquals(1, todays.size)
        assertEquals("Steps: 10,000 (5,000 above 5,000)", todays.single().description)
    }

    @Test fun levelChangeAndSwitchingOff() = runBlocking {
        val source = StepsOnly(days)
        settings.update { it.copy(steps = StepSettings(count = true, dailyLevel = 2000)) }
        sync(source).sync(today)
        assertEquals(3, stepEntries().size)

        settings.update { it.copy(steps = StepSettings(count = false)) }
        sync(source).sync(today)
        assertTrue(stepEntries().isEmpty())
    }

    @Test fun deletedDayStaysDeletedAndNoPermissionDoesNothing() = runBlocking {
        runBlocking { db.activityDao().dismiss(DismissedWorkout(StepSync.idFor(today), 1)) }
        sync(StepsOnly(days)).sync(today)
        assertNull(db.activityDao().byExternalId(StepSync.idFor(today)))
        assertEquals(1, stepEntries().size)

        db.activityDao().clearEntries()
        sync(StepsOnly(days, granted = emptySet())).sync(today)
        assertTrue(stepEntries().isEmpty())
    }

    @Test fun stepsDuringAnAddedBandWorkoutAreNotCountedTwice() = runBlocking {
        val start = today.atTime(7, 0).toInstant(ZoneOffset.UTC)
        db.activityDao().insertEntry(
            ActivityEntry(
                epochDay = today.toEpochDay(), timestamp = start.toEpochMilli(), description = "Walking, brisk (band)",
                met = 4.8, minutes = 40, kcal = 177.0, source = ActivitySource.HEALTH_CONNECT, externalId = "hc-walk",
            ),
        )
        sync(StepsOnly(days, workoutWindow = start to 4200L)).sync(today)
        val e = db.activityDao().byExternalId(StepSync.idFor(today))
        // 8,784 − 4,200 in the workout = 4,584, under 5,000: nothing extra today.
        assertNull(e)
    }
}
