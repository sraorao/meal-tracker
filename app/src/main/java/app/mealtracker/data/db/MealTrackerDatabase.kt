package app.mealtracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.mealtracker.BuildInfo

@Database(
    entities = [WeightEntry::class, Meal::class, MealItem::class, ActivityPreset::class, ActivityEntry::class],
    version = BuildInfo.SCHEMA_VERSION,
    exportSchema = true,
)
abstract class MealTrackerDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightDao
    abstract fun mealDao(): MealDao
    abstract fun activityDao(): ActivityDao

    companion object {
        const val FILE_NAME = "meal-tracker.db"

        fun create(context: Context): MealTrackerDatabase =
            Room.databaseBuilder(context, MealTrackerDatabase::class.java, FILE_NAME)
                // Add Migration objects here when SCHEMA_VERSION goes up; never
                // fall back to destructive migration: this is the only copy of the data.
                .build()
    }
}
