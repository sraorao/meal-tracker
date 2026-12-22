package app.mealtracker.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.mealtracker.BuildInfo

@Database(
    entities = [
        WeightEntry::class, Meal::class, MealItem::class, ActivityPreset::class, ActivityEntry::class,
        DismissedWorkout::class, WaistEntry::class, RestingHeartRate::class, FeelingEntry::class,
    ],
    version = BuildInfo.SCHEMA_VERSION,
    exportSchema = true,
    autoMigrations = [
        // 1 -> 2: activity_entry.externalId and dismissed_workout, for band workouts.
        AutoMigration(from = 1, to = 2),
        // 2 -> 3: waist_entry and resting_hr_entry.
        AutoMigration(from = 2, to = 3),
        // 3 -> 4: feeling_entry.
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class MealTrackerDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightDao
    abstract fun mealDao(): MealDao
    abstract fun activityDao(): ActivityDao
    abstract fun bodyDao(): BodyDao
    abstract fun feelingDao(): FeelingDao

    companion object {
        const val FILE_NAME = "meal-tracker.db"

        fun create(context: Context): MealTrackerDatabase =
            Room.databaseBuilder(context, MealTrackerDatabase::class.java, FILE_NAME)
                // Schema changes use autoMigrations above (or Migration objects added here);
                // never fall back to destructive migration: this is the only copy of the data.
                .build()
    }
}
