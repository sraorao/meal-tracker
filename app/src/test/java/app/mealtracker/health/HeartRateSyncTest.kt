package app.mealtracker.health

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.RestingHeartRate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Resting heart rates for some days, and ordinary readings for others. */
private class HeartOnly(
    val resting: Map<LocalDate, Long> = emptyMap(),
    val samples: Map<LocalDate, List<HeartReading>> = emptyMap(),
    val granted: Set<String> = setOf("android.permission.health.READ_HEART_RATE", "android.permission.health.READ_RESTING_HEART_RATE"),
) : HealthSource {
    override fun availability() = HealthAvailability.AVAILABLE
    override val permissions = granted
    override suspend fun granted() = granted
    override suspend fun workouts(from: Instant, to: Instant) = emptyList<BandWorkout>()
    override suspend fun steps(from: Instant, to: Instant): Long? = null
    override suspend fun check(days: List<LocalDate>) = emptyList<DayCheck>()
    private fun day(i: Instant) = i.atZone(ZoneOffset.UTC).toLocalDate()
    override suspend fun restingHeartRates(from: Instant, to: Instant) =
        resting[day(from)]?.let { listOf(HeartReading(from.plusSeconds(7 * 3600), it)) } ?: emptyList()
    override suspend fun heartRateSamples(from: Instant, to: Instant) = samples[day(from)] ?: emptyList()
}

class RestingEstimateTest {
    private val start = Instant.parse("2026-12-14T00:00:00Z")
    private fun at(min: Long, bpm: Long) = HeartReading(start.plusSeconds(min * 60), bpm)

    @Test fun lowestThirtyMinuteAverage() {
        // Every 10 minutes for a day: 70 bpm, except 55, 57, 56 in the small hours.
        val readings = (0 until 144L).map { i -> at(i * 10, if (i in 18L..20L) listOf(55L, 57L, 56L)[(i - 18).toInt()] else 70) }
        assertEquals(56, RestingEstimate.fromSamples(readings))
    }

    @Test fun oneLowBlipDoesNotCount() {
        val readings = (0 until 144L).map { i -> at(i * 10, if (i == 50L) 40 else 66) }
        // Any 30 minutes holding the blip also holds two 66s: (40 + 66 + 66) / 3 ≈ 57.
        assertEquals(57, RestingEstimate.fromSamples(readings))
    }

    @Test fun tooFewReadings() {
        assertNull(RestingEstimate.fromSamples((0 until 5L).map { at(it * 5, 60) }))
    }
}

@RunWith(RobolectricTestRunner::class)
class HeartRateSyncTest {
    private lateinit var db: MealTrackerDatabase
    private val today = LocalDate.of(2026, 12, 14)
    private val start = today.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()
    private val yesterdaysReadings = (0 until 144L).map { HeartReading(start.plusSeconds(it * 600), if (it in 20L..22L) 54 else 68) }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    private fun sync(source: HealthSource) = HeartRateSync(source, db.bodyDao(), zone = ZoneOffset.UTC, now = { 1L })
    private fun stored() = runBlocking { db.bodyDao().allHeartRates() }.associateBy { LocalDate.ofEpochDay(it.epochDay) }

    @Test fun bandValueOrEstimateOncePerDay() = runBlocking {
        val source = HeartOnly(resting = mapOf(today to 59L), samples = mapOf(today.minusDays(1) to yesterdaysReadings))
        val result = sync(source).sync(today)
        assertEquals(listOf(59, 54), result.map { it.bpm })

        val s = stored()
        assertEquals(HeartRateSource.BAND, s.getValue(today).source)
        assertEquals("rhr:2026-12-14", s.getValue(today).externalId)
        assertEquals(HeartRateSource.BAND_ESTIMATE, s.getValue(today.minusDays(1)).source)
        assertEquals(54, s.getValue(today.minusDays(1)).bpm)

        // Syncing again updates in place rather than adding more.
        sync(HeartOnly(resting = mapOf(today to 61L))).sync(today)
        assertEquals(2, db.bodyDao().allHeartRates().size)
        assertEquals(61, stored().getValue(today).bpm)
    }

    @Test fun deletedDaysAndYourOwnReadingsAreLeftAlone() = runBlocking {
        db.bodyDao().insertHeartRate(RestingHeartRate(epochDay = today.toEpochDay(), timestamp = 5, bpm = 57))
        db.bodyDao().dismiss(DismissedWorkout(HeartRateSync.idFor(today.minusDays(1)), 1))
        sync(HeartOnly(resting = mapOf(today to 60L, today.minusDays(1) to 62L))).sync(today)
        val all = db.bodyDao().allHeartRates()
        assertEquals(2, all.size)   // yours and the band's for today; none for the deleted day
        assertTrue(all.any { it.source == HeartRateSource.MANUAL && it.bpm == 57 })
        assertEquals(57, app.mealtracker.history.BodyReadings.latestHeartRate(all)!!.bpm)  // yours wins
    }

    @Test fun nothingWithoutPermission() = runBlocking {
        assertTrue(sync(HeartOnly(resting = mapOf(today to 60L), granted = emptySet())).sync(today).isEmpty())
        assertTrue(db.bodyDao().allHeartRates().isEmpty())
    }
}
