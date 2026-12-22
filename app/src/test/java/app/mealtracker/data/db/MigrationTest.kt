package app.mealtracker.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Upgrading an old database (version 1: v0.1.0–v0.1.8; 3: up to v0.2.0) keeps its data. It is built
 * from the committed schema file, then opened by the app's Room setup, which runs the upgrade
 * and checks the result matches the current schema.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun createVersion(version: Int, file: File) {
        val schema = Json.parseToJsonElement(
            File("schemas/app.mealtracker.data.db.MealTrackerDatabase/$version.json").readText(),
        ).jsonObject["database"]!!.jsonObject
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        for (entity in schema["entities"]!!.jsonArray) {
            val e = entity.jsonObject
            val table = e["tableName"]!!.jsonPrimitive.content
            db.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            e["indices"]?.jsonArray?.forEach { i ->
                db.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
        }
        schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.execSQL(
            "INSERT INTO activity_entry (id, epochDay, timestamp, description, met, minutes, kcal, presetId, source) " +
                "VALUES (1, 20436, 5, 'Walking, brisk', 4.8, 40, 177.0, NULL, 'MANUAL')",
        )
        db.execSQL("INSERT INTO weight_entry (id, epochDay, timestamp, weightKg, note) VALUES (1, 20436, 1, 70.0, NULL)")
        db.version = version
        db.close()
    }

    @Test fun version1UpgradesKeepingDataAndAddsNewTables() = runBlocking {
        val file = context.getDatabasePath("migrate.db").also { it.parentFile!!.mkdirs(); it.delete() }
        createVersion(1, file)

        val db = Room.databaseBuilder(context, MealTrackerDatabase::class.java, file.absolutePath)
            .allowMainThreadQueries().build()
        val entry = db.activityDao().allEntries().single()
        assertEquals("Walking, brisk", entry.description)
        assertNull(entry.externalId)
        assertEquals(70.0, db.weightDao().latest()!!.weightKg, 0.0)
        db.activityDao().dismiss(DismissedWorkout("abc", 1))
        assertEquals(listOf("abc"), db.activityDao().dismissedIds())
        // 2 -> 3: waist and resting heart rate tables.
        db.bodyDao().insertWaist(WaistEntry(epochDay = 20436, timestamp = 2, waistCm = 90.0))
        db.bodyDao().insertHeartRate(RestingHeartRate(epochDay = 20436, timestamp = 3, bpm = 60))
        assertEquals(90.0, db.bodyDao().allWaists().single().waistCm, 0.0)
        assertEquals(60, db.bodyDao().allHeartRates().single().bpm)
        // 3 -> 4: feelings.
        db.feelingDao().insert(FeelingEntry(epochDay = 20436, timestamp = 4, physical = "Bloated"))
        assertEquals("Bloated", db.feelingDao().all().single().physical)
        assertEquals(4, db.openHelper.readableDatabase.version)
        db.close()
    }

    @Test fun version3UpgradesKeepingDataAndAddsFeelings() = runBlocking {
        val file = context.getDatabasePath("migrate3.db").also { it.parentFile!!.mkdirs(); it.delete() }
        createVersion(3, file)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("INSERT INTO waist_entry (id, epochDay, timestamp, waistCm, note) VALUES (1, 20436, 2, 90.0, NULL)")
        }

        val db = Room.databaseBuilder(context, MealTrackerDatabase::class.java, file.absolutePath)
            .allowMainThreadQueries().build()
        assertEquals(70.0, db.weightDao().latest()!!.weightKg, 0.0)
        assertEquals("Walking, brisk", db.activityDao().allEntries().single().description)
        assertEquals(90.0, db.bodyDao().allWaists().single().waistCm, 0.0)
        assertEquals(emptyList<FeelingEntry>(), db.feelingDao().all())
        db.feelingDao().insert(FeelingEntry(epochDay = 20436, timestamp = 4, mental = "Calm"))
        assertEquals("Calm", db.feelingDao().all().single().mental)
        db.close()
    }
}
