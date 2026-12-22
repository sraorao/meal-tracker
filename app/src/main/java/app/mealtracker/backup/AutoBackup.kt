package app.mealtracker.backup

import android.content.SharedPreferences
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class AutoBackupStatus(
    /** Where the automatic backup goes (a folder URI), or null if it's off. */
    val location: String? = null,
    /** The folder as a person would describe it, e.g. "Download/Backups". */
    val label: String? = null,
    val lastBackupAt: Long? = null,
    val lastCounts: BackupCounts? = null,
    val lastError: String? = null,
    val running: Boolean = false,
    /** A folder that already holds another install's automatic backup, waiting for a decision. */
    val conflict: Conflict? = null,
) {
    data class Conflict(val location: String, val label: String, val manifest: BackupManifest)
}

/**
 * Keeps an up-to-date copy of everything in one folder the user picked once
 * ([BackupManager.LATEST] inside it), refreshed a few seconds after any change to the records
 * or settings.
 *
 * Where the folder is and this install's id are kept in [prefs] rather than in the backed-up
 * settings: a folder permission only works on the phone that granted it. The id stops a fresh
 * install (with nothing in it yet) overwriting a backup made by another install.
 */
class AutoBackup(
    private val db: MealTrackerDatabase,
    private val settings: SettingsRepository,
    private val manager: BackupManager,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    /** Opens a folder location; null if it can no longer be used (e.g. permission gone). */
    private val open: (String) -> BackupFolder?,
    private val describe: (String) -> String,
    /** Keep (true) or give up (false) the app's access to a folder location. */
    private val keepAccess: (String, Boolean) -> Unit = { _, _ -> },
    private val now: () -> Long = System::currentTimeMillis,
    private val delayMs: Long = 3_000,
) {
    private val lock = Mutex()
    private var started = false
    private val _status = MutableStateFlow(load())
    val status: StateFlow<AutoBackupStatus> = _status.asStateFlow()

    /** This install's id, written into its backups' manifests. */
    val source: String
        get() = prefs.getString(KEY_SOURCE, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_SOURCE, it).apply()
        }

    private fun load() = AutoBackupStatus(
        location = prefs.getString(KEY_LOCATION, null),
        label = prefs.getString(KEY_LOCATION, null)?.let(describe),
        lastBackupAt = prefs.getLong(KEY_LAST, 0).takeIf { it > 0 },
        lastError = prefs.getString(KEY_ERROR, null),
    )

    /** Backs up after every change (and once at start). Call once, from the app's start-up. */
    @OptIn(FlowPreview::class)
    fun start() {
        if (started) return
        started = true
        scope.launch {
            merge(
                db.invalidationTracker.createFlow(*TABLES).map { },
                settings.settings.map { },
            ).debounce(delayMs)
                // A failure is shown on the Backup screen; it must never take the app down.
                .catch { e -> _status.update { it.copy(running = false, lastError = "Automatic backup stopped: ${e.message}") } }
                .collect { runCatching { runNow() } }
        }
    }

    /** Brings the backup up to date now; does nothing if no folder has been chosen. */
    suspend fun runNow() = lock.withLock {
        val location = _status.value.location ?: return@withLock
        backUpTo(location, force = false)
    }

    private suspend fun backUpTo(location: String, force: Boolean): Boolean {
        _status.update { it.copy(running = true) }
        val result = runCatching {
            val folder = open(location) ?: error("Meal Tracker can no longer use that folder. Choose it again.")
            manager.mirror(folder, source, force)
        }
        val error = when (val r = result.getOrNull()) {
            is MirrorResult.Done -> null
            is MirrorResult.Foreign -> "That folder holds a backup from another install of Meal Tracker; it was left alone."
            null -> result.exceptionOrNull()?.message ?: "The backup failed."
        }
        val counts = (result.getOrNull() as? MirrorResult.Done)?.counts
        prefs.edit().apply {
            if (counts != null) putLong(KEY_LAST, now())
            if (error == null) remove(KEY_ERROR) else putString(KEY_ERROR, error)
        }.apply()
        _status.update {
            it.copy(
                running = false, lastError = error,
                lastBackupAt = if (counts != null) now() else it.lastBackupAt,
                lastCounts = counts ?: it.lastCounts,
            )
        }
        return counts != null
    }

    /**
     * Sets (or changes) the folder. The backup is written there first; only then is the one in
     * the old folder deleted, so there is always a complete copy somewhere. If the new folder
     * already has another install's backup, nothing happens until [resolveConflict].
     */
    suspend fun choose(location: String) = lock.withLock {
        keepAccess(location, true)
        val folder = open(location)
        val existing = folder?.let { runCatching { manager.latestIn(it) }.getOrNull() }
        if (existing != null && existing.source != source) {
            _status.update { it.copy(conflict = AutoBackupStatus.Conflict(location, describe(location), existing)) }
            return@withLock
        }
        switchTo(location, force = false)
    }

    /** After a conflict: [replace] overwrites the other backup with this phone's data; otherwise cancel. */
    suspend fun resolveConflict(replace: Boolean) = lock.withLock {
        val c = _status.value.conflict ?: return@withLock
        _status.update { it.copy(conflict = null) }
        if (replace) switchTo(c.location, force = true)
        else if (c.location != _status.value.location) keepAccess(c.location, false)
    }

    private suspend fun switchTo(location: String, force: Boolean) {
        val old = _status.value.location
        if (!backUpTo(location, force)) {
            if (location != old) keepAccess(location, false)
            return
        }
        prefs.edit().putString(KEY_LOCATION, location).apply()
        _status.update { it.copy(location = location, label = describe(location)) }
        if (old != null && old != location) {
            // Remove the copy in the old folder, but only if it's ours.
            runCatching {
                open(old)?.let { f ->
                    if (manager.latestIn(f)?.source == source) f.delete(BackupManager.LATEST)
                }
            }
            keepAccess(old, false)
        }
    }

    /** Stops automatic backup. The last backup stays where it is. */
    suspend fun turnOff() = lock.withLock {
        val old = _status.value.location ?: return@withLock
        prefs.edit().remove(KEY_LOCATION).remove(KEY_ERROR).apply()
        keepAccess(old, false)
        _status.update { AutoBackupStatus(lastBackupAt = it.lastBackupAt) }
    }

    /**
     * After restoring a backup, carry on as the install that made it, so its automatic backup
     * folder can be used again without a warning.
     */
    suspend fun adopt(restoredSource: String?) = lock.withLock {
        if (restoredSource == null || restoredSource == source) return@withLock
        val previous = source
        prefs.edit().putString(KEY_SOURCE, restoredSource).apply()
        // The current automatic backup was this install's: bring it up to date under the new id.
        val location = _status.value.location ?: return@withLock
        val ours = runCatching { open(location)?.let { manager.latestIn(it) }?.source == previous }.getOrDefault(false)
        if (ours) backUpTo(location, force = true)
    }

    companion object {
        const val PREFS = "auto_backup"
        private const val KEY_LOCATION = "location"
        private const val KEY_SOURCE = "source"
        private const val KEY_LAST = "lastBackupAt"
        private const val KEY_ERROR = "lastError"
        private val TABLES = arrayOf("weight_entry", "meal", "meal_item", "activity_preset", "activity_entry", "dismissed_workout",
            "waist_entry", "resting_hr_entry", "feeling_entry",
        )
    }
}
