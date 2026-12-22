package app.mealtracker.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealItem
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.Sex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import app.mealtracker.backup.MirrorResult
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {
    @get:Rule val tmp = TemporaryFolder()

    /** One "phone": its own database, settings and photo folder. */
    private inner class Phone(name: String) {
        val db: MealTrackerDatabase = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java,
        ).allowMainThreadQueries().build()
        val root: File = tmp.newFolder(name)
        val settings = SettingsRepository.fromFile(File(root, "settings.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        val photoDir = File(root, "photos").apply { mkdirs() }
        val backup = BackupManager(
            db, settings, photoDir, appVersion = "0.1.9", schemaVersion = 2,
            now = { OffsetDateTime.of(2026, 12, 14, 20, 0, 0, 0, ZoneOffset.UTC) },
        )
    }

    private lateinit var old: Phone
    private lateinit var new: Phone
    private lateinit var usb: File

    private val settings = Settings(
        profile = Profile(Sex.FEMALE, LocalDate.of(1980, 5, 1), 165.0),
        goal = Goal(startWeightKg = 70.0, startDate = LocalDate.of(2026, 12, 1), targetWeightKg = 64.0),
        aiApp = AiApp.CHATGPT,
        onboardingComplete = true,
    )

    @Before fun setUp() = runBlocking {
        old = Phone("old")
        new = Phone("new")
        usb = tmp.newFolder("usb")

        old.settings.replace(settings)
        old.db.weightDao().insertAll(listOf(WeightEntry(epochDay = 20435, timestamp = 1, weightKg = 70.0), WeightEntry(epochDay = 20436, timestamp = 2, weightKg = 69.6)))
        File(old.photoDir, "meal-a.jpg").writeBytes(byteArrayOf(9, 8, 7))
        File(old.photoDir, "orphan.jpg").writeBytes(byteArrayOf(1))  // not referenced by any meal
        val mealId = old.db.mealDao().insertWithItems(
            Meal(epochDay = 20436, timestamp = 3, name = "Curry", photoFile = "meal-a.jpg", totalKcal = 535.0, source = MealSource.CLAUDE, rawReply = "{...}"),
            listOf(MealItem(name = "curry", grams = 252.0, kcal = 340.0), MealItem(name = "rice", kcal = 195.0)),
        )
        old.db.mealDao().insertWithItems(Meal(epochDay = 20436, timestamp = 4, name = "Banana", totalKcal = 105.0, source = MealSource.MANUAL), emptyList())
        val presetId = old.db.activityDao().insertPreset(ActivityPreset(name = "Cycle to work", met = 6.8, minutes = 25, daysMask = 0b11111, autoLog = true))
        old.db.activityDao().insertEntry(
            ActivityEntry(epochDay = 20436, timestamp = 5, description = "Cycle to work", met = 6.8, minutes = 25, kcal = 170.0, presetId = presetId, source = ActivitySource.PRESET_AUTO),
        )
        old.db.activityDao().dismiss(app.mealtracker.data.db.DismissedWorkout("hc-123", 9))
        old.db.bodyDao().insertWaist(app.mealtracker.data.db.WaistEntry(epochDay = 20436, timestamp = 6, waistCm = 84.5))
        old.db.bodyDao().insertHeartRate(
            app.mealtracker.data.db.RestingHeartRate(
                epochDay = 20436, timestamp = 7, bpm = 61,
                source = app.mealtracker.data.db.HeartRateSource.BAND, externalId = "rhr:2026-12-14",
            ),
        )
        old.db.feelingDao().insert(app.mealtracker.data.db.FeelingEntry(epochDay = 20436, timestamp = 8, physical = "Bloated", mental = "Calm"))
        assertTrue(mealId > 0)
    }

    @After fun tearDown() { old.db.close(); new.db.close() }

    @Test fun exportThenRestoreOnAnotherPhone() = runBlocking {
        val (name, counts) = old.backup.export(FileFolder(usb))
        assertEquals("MealTracker-backup-2026-12-14", name)
        assertEquals(BackupCounts(weights = 2, meals = 2, mealItems = 2, activityPresets = 1, activityEntries = 1, photos = 1, waists = 1, restingHeartRates = 1, feelings = 1), counts)
        val dir = File(usb, name)
        assertEquals(setOf("manifest.json", "data.json", "settings.json", "photos"), dir.list()!!.toSet())
        assertEquals(listOf("meal-a.jpg"), File(dir, "photos").list()!!.toList())
        assertTrue(File(dir, "manifest.json").readText().contains("\"appVersion\": \"0.1.9\""))

        // The new phone has its own leftovers, which the restore replaces.
        new.db.weightDao().insertAll(listOf(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 99.0)))
        File(new.photoDir, "stale.jpg").writeBytes(byteArrayOf(0))

        val found = new.backup.inspect(FileFolder(usb)) as Inspection.Found  // parent folder picked
        assertEquals(name, found.folder.name)
        val restored = new.backup.restore(found)
        assertEquals(counts, restored)

        assertEquals(old.db.weightDao().all(), new.db.weightDao().all())
        assertEquals(old.db.mealDao().allMeals(), new.db.mealDao().allMeals())
        assertEquals(old.db.mealDao().allItems(), new.db.mealDao().allItems())
        assertEquals(old.db.activityDao().allPresets(), new.db.activityDao().allPresets())
        assertEquals(old.db.activityDao().allEntries(), new.db.activityDao().allEntries())
        assertEquals(listOf("hc-123"), new.db.activityDao().dismissedIds())
        assertEquals(old.db.bodyDao().allWaists(), new.db.bodyDao().allWaists())
        assertEquals(old.db.bodyDao().allHeartRates(), new.db.bodyDao().allHeartRates())
        assertEquals(old.db.feelingDao().all(), new.db.feelingDao().all())
        assertEquals(settings, new.settings.current())
        assertEquals(listOf("meal-a.jpg"), new.photoDir.list()!!.toList())
        assertTrue(File(new.photoDir, "meal-a.jpg").readBytes().contentEquals(byteArrayOf(9, 8, 7)))
        assertFalse(File(new.photoDir.parentFile, "photos-restoring").exists())
    }

    @Test fun secondBackupSameDayGetsNewFolder() = runBlocking {
        assertEquals("MealTracker-backup-2026-12-14", old.backup.export(FileFolder(usb)).first)
        assertEquals("MealTracker-backup-2026-12-14-2", old.backup.export(FileFolder(usb)).first)
        // The newest is chosen when the parent folder is picked.
        assertEquals("MealTracker-backup-2026-12-14-2", (old.backup.inspect(FileFolder(usb)) as Inspection.Found).folder.name)
    }

    @Test fun problemsAreReported() = runBlocking {
        assertTrue((new.backup.inspect(FileFolder(usb)) as Inspection.Problem).message.startsWith("No Meal Tracker backup"))

        val (name, _) = old.backup.export(FileFolder(usb))
        val dir = File(usb, name)
        val manifest = File(dir, "manifest.json")
        manifest.writeText(manifest.readText().replace("\"schemaVersion\": 2", "\"schemaVersion\": 3"))
        assertTrue((new.backup.inspect(FileFolder(dir)) as Inspection.Problem).message.contains("newer Meal Tracker"))

        manifest.writeText("not json")
        assertTrue((new.backup.inspect(FileFolder(dir)) as Inspection.Problem).message.contains("can't be read"))
    }

    @Test fun version1BackupStillRestores() = runBlocking {
        // A backup from v0.1.6–v0.1.8 (schema 1): no externalId, no dismissedWorkouts.
        val (name, _) = old.backup.export(FileFolder(usb))
        val dir = File(usb, name)
        val manifest = File(dir, "manifest.json")
        manifest.writeText(manifest.readText().replace("\"schemaVersion\": 2", "\"schemaVersion\": 1"))
        val data = File(dir, "data.json")
        data.writeText(
            data.readText().replace(Regex(",\\s*\"externalId\": null"), "")
                .replace(Regex(",\\s*\"dismissedWorkouts\": \\[[^\\]]*\\]"), ""),
        )
        assertFalse(data.readText().contains("dismissedWorkouts"))
        val restored = new.backup.restore(new.backup.inspect(FileFolder(dir)) as Inspection.Found)
        assertEquals(1, restored.activityEntries)
        assertTrue(new.db.activityDao().dismissedIds().isEmpty())
    }

    @Test fun backupWithoutFeelingsStillRestores() = runBlocking {
        // A backup from v0.1.14–v0.2.0 (schema 3): no feelings.
        val (name, _) = old.backup.export(FileFolder(usb))
        val dir = File(usb, name)
        val manifest = File(dir, "manifest.json")
        manifest.writeText(manifest.readText().replace("\"schemaVersion\": 2", "\"schemaVersion\": 3").replace(Regex(",\\s*\"feelings\": 1"), ""))
        val data = File(dir, "data.json")
        data.writeText(data.readText().replace(Regex(",\\s*\"feelings\": \\[[^\\]]*\\]"), ""))
        assertFalse(data.readText().contains("feelings") || manifest.readText().contains("feelings"))

        val current = BackupManager(new.db, new.settings, new.photoDir)
        val restored = current.restore(current.inspect(FileFolder(dir)) as Inspection.Found)
        assertEquals(2, restored.meals)
        assertEquals(1, restored.waists)
        assertEquals(0, restored.feelings)
        assertTrue(new.db.feelingDao().all().isEmpty())
    }

    @Test fun brokenDataLeavesPhoneUnchanged() = runBlocking {
        val (name, _) = old.backup.export(FileFolder(usb))
        val dir = File(usb, name)
        new.db.weightDao().insertAll(listOf(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 99.0)))
        File(new.photoDir, "keep.jpg").writeBytes(byteArrayOf(5))
        // A meal item pointing at a meal that isn't in the backup.
        val data = File(dir, "data.json")
        data.writeText(data.readText().replace("\"mealId\": 1", "\"mealId\": 999"))

        val found = new.backup.inspect(FileFolder(dir)) as Inspection.Found
        assertTrue(runCatching { new.backup.restore(found) }.isFailure)
        assertEquals(99.0, new.db.weightDao().all().single().weightKg, 0.0)
        assertEquals(listOf("keep.jpg"), new.photoDir.list()!!.toList())
    }

    @Test fun mirrorUpdatesInPlaceAndTidiesPhotos() = runBlocking {
        val first = old.backup.mirror(FileFolder(usb), "phone-1") as MirrorResult.Done
        assertEquals(2, first.counts.meals)
        val latest = File(usb, BackupManager.LATEST)
        assertTrue(File(latest, "photos/meal-a.jpg").isFile)
        assertFalse(File(latest, "photos/orphan.jpg").exists())

        // Delete the curry (and its photo), add a weigh-in: the same folder is updated.
        old.db.mealDao().allMeals().first { it.name == "Curry" }.let { old.db.mealDao().deleteMeal(it) }
        old.db.weightDao().insert(WeightEntry(epochDay = 20437, timestamp = 6, weightKg = 69.4))
        val second = old.backup.mirror(FileFolder(usb), "phone-1") as MirrorResult.Done
        assertEquals(1, second.counts.meals)
        assertEquals(3, second.counts.weights)
        assertEquals(listOf(BackupManager.LATEST), usb.list()!!.toList())
        assertFalse(File(latest, "photos/meal-a.jpg").exists())
        assertEquals("phone-1", old.backup.latestIn(FileFolder(usb))!!.source)

        // And it restores like any other backup.
        val found = new.backup.inspect(FileFolder(usb)) as Inspection.Found
        assertEquals(BackupManager.LATEST, found.folder.name)
        assertEquals(3, new.backup.restore(found).weights)
    }

    @Test fun mirrorLeavesAnotherInstallsBackupAlone() = runBlocking {
        old.backup.mirror(FileFolder(usb), "phone-1")
        // A fresh install (nothing in it) pointed at the same folder must not wipe it.
        val r = new.backup.mirror(FileFolder(usb), "phone-2")
        assertTrue(r is MirrorResult.Foreign)
        assertEquals(2, new.backup.latestIn(FileFolder(usb))!!.counts.meals)

        val forced = new.backup.mirror(FileFolder(usb), "phone-2", force = true) as MirrorResult.Done
        assertEquals(0, forced.counts.meals)
    }
}
