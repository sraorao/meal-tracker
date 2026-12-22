package app.mealtracker.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

/*
 * Every dated record stores both `timestamp` (epoch millis, for ordering) and
 * `epochDay` (the phone's local calendar date when it was logged, as
 * LocalDate.toEpochDay()). Days are queried by `epochDay`, so travelling across
 * time zones never moves a meal to a different day after the fact.
 *
 * All entities are @Serializable so the backup can write them to JSON directly.
 */

/** Where a meal's calorie estimate came from. */
enum class MealSource { CLAUDE, CHATGPT, MANUAL }

/** How an activity entry was created. */
enum class ActivitySource { MANUAL, PRESET_TAP, PRESET_AUTO, HEALTH_CONNECT, STEPS }

@Serializable
@Entity(tableName = "weight_entry", indices = [Index("epochDay")])
data class WeightEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    val weightKg: Double,
    val note: String? = null,
)

@Serializable
@Entity(tableName = "meal", indices = [Index("epochDay")])
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    val name: String,
    /** What you typed or said about the meal. */
    val description: String? = null,
    /** File name inside filesDir/photos, or null for text-only meals. */
    val photoFile: String? = null,
    val totalKcal: Double,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    /** Weight read from a kitchen scale in the photo, if any. */
    val scaleReadingG: Double? = null,
    val source: MealSource,
    /** The AI app's full reply, kept so an estimate can be re-checked later. */
    val rawReply: String? = null,
    val notes: String? = null,
)

@Serializable
@Entity(
    tableName = "meal_item",
    foreignKeys = [ForeignKey(
        entity = Meal::class,
        parentColumns = ["id"],
        childColumns = ["mealId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("mealId")],
)
data class MealItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long = 0,
    val name: String,
    val grams: Double? = null,
    val kcal: Double,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    /** "low", "med" or "high", as reported by the AI. */
    val confidence: String? = null,
)

/** A meal together with its items, for display. */
data class MealWithItems(
    @Embedded val meal: Meal,
    @Relation(parentColumn = "id", entityColumn = "mealId") val items: List<MealItem>,
)

/** A default activity: e.g. "Cycle to work", 6.8 MET, 25 min, Mon–Fri. */
@Serializable
@Entity(tableName = "activity_preset")
data class ActivityPreset(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val met: Double,
    val minutes: Int,
    /** Bitmask of ISO weekdays: bit 0 = Monday … bit 6 = Sunday. 0 = never automatic. */
    val daysMask: Int = 0,
    /** Log automatically on matching days (otherwise one-tap only). */
    val autoLog: Boolean = false,
    val archived: Boolean = false,
)

@Serializable
@Entity(
    tableName = "activity_entry",
    foreignKeys = [ForeignKey(
        entity = ActivityPreset::class,
        parentColumns = ["id"],
        childColumns = ["presetId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("epochDay"), Index("presetId"), Index("externalId")],
)
data class ActivityEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    /** What you typed or said, or the preset name. */
    val description: String,
    val met: Double,
    val minutes: Int,
    /** Net kcal above resting, fixed at the time of logging. */
    val kcal: Double,
    val presetId: Long? = null,
    val source: ActivitySource = ActivitySource.MANUAL,
    /** Health Connect record id for a band workout, or "steps:YYYY-MM-DD" for a day's steps. */
    val externalId: String? = null,
)

/** A band workout the user chose not to import, so it isn't offered again. */
@Serializable
@Entity(tableName = "dismissed_workout")
data class DismissedWorkout(
    @PrimaryKey val externalId: String,
    val dismissedAt: Long,
)

/** A waist measurement, stored in cm. */
@Serializable
@Entity(tableName = "waist_entry", indices = [Index("epochDay")])
data class WaistEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    val waistCm: Double,
    val note: String? = null,
)

/** Where a resting heart rate came from. */
enum class HeartRateSource {
    /** Typed or spoken. */
    MANUAL,
    /** The band's own resting heart rate, from Health Connect. */
    BAND,
    /** Worked out from the band's heart rate readings (lowest 30-minute average of the day). */
    BAND_ESTIMATE,
}

/**
 * A resting heart rate. The band gives at most one per day (externalId "rhr:YYYY-MM-DD");
 * on a day with an entry of your own, yours is the one shown and charted.
 */
@Serializable
@Entity(tableName = "resting_hr_entry", indices = [Index("epochDay"), Index("externalId")])
data class RestingHeartRate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    val bpm: Int,
    val source: HeartRateSource = HeartRateSource.MANUAL,
    val externalId: String? = null,
)

/** How you felt at some moment, in your own words. At least one of the two is filled in. */
@Serializable
@Entity(tableName = "feeling_entry", indices = [Index("epochDay")])
data class FeelingEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val timestamp: Long,
    val physical: String? = null,
    val mental: String? = null,
)
