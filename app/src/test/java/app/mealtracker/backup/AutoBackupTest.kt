package app.mealtracker.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AutoBackupTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: MealTrackerDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var auto: AutoBackup
    private lateinit var manager: BackupManager
    private lateinit var settings: SettingsRepository
    private val access = mutableSetOf<String>()

    /** "Folder locations" here are plain directory paths. */
    private fun make(prefsName: String = "auto-test", delayMs: Long = 200): AutoBackup = AutoBackup(
        db, settings, manager,
        prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
        scope = scope,
        open = { path -> File(path).takeIf { it.isDirectory && path in access }?.let(::FileFolder) },
        describe = { File(it).name },
        keepAccess = { path, keep -> if (keep) access += path else access -= path },
        delayMs = delayMs,
    )

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("timed out")
            Thread.sleep(20)
        }
    }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, MealTrackerDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> System.err.println("AUTOBACKUP-ERR " + e.stackTraceToString().take(1500)) })
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), scope)
        manager = BackupManager(db, settings, tmp.newFolder("photos"))
        auto = make()
    }

    @After fun tearDown() { scope.cancel(); db.close() }

    private fun latest(dir: File) = File(dir, BackupManager.LATEST)
    private fun weightsIn(dir: File) = runBlocking { manager.latestIn(FileFolder(dir))?.counts?.weights }

    @Test fun backsUpAfterEveryEntry() = runBlocking {
        val a = tmp.newFolder("Documents")
        auto.choose(a.path)
        assertEquals(0, weightsIn(a))
        assertEquals("Documents", auto.status.value.label)

        auto.start()
        db.weightDao().insert(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))
        waitFor { weightsIn(a) == 1 }
        db.weightDao().insert(WeightEntry(epochDay = 2, timestamp = 2, weightKg = 69.8))
        waitFor { weightsIn(a) == 2 }
        assertNull(auto.status.value.lastError)
        assertNotNull(auto.status.value.lastBackupAt)
    }

    @Test fun changingTheFolderMovesTheBackup() = runBlocking {
        val a = tmp.newFolder("A")
        val b = tmp.newFolder("B")
        db.weightDao().insert(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))
        auto.choose(a.path)
        assertTrue(latest(a).isDirectory)

        auto.choose(b.path)
        assertEquals(1, weightsIn(b))
        assertFalse(latest(a).exists())          // moved, not copied
        assertEquals(setOf(b.path), access)       // the old folder's permission is given up
        assertEquals(b.path, auto.status.value.location)
    }

    @Test fun freshInstallAsksBeforeReplacingAnotherBackup() = runBlocking {
        val a = tmp.newFolder("A")
        db.weightDao().insert(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))
        auto.choose(a.path)

        // Another install (its own id) with no data yet picks the same folder.
        db.weightDao().clear()
        val other = make(prefsName = "other-install")
        other.choose(a.path)
        assertNotNull(other.status.value.conflict)
        assertNull(other.status.value.location)
        assertEquals(1, weightsIn(a))             // untouched

        other.resolveConflict(replace = false)
        assertNull(other.status.value.conflict)
        assertEquals(1, weightsIn(a))

        other.choose(a.path)
        other.resolveConflict(replace = true)
        assertEquals(0, weightsIn(a))
        assertEquals(a.path, other.status.value.location)
    }

    @Test fun afterRestoringTheSameFolderCarriesOn() = runBlocking {
        val a = tmp.newFolder("A")
        auto.choose(a.path)
        val restored = manager.latestIn(FileFolder(a))!!

        val other = make(prefsName = "new-phone")
        other.adopt(restored.source)               // as after Restore
        other.choose(a.path)
        assertNull(other.status.value.conflict)
        assertEquals(a.path, other.status.value.location)
    }

    @Test fun lostFolderAccessIsReported() = runBlocking {
        val a = tmp.newFolder("A")
        auto.choose(a.path)
        access.clear()
        auto.runNow()
        assertTrue(auto.status.value.lastError!!.contains("Choose it again"))

        auto.turnOff()
        assertNull(auto.status.value.location)
    }
}
