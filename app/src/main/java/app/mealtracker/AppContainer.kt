package app.mealtracker

import android.content.Context
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Manual dependency injection: one instance per process, created by [MealTrackerApp]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Lives as long as the process; used for DataStore and background writes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: MealTrackerDatabase by lazy { MealTrackerDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository.create(appContext, appScope) }

    /** Private folder for meal photos; never visible to other apps except via FileProvider. */
    val photoDir: File by lazy { File(appContext.filesDir, "photos").apply { mkdirs() } }
}
