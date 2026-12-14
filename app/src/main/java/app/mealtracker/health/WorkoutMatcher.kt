package app.mealtracker.health

import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.MetActivity
import androidx.health.connect.client.records.ExerciseSessionRecord as E

/**
 * Turns a band workout type (and its speed, where the band recorded distance) into a
 * Compendium activity, so its calories are worked out the same way as everything else.
 */
object WorkoutMatcher {

    /** Display names for common Health Connect exercise types. */
    fun typeName(type: Int): String = when (type) {
        E.EXERCISE_TYPE_WALKING -> "Walk"
        E.EXERCISE_TYPE_RUNNING -> "Run"
        E.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill run"
        E.EXERCISE_TYPE_BIKING -> "Cycle"
        E.EXERCISE_TYPE_BIKING_STATIONARY -> "Exercise bike"
        E.EXERCISE_TYPE_SWIMMING_POOL -> "Pool swim"
        E.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Open-water swim"
        E.EXERCISE_TYPE_ELLIPTICAL -> "Cross-trainer"
        E.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing machine"
        E.EXERCISE_TYPE_HIKING -> "Hike"
        E.EXERCISE_TYPE_YOGA -> "Yoga"
        E.EXERCISE_TYPE_PILATES -> "Pilates"
        E.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
        E.EXERCISE_TYPE_WEIGHTLIFTING -> "Weightlifting"
        E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        E.EXERCISE_TYPE_STAIR_CLIMBING, E.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stair climbing"
        E.EXERCISE_TYPE_DANCING -> "Dancing"
        E.EXERCISE_TYPE_BADMINTON -> "Badminton"
        E.EXERCISE_TYPE_TENNIS -> "Tennis"
        E.EXERCISE_TYPE_TABLE_TENNIS -> "Table tennis"
        E.EXERCISE_TYPE_SOCCER -> "Football"
        E.EXERCISE_TYPE_BASKETBALL -> "Basketball"
        E.EXERCISE_TYPE_GOLF -> "Golf"
        E.EXERCISE_TYPE_ROCK_CLIMBING -> "Climbing"
        E.EXERCISE_TYPE_CALISTHENICS -> "Bodyweight exercises"
        else -> "Workout"
    }

    private const val MPH_PER_MPS = 2.236936

    /** Speed in mph, if the band recorded a distance. */
    fun mph(w: BandWorkout): Double? {
        val d = w.distanceM ?: return null
        val s = (w.end.epochSecond - w.start.epochSecond).toDouble()
        if (d <= 0 || s <= 0) return null
        return d / s * MPH_PER_MPS
    }

    /** Compendium code for the workout, or null if the type has no sensible match. */
    fun code(w: BandWorkout): String? {
        val mph = mph(w)
        return when (w.exerciseType) {
            E.EXERCISE_TYPE_WALKING -> when {
                mph == null -> "17190"
                mph < 2.8 -> "17160"
                mph < 3.5 -> "17190"
                mph < 4.0 -> "17200"
                mph < 4.5 -> "17220"
                else -> "17230"
            }
            E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL -> when {
                mph == null -> "12145"
                mph < 4.3 -> "12028"
                mph < 5.5 -> "12029"
                mph < 6.3 -> "12050"
                mph < 7.1 -> "12060"
                mph < 7.8 -> "12080"
                mph < 9.0 -> "12090"
                mph < 10.5 -> "12120"
                else -> "12130"
            }
            E.EXERCISE_TYPE_BIKING -> when {
                mph == null -> "01014"
                mph < 10 -> "01010"
                mph < 12 -> "01016"
                mph < 14 -> "01030"
                mph < 16 -> "01040"
                else -> "01050"
            }
            E.EXERCISE_TYPE_BIKING_STATIONARY -> "01200"
            E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "18290"
            E.EXERCISE_TYPE_ELLIPTICAL -> "02048"
            E.EXERCISE_TYPE_ROWING_MACHINE -> "02071"
            E.EXERCISE_TYPE_YOGA -> "02150"
            E.EXERCISE_TYPE_PILATES -> "02105"
            E.EXERCISE_TYPE_STRENGTH_TRAINING, E.EXERCISE_TYPE_WEIGHTLIFTING -> "02054"
            E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "02210"
            E.EXERCISE_TYPE_STAIR_CLIMBING, E.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "17131"
            E.EXERCISE_TYPE_DANCING -> "03042"
            E.EXERCISE_TYPE_BADMINTON -> "15030"
            E.EXERCISE_TYPE_TENNIS -> "15675"
            E.EXERCISE_TYPE_TABLE_TENNIS -> "15660"
            E.EXERCISE_TYPE_SOCCER -> "15610"
            E.EXERCISE_TYPE_BASKETBALL -> "15055"
            E.EXERCISE_TYPE_GOLF -> "15265"
            E.EXERCISE_TYPE_ROCK_CLIMBING -> "15533"
            E.EXERCISE_TYPE_CALISTHENICS -> "02057"
            else -> null
        }
    }

    fun match(w: BandWorkout, catalog: ActivityCatalog): MetActivity? = code(w)?.let(catalog::byCode)
}
