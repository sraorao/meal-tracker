package app.mealtracker.ui.activity

import androidx.health.connect.client.records.ExerciseSessionRecord as E
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.health.BandWorkout
import app.mealtracker.health.DayCheck
import app.mealtracker.health.HealthAvailability
import app.mealtracker.health.HealthSource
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
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A pretend band in Health Connect. */
private class FakeHealth(var grantedPerms: Set<String>, var stored: List<BandWorkout>) : HealthSource {
    override fun availability() = HealthAvailability.AVAILABLE
    override val permissions = setOf("read.exercise", "read.steps")
    override suspend fun granted() = grantedPerms
    override suspend fun workouts(from: Instant, to: Instant) = stored.filter { it.start >= from && it.start < to }
    override suspend fun steps(from: Instant, to: Instant): Long? = 6214
    override suspend fun check(days: List<LocalDate>) = days.map { DayCheck(it, 6214, 250.0, 1, setOf("nodomain.freeyourgadget.gadgetbridge")) }
}

@RunWith(RobolectricTestRunner::class)
class BandViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var vm: BandViewModel
    private lateinit var health: FakeHealth
    private val today = LocalDate.of(2026, 12, 14)

    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).toInstant(ZoneOffset.UTC)

    private val walk = BandWorkout(
        "w1", at(today, 7), at(today, 7).plusSeconds(60 * 60), E.EXERCISE_TYPE_WALKING, null,
        distanceM = 6000.0, activeKcal = 260.0, totalKcal = 380.0, origin = "nodomain.freeyourgadget.gadgetbridge",
    )
    private val swim = BandWorkout(
        "s1", at(today.minusDays(2), 18), at(today.minusDays(2), 18).plusSeconds(30 * 60), E.EXERCISE_TYPE_SWIMMING_POOL,
        "Evening swim", null, null, null, "nodomain.freeyourgadget.gadgetbridge",
    )
    private val old = BandWorkout(
        "o1", at(today.minusDays(10), 8), at(today.minusDays(10), 9), E.EXERCISE_TYPE_RUNNING, null, null, null, null, "x",
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        runBlocking { db.weightDao().insert(WeightEntry(epochDay = today.toEpochDay(), timestamp = 1, weightKg = 70.0)) }
        val catalog = ActivityCatalog.parse(File("src/main/assets/met_activities.json").readText())
        health = FakeHealth(emptySet(), listOf(walk, swim, old))
        vm = BandViewModel(
            health, catalog, ActivityLogger(db.activityDao(), db.weightDao(), settings), db.activityDao(),
            today = { today }, zone = ZoneOffset.UTC,
        )
    }

    @After fun tearDown() = db.close()

    @Test fun asksForPermissionThenListsRecentWorkouts() {
        vm.refresh()
        waitForMain { vm.status == BandStatus.NEEDS_PERMISSION }

        health.grantedPerms = health.permissions
        vm.onPermissionsResult()
        waitForMain { vm.status == BandStatus.READY }
        assertEquals(listOf("w1", "s1"), vm.suggestions.map { it.workout.id })  // newest first; 10-day-old one left out
        assertEquals(6214L, vm.stepsToday)

        val w = vm.suggestions[0]
        assertEquals("Walk", w.name)
        assertEquals("17200", w.activity!!.code)               // 6 km/h ≈ 3.7 mph: brisk
        assertEquals((4.8 - 1) * 70 * 60 / 60, w.ourKcal!!, 1e-9)
        assertEquals(260.0, w.bandKcal!!, 0.0)
        assertEquals("Evening swim", vm.suggestions[1].name)
    }

    @Test fun addOnceIgnoreStaysIgnored() {
        health.grantedPerms = health.permissions
        vm.refresh()
        waitForMain { vm.status == BandStatus.READY && vm.suggestions.size == 2 }

        vm.add(vm.suggestions[0], useBandKcal = true)
        waitForMain { vm.suggestions.map { it.workout.id } == listOf("s1") }
        val e = runBlocking { db.activityDao().allEntries() }.single()
        assertEquals("w1", e.externalId)
        assertEquals(ActivitySource.HEALTH_CONNECT, e.source)
        assertEquals(260.0, e.kcal, 0.0)
        assertEquals(60, e.minutes)
        assertEquals(walk.start.toEpochMilli(), e.timestamp)
        assertTrue(e.description.endsWith("(band)"))

        vm.ignore(vm.suggestions[0])
        waitForMain { vm.suggestions.isEmpty() }
        vm.refresh()
        waitForMain { vm.status == BandStatus.READY }
        assertTrue(vm.suggestions.isEmpty())
        assertEquals(listOf("s1"), runBlocking { db.activityDao().dismissedIds() })
    }

    @Test fun flagsActivitiesAlreadyLoggedByHandThatDay() {
        runBlocking {
            db.activityDao().insertEntry(
                ActivityEntry(epochDay = today.toEpochDay(), timestamp = 1, description = "Walking, brisk", met = 4.8, minutes = 60, kcal = 266.0),
            )
        }
        health.grantedPerms = health.permissions
        vm.refresh()
        waitForMain { vm.status == BandStatus.READY }
        assertEquals(listOf("Walking, brisk"), vm.suggestions[0].sameDay.map { it.description })
        assertTrue(vm.suggestions[1].sameDay.isEmpty())
    }

    @Test fun checkReport() {
        health.grantedPerms = setOf("read.steps")
        vm.refresh()
        vm.runCheck()
        waitForMain { vm.check != null && vm.status == BandStatus.READY }
        val r = vm.checkReport()
        assertTrue(r.contains("Permissions granted: 1 of 2"))
        assertTrue(r.contains("2026-12-14: steps 6214, active 250 kcal, workouts 1, resting HR –, HR readings 0 (from nodomain.freeyourgadget.gadgetbridge)"))
    }
}
