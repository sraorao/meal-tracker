package app.mealtracker.ui.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.backup.BackupCounts
import app.mealtracker.backup.BackupManager
import app.mealtracker.backup.FileFolder
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var vm: BackupViewModel

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        val settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        vm = BackupViewModel(BackupManager(db, settings, tmp.newFolder("photos"), appVersion = "0.1.6"))
        runBlocking { db.weightDao().insertAll(listOf(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))) }
    }

    @After fun tearDown() = db.close()

    @Test fun backUpThenRestoreWithConfirmation() {
        val usb = FileFolder(tmp.newFolder("usb"))
        vm.export(usb)
        waitForMain { !vm.busy && vm.message != null }
        assertFalse(vm.isError)
        assertTrue(vm.message!!.contains("0 meals, 1 weight, 0 activities"))

        runBlocking { db.weightDao().clear() }
        vm.inspect(usb)
        waitForMain { vm.pending != null }
        assertEquals(1, vm.pending!!.manifest.counts.weights)
        assertEquals(0, runBlocking { db.weightDao().all() }.size)  // nothing restored until confirmed

        vm.restore()
        waitForMain { !vm.busy && vm.message?.startsWith("Restored") == true }
        assertNull(vm.pending)
        assertEquals(70.0, runBlocking { db.weightDao().all() }.single().weightKg, 0.0)
    }

    @Test fun wrongFolderIsExplained() {
        vm.inspect(FileFolder(tmp.newFolder("Downloads")))
        waitForMain { !vm.busy && vm.message != null }
        assertTrue(vm.isError)
        assertNull(vm.pending)
        assertTrue(vm.message!!.contains("No Meal Tracker backup in \"Downloads\""))
    }

    @Test fun descriptions() {
        assertEquals(
            "2 meals, 1 weight, 1 activity, 2 default activities, 0 photos",
            BackupViewModel.describe(BackupCounts(weights = 1, meals = 2, mealItems = 3, activityPresets = 2, activityEntries = 1, photos = 0)),
        )
        assertEquals("14 Dec 2026, 20:00", BackupViewModel.whenMade("2026-12-14T20:00Z"))
    }
}
