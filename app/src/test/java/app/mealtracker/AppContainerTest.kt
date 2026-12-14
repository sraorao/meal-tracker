package app.mealtracker

import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.AiApp
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Smoke test: the real Application builds its container, database and settings store. */
@RunWith(RobolectricTestRunner::class)
@Config(application = MealTrackerApp::class)
class AppContainerTest {
    @Test fun containerWiresUp() = runTest {
        val app = ApplicationProvider.getApplicationContext<MealTrackerApp>()
        val c = app.container
        c.database.weightDao().insert(WeightEntry(epochDay = 1, timestamp = 1, weightKg = 70.0))
        assertEquals(70.0, c.database.weightDao().latest()!!.weightKg, 0.001)
        c.settings.update { it.copy(aiApp = AiApp.CHATGPT) }
        assertEquals(AiApp.CHATGPT, c.settings.current().aiApp)
        assertTrue(c.photoDir.isDirectory)
        c.database.close()
    }
}
