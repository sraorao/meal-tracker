package app.mealtracker.health

import androidx.health.connect.client.records.ExerciseSessionRecord as E
import app.mealtracker.activity.ActivityCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.Instant

class WorkoutMatcherTest {
    private val catalog = ActivityCatalog.parse(File("src/main/assets/met_activities.json").readText())
    private val start = Instant.parse("2026-12-14T07:00:00Z")

    private fun w(type: Int, minutes: Long, km: Double? = null) = BandWorkout(
        id = "x", start = start, end = start.plusSeconds(minutes * 60), exerciseType = type, title = null,
        distanceM = km?.times(1000), activeKcal = null, totalKcal = null, origin = "nodomain.freeyourgadget.gadgetbridge",
    )

    @Test fun walkingSpeedPicksIntensity() {
        // 5 km in 60 min ≈ 3.1 mph: moderate.
        assertEquals("17190", WorkoutMatcher.code(w(E.EXERCISE_TYPE_WALKING, 60, 5.0)))
        // 6 km in 60 min ≈ 3.7 mph: brisk.
        assertEquals("17200", WorkoutMatcher.code(w(E.EXERCISE_TYPE_WALKING, 60, 6.0)))
        // No distance recorded: moderate.
        assertEquals("17190", WorkoutMatcher.code(w(E.EXERCISE_TYPE_WALKING, 60)))
        assertEquals("17160", WorkoutMatcher.code(w(E.EXERCISE_TYPE_WALKING, 60, 4.0)))
    }

    @Test fun runningAndCyclingBySpeed() {
        // 10 km in 60 min ≈ 6.2 mph.
        assertEquals("12050", WorkoutMatcher.code(w(E.EXERCISE_TYPE_RUNNING, 60, 10.0)))
        // 20 km in 60 min ≈ 12.4 mph.
        assertEquals("01030", WorkoutMatcher.code(w(E.EXERCISE_TYPE_BIKING, 60, 20.0)))
        assertEquals("01014", WorkoutMatcher.code(w(E.EXERCISE_TYPE_BIKING, 60)))
    }

    @Test fun everyMappedCodeExistsInTheTable() {
        val types = listOf(
            E.EXERCISE_TYPE_WALKING, E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_BIKING, E.EXERCISE_TYPE_BIKING_STATIONARY,
            E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_ELLIPTICAL, E.EXERCISE_TYPE_ROWING_MACHINE, E.EXERCISE_TYPE_YOGA,
            E.EXERCISE_TYPE_PILATES, E.EXERCISE_TYPE_STRENGTH_TRAINING, E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
            E.EXERCISE_TYPE_STAIR_CLIMBING, E.EXERCISE_TYPE_DANCING, E.EXERCISE_TYPE_BADMINTON, E.EXERCISE_TYPE_TENNIS,
            E.EXERCISE_TYPE_TABLE_TENNIS, E.EXERCISE_TYPE_SOCCER, E.EXERCISE_TYPE_BASKETBALL, E.EXERCISE_TYPE_GOLF,
            E.EXERCISE_TYPE_ROCK_CLIMBING, E.EXERCISE_TYPE_CALISTHENICS,
        )
        for (t in types) {
            for (km in listOf(null, 1.0, 5.0, 10.0, 20.0, 40.0)) {
                val workout = w(t, 60, km)
                assertNotNull("type $t, $km km", WorkoutMatcher.match(workout, catalog))
            }
        }
    }

    @Test fun unknownTypeHasNoMatch() {
        assertNull(WorkoutMatcher.match(w(E.EXERCISE_TYPE_OTHER_WORKOUT, 30), catalog))
        assertEquals("Workout", WorkoutMatcher.typeName(E.EXERCISE_TYPE_OTHER_WORKOUT))
        assertEquals(30, w(E.EXERCISE_TYPE_OTHER_WORKOUT, 30).minutes)
    }
}
