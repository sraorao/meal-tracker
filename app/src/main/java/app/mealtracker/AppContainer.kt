package app.mealtracker

import android.content.Context
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.activity.ActivityTextParser
import app.mealtracker.ai.AiSharer
import app.mealtracker.ai.ReplyInbox
import app.mealtracker.backup.BackupManager
import app.mealtracker.health.HealthConnectSource
import app.mealtracker.health.HealthSource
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

    /** Bundled Compendium activity table; read once, on first use. */
    val activityCatalog: ActivityCatalog by lazy {
        appContext.assets.open(ActivityCatalog.ASSET).bufferedReader().use { ActivityCatalog.parse(it.readText()) }
    }
    val activityParser: ActivityTextParser by lazy { ActivityTextParser(activityCatalog) }
    val activityLogger: ActivityLogger by lazy {
        ActivityLogger(database.activityDao(), database.weightDao(), settings)
    }

    /** Private folder for meal photos; never visible to other apps except via FileProvider. */
    val photoDir: File by lazy { File(appContext.filesDir, "photos").apply { mkdirs() } }

    /** Sending meals to the AI apps, and the clipboard. */
    val aiSharer: AiSharer by lazy { AiSharer(appContext) }

    /** AI replies shared back into the app. */
    val replyInbox = ReplyInbox()

    /** Single-folder backup and restore. */
    val backup: BackupManager by lazy { BackupManager(database, settings, photoDir) }

    /** Keeps a copy of everything in a folder the user chose, updated after every change. */
    val autoBackup: app.mealtracker.backup.AutoBackup by lazy {
        val resolver = appContext.contentResolver
        val rw = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        app.mealtracker.backup.AutoBackup(
            database, settings, backup,
            prefs = appContext.getSharedPreferences(app.mealtracker.backup.AutoBackup.PREFS, Context.MODE_PRIVATE),
            scope = appScope,
            open = { uri ->
                val u = android.net.Uri.parse(uri)
                // Only usable while the folder permission is still held.
                if (resolver.persistedUriPermissions.none { it.uri == u && it.isWritePermission }) null
                else runCatching { app.mealtracker.backup.DocFolder.fromTree(appContext, u) }.getOrNull()
            },
            describe = { uri ->
                runCatching {
                    android.provider.DocumentsContract.getTreeDocumentId(android.net.Uri.parse(uri))
                        .let { id -> id.substringAfter(':').ifBlank { id } }
                }.getOrDefault(uri)
            },
            keepAccess = { uri, keep ->
                runCatching {
                    val u = android.net.Uri.parse(uri)
                    if (keep) resolver.takePersistableUriPermission(u, rw) else resolver.releasePersistableUriPermission(u, rw)
                }
            },
        )
    }

    /** Read-only Health Connect access, for band workouts. */
    val health: HealthSource by lazy { HealthConnectSource(appContext) }

    val heartRateSync by lazy { app.mealtracker.health.HeartRateSync(health, database.bodyDao()) }

    val stepSync by lazy {
        app.mealtracker.health.StepSync(health, database.activityDao(), activityLogger, settings)
    }
}
