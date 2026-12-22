package app.mealtracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightDao {
    @Insert suspend fun insert(entry: WeightEntry): Long
    @Update suspend fun update(entry: WeightEntry)
    @Delete suspend fun delete(entry: WeightEntry)

    @Query("SELECT * FROM weight_entry ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WeightEntry>>

    @Query("SELECT * FROM weight_entry ORDER BY timestamp DESC LIMIT 1")
    fun observeLatest(): Flow<WeightEntry?>

    @Query("SELECT * FROM weight_entry ORDER BY timestamp DESC LIMIT 1")
    suspend fun latest(): WeightEntry?

    @Query("SELECT * FROM weight_entry WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY timestamp")
    fun observeRange(fromDay: Long, toDay: Long): Flow<List<WeightEntry>>

    // Backup
    @Query("SELECT * FROM weight_entry ORDER BY id") suspend fun all(): List<WeightEntry>
    @Insert suspend fun insertAll(entries: List<WeightEntry>)
    @Query("DELETE FROM weight_entry") suspend fun clear()
}

@Dao
interface MealDao {
    @Insert suspend fun insertMeal(meal: Meal): Long
    @Insert suspend fun insertItems(items: List<MealItem>)
    @Update suspend fun updateMeal(meal: Meal)
    @Delete suspend fun deleteMeal(meal: Meal)
    @Query("DELETE FROM meal_item WHERE mealId = :mealId") suspend fun deleteItemsFor(mealId: Long)

    /** Saves a meal and its items together; returns the meal id. */
    @Transaction
    suspend fun insertWithItems(meal: Meal, items: List<MealItem>): Long {
        val id = insertMeal(meal)
        insertItems(items.map { it.copy(id = 0, mealId = id) })
        return id
    }

    /** Puts back a deleted meal exactly as it was (same ids), for Undo. */
    @Transaction
    suspend fun restore(meal: Meal, items: List<MealItem>) {
        insertMeal(meal)
        insertItems(items)
    }

    /** Replaces a meal's fields and items after editing. */
    @Transaction
    suspend fun updateWithItems(meal: Meal, items: List<MealItem>) {
        updateMeal(meal)
        deleteItemsFor(meal.id)
        insertItems(items.map { it.copy(id = 0, mealId = meal.id) })
    }

    @Transaction
    @Query("SELECT * FROM meal WHERE epochDay = :day ORDER BY timestamp")
    fun observeDay(day: Long): Flow<List<MealWithItems>>

    @Transaction
    @Query("SELECT * FROM meal WHERE id = :id")
    suspend fun get(id: Long): MealWithItems?

    @Query("SELECT COALESCE(SUM(totalKcal), 0) FROM meal WHERE epochDay = :day")
    fun observeKcalForDay(day: Long): Flow<Double>

    /** Daily totals for charts: one row per day that has meals. */
    @Query("SELECT epochDay AS day, SUM(totalKcal) AS kcal FROM meal WHERE epochDay BETWEEN :fromDay AND :toDay GROUP BY epochDay ORDER BY epochDay")
    fun observeDailyKcal(fromDay: Long, toDay: Long): Flow<List<DayKcal>>

    // Backup
    @Query("SELECT * FROM meal ORDER BY id") suspend fun allMeals(): List<Meal>
    @Query("SELECT * FROM meal_item ORDER BY id") suspend fun allItems(): List<MealItem>
    @Insert suspend fun insertAllMeals(meals: List<Meal>)
    @Insert suspend fun insertAllItems(items: List<MealItem>)
    @Query("DELETE FROM meal") suspend fun clear()  // items cascade
}

@Dao
interface ActivityDao {
    @Insert suspend fun insertPreset(preset: ActivityPreset): Long
    @Update suspend fun updatePreset(preset: ActivityPreset)
    @Delete suspend fun deletePreset(preset: ActivityPreset)

    @Query("SELECT * FROM activity_preset WHERE archived = 0 ORDER BY name")
    fun observePresets(): Flow<List<ActivityPreset>>

    @Query("SELECT * FROM activity_preset WHERE archived = 0 AND autoLog = 1")
    suspend fun autoPresets(): List<ActivityPreset>

    @Insert suspend fun insertEntry(entry: ActivityEntry): Long
    @Update suspend fun updateEntry(entry: ActivityEntry)
    @Delete suspend fun deleteEntry(entry: ActivityEntry)

    @Query("SELECT * FROM activity_entry WHERE epochDay = :day ORDER BY timestamp")
    fun observeDay(day: Long): Flow<List<ActivityEntry>>

    @Query("SELECT COALESCE(SUM(kcal), 0) FROM activity_entry WHERE epochDay = :day")
    fun observeKcalForDay(day: Long): Flow<Double>

    /** Daily activity totals for history: one row per day that has activities. */
    @Query("SELECT epochDay AS day, SUM(kcal) AS kcal FROM activity_entry WHERE epochDay BETWEEN :fromDay AND :toDay GROUP BY epochDay ORDER BY epochDay")
    fun observeDailyKcal(fromDay: Long, toDay: Long): Flow<List<DayKcal>>

    /** True if a preset was already logged on a day, so auto-logging never duplicates. */
    @Query("SELECT EXISTS(SELECT 1 FROM activity_entry WHERE presetId = :presetId AND epochDay = :day)")
    suspend fun presetLoggedOn(presetId: Long, day: Long): Boolean

    // Backup
    @Query("SELECT * FROM activity_preset ORDER BY id") suspend fun allPresets(): List<ActivityPreset>
    @Query("SELECT * FROM activity_entry ORDER BY id") suspend fun allEntries(): List<ActivityEntry>
    @Insert suspend fun insertAllPresets(presets: List<ActivityPreset>)
    @Insert suspend fun insertAllEntries(entries: List<ActivityEntry>)
    @Query("DELETE FROM activity_entry") suspend fun clearEntries()

    // Band workouts (Health Connect)
    @Query("SELECT * FROM activity_entry WHERE externalId = :id LIMIT 1")
    suspend fun byExternalId(id: String): ActivityEntry?
    @Query("SELECT * FROM activity_entry WHERE epochDay = :day ORDER BY timestamp")
    suspend fun observeDayOnce(day: Long): List<ActivityEntry>
    @Query("SELECT externalId FROM activity_entry WHERE externalId IS NOT NULL")
    suspend fun importedIds(): List<String>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun dismiss(d: DismissedWorkout)
    @Query("SELECT externalId FROM dismissed_workout") suspend fun dismissedIds(): List<String>
    @Query("DELETE FROM dismissed_workout WHERE externalId = :id") suspend fun undismiss(id: String)
    @Query("SELECT * FROM dismissed_workout ORDER BY externalId") suspend fun allDismissed(): List<DismissedWorkout>
    @Insert suspend fun insertAllDismissed(items: List<DismissedWorkout>)
    @Query("DELETE FROM dismissed_workout") suspend fun clearDismissed()
    @Query("DELETE FROM activity_preset") suspend fun clearPresets()
}

data class DayKcal(val day: Long, val kcal: Double)

/** Waist measurements and resting heart rates. */
@Dao
interface BodyDao {
    @Insert suspend fun insertWaist(entry: WaistEntry): Long
    @Update suspend fun updateWaist(entry: WaistEntry)
    @Delete suspend fun deleteWaist(entry: WaistEntry)
    @Query("SELECT * FROM waist_entry ORDER BY timestamp DESC")
    fun observeWaists(): Flow<List<WaistEntry>>

    @Insert suspend fun insertHeartRate(entry: RestingHeartRate): Long
    @Update suspend fun updateHeartRate(entry: RestingHeartRate)
    @Delete suspend fun deleteHeartRate(entry: RestingHeartRate)
    @Query("SELECT * FROM resting_hr_entry ORDER BY timestamp DESC")
    fun observeHeartRates(): Flow<List<RestingHeartRate>>
    @Query("SELECT * FROM resting_hr_entry WHERE externalId = :id LIMIT 1")
    suspend fun heartRateByExternalId(id: String): RestingHeartRate?

    // Band readings you deleted, so they aren't added again (shared with band workouts).
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun dismiss(d: DismissedWorkout)
    @Query("SELECT externalId FROM dismissed_workout") suspend fun dismissedIds(): List<String>
    @Query("DELETE FROM dismissed_workout WHERE externalId = :id") suspend fun undismiss(id: String)

    // Backup
    @Query("SELECT * FROM waist_entry ORDER BY id") suspend fun allWaists(): List<WaistEntry>
    @Query("SELECT * FROM resting_hr_entry ORDER BY id") suspend fun allHeartRates(): List<RestingHeartRate>
    @Insert suspend fun insertAllWaists(entries: List<WaistEntry>)
    @Insert suspend fun insertAllHeartRates(entries: List<RestingHeartRate>)
    @Query("DELETE FROM waist_entry") suspend fun clearWaists()
    @Query("DELETE FROM resting_hr_entry") suspend fun clearHeartRates()
}

/** Notes of how you felt. */
@Dao
interface FeelingDao {
    @Insert suspend fun insert(entry: FeelingEntry): Long
    @Update suspend fun update(entry: FeelingEntry)
    @Delete suspend fun delete(entry: FeelingEntry)

    @Query("SELECT * FROM feeling_entry WHERE epochDay = :day ORDER BY timestamp, id")
    fun observeDay(day: Long): Flow<List<FeelingEntry>>

    /** The days with an entry. */
    @Query("SELECT DISTINCT epochDay FROM feeling_entry")
    fun observeDays(): Flow<List<Long>>

    // Backup
    @Query("SELECT * FROM feeling_entry ORDER BY id") suspend fun all(): List<FeelingEntry>
    @Insert suspend fun insertAll(entries: List<FeelingEntry>)
    @Query("DELETE FROM feeling_entry") suspend fun clear()
}
