package app.mealtracker.backup

import androidx.room.withTransaction
import app.mealtracker.BuildInfo
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.data.db.FeelingEntry
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealItem
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.WaistEntry
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsJson
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.IOException
import java.time.OffsetDateTime

@Serializable
data class BackupCounts(
    val weights: Int,
    val meals: Int,
    val mealItems: Int,
    val activityPresets: Int,
    val activityEntries: Int,
    val photos: Int,
    /** Since schema 3. */
    val waists: Int = 0,
    val restingHeartRates: Int = 0,
    /** Since schema 4. */
    val feelings: Int = 0,
)

/** manifest.json: written last, so a backup without one is incomplete. */
@Serializable
data class BackupManifest(
    val app: String = BackupManager.APP_ID,
    val formatVersion: Int = BackupManager.FORMAT_VERSION,
    val appVersion: String,
    val schemaVersion: Int,
    val exportedAt: String,
    val counts: BackupCounts,
    /** Which install of the app made it (see [AutoBackup]); null in backups before 0.1.14. */
    val source: String? = null,
)

/** data.json: every table. */
@Serializable
data class BackupData(
    val weights: List<WeightEntry> = emptyList(),
    val meals: List<Meal> = emptyList(),
    val mealItems: List<MealItem> = emptyList(),
    val activityPresets: List<ActivityPreset> = emptyList(),
    val activityEntries: List<ActivityEntry> = emptyList(),
    /** Since schema 2. */
    val dismissedWorkouts: List<DismissedWorkout> = emptyList(),
    /** Since schema 3. */
    val waists: List<WaistEntry> = emptyList(),
    val restingHeartRates: List<RestingHeartRate> = emptyList(),
    /** Since schema 4. */
    val feelings: List<FeelingEntry> = emptyList(),
)

sealed interface Inspection {
    /** A usable backup; [folder] may be a backup folder found inside the one that was picked. */
    data class Found(val folder: BackupFolder, val manifest: BackupManifest) : Inspection
    data class Problem(val message: String) : Inspection
}

sealed interface MirrorResult {
    data class Done(val counts: BackupCounts) : MirrorResult
    /** The folder holds an automatic backup made by another install; it was left alone. */
    data class Foreign(val manifest: BackupManifest) : MirrorResult
}

/**
 * Exports everything (records, settings, meal photos) to one folder, and restores it.
 *
 * Layout of `MealTracker-backup-YYYY-MM-DD/`: manifest.json, data.json, settings.json, photos/.
 * JSON rather than a copy of the database file, so it can be read by a person and still loads
 * after a database change ([BackupMigrations]).
 */
class BackupManager(
    private val db: MealTrackerDatabase,
    private val settings: SettingsRepository,
    private val photoDir: File,
    private val appVersion: String = BuildInfo.VERSION,
    private val schemaVersion: Int = BuildInfo.SCHEMA_VERSION,
    private val now: () -> OffsetDateTime = { OffsetDateTime.now() },
) {

    private suspend fun snapshot() = BackupData(
        weights = db.weightDao().all(),
        meals = db.mealDao().allMeals(),
        mealItems = db.mealDao().allItems(),
        activityPresets = db.activityDao().allPresets(),
        activityEntries = db.activityDao().allEntries(),
        dismissedWorkouts = db.activityDao().allDismissed(),
        waists = db.bodyDao().allWaists(),
        restingHeartRates = db.bodyDao().allHeartRates(),
        feelings = db.feelingDao().all(),
    )

    /** A new dated folder, MealTracker-backup-YYYY-MM-DD (then -2, -3… the same day), inside [parent]. */
    suspend fun export(parent: BackupFolder, source: String? = null): Pair<String, BackupCounts> = withContext(Dispatchers.IO) {
        val existing = parent.list().toSet()
        val base = "$PREFIX${now().toLocalDate()}"
        val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base-$it" }.first { it !in existing }
        name to writeInto(parent.createFolder(name), source, incremental = false)
    }

    /**
     * Brings [LATEST] inside [parent] up to date (creating it if needed): data and settings are
     * rewritten, only new photos are copied and removed ones deleted. Refuses (unless [force]) if
     * it was made by a different install, so a fresh install can't overwrite a good backup.
     */
    suspend fun mirror(parent: BackupFolder, source: String, force: Boolean = false): MirrorResult = withContext(Dispatchers.IO) {
        val existing = parent.folder(LATEST)
        if (existing != null && !force) {
            val m = readManifest(existing)
            if (m != null && m.source != source) return@withContext MirrorResult.Foreign(m)
        }
        val dir = existing ?: parent.createFolder(LATEST)
        MirrorResult.Done(writeInto(dir, source, incremental = true))
    }

    /** The manifest of [LATEST] inside [parent], if there is one. */
    suspend fun latestIn(parent: BackupFolder): BackupManifest? = withContext(Dispatchers.IO) {
        parent.folder(LATEST)?.let(::readManifest)
    }

    private fun readManifest(dir: BackupFolder): BackupManifest? = runCatching {
        BackupJson.decodeFromString(BackupManifest.serializer(), dir.readText(MANIFEST)!!)
    }.getOrNull()

    private suspend fun writeInto(dir: BackupFolder, source: String?, incremental: Boolean): BackupCounts {
        val data = snapshot()
        val s = settings.current()

        // Without a manifest the folder counts as incomplete until everything below is written.
        if (incremental) dir.delete(MANIFEST)
        dir.writeText(DATA, BackupJson.encodeToString(BackupData.serializer(), data))
        dir.writeText(SETTINGS, SettingsJson.encodeToString(Settings.serializer(), s))

        val photoFiles = data.meals.mapNotNull { it.photoFile }.distinct()
            .map { File(photoDir, it) }.filter { it.isFile }
        val photos = dir.folder(PHOTOS) ?: if (photoFiles.isNotEmpty()) dir.createFolder(PHOTOS) else null
        if (photos != null) {
            // Photo names are unique and never change, so one already there is up to date.
            val present = if (incremental) photos.list().toSet() else emptySet()
            photoFiles.filter { it.name !in present }
                .forEach { f -> photos.write(f.name, "image/jpeg") { out -> f.inputStream().use { it.copyTo(out) } } }
            if (incremental) {
                val wanted = photoFiles.map { it.name }.toSet()
                present.filter { it !in wanted }.forEach { photos.delete(it) }
            }
        }

        val counts = BackupCounts(
            data.weights.size, data.meals.size, data.mealItems.size,
            data.activityPresets.size, data.activityEntries.size, photoFiles.size,
            data.waists.size, data.restingHeartRates.size, data.feelings.size,
        )
        val manifest = BackupManifest(
            appVersion = appVersion, schemaVersion = schemaVersion,
            exportedAt = now().withNano(0).toString(), counts = counts, source = source,
        )
        dir.writeText(MANIFEST, BackupJson.encodeToString(BackupManifest.serializer(), manifest))
        return counts
    }

    /** Checks a picked folder: the backup itself, or a folder holding backups (the newest is used). */
    suspend fun inspect(picked: BackupFolder): Inspection = withContext(Dispatchers.IO) {
        val folder = if (MANIFEST in picked.list()) picked else {
            picked.list().filter { it.startsWith(PREFIX) }.sortedDescending()
                .firstNotNullOfOrNull { n -> picked.folder(n)?.takeIf { MANIFEST in it.list() } }
                ?: return@withContext Inspection.Problem(
                    "No Meal Tracker backup in \"${picked.name}\". Choose the folder named $PREFIX….",
                )
        }
        val manifest = runCatching {
            BackupJson.decodeFromString(BackupManifest.serializer(), folder.readText(MANIFEST)!!)
        }.getOrElse { return@withContext Inspection.Problem("The backup's manifest.json can't be read.") }

        when {
            manifest.app != APP_ID -> Inspection.Problem("That isn't a Meal Tracker backup.")
            manifest.formatVersion > FORMAT_VERSION || manifest.schemaVersion > schemaVersion ->
                Inspection.Problem(
                    "This backup was made by a newer Meal Tracker (${manifest.appVersion}). " +
                        "Install that version or later, then restore.",
                )
            !folder.list().containsAll(listOf(DATA, SETTINGS)) ->
                Inspection.Problem("The backup is incomplete: data.json or settings.json is missing.")
            else -> Inspection.Found(folder, manifest)
        }
    }

    /** Replaces everything in the app with the backup. Nothing changes if reading it fails. */
    suspend fun restore(found: Inspection.Found): BackupCounts = withContext(Dispatchers.IO) {
        val folder = found.folder
        val rawData = BackupJson.parseToJsonElement(folder.readText(DATA) ?: throw IOException("data.json is missing")).jsonObject
        val data = BackupJson.decodeFromJsonElement(
            BackupData.serializer(),
            BackupMigrations.upgrade(rawData, from = found.manifest.schemaVersion, to = schemaVersion),
        )
        val restoredSettings = SettingsJson.decodeFromString(
            Settings.serializer(), folder.readText(SETTINGS) ?: throw IOException("settings.json is missing"),
        )

        // Photos go to a staging folder first, and replace the current ones only after the data is in.
        val staging = File(photoDir.parentFile, "photos-restoring").apply { deleteRecursively(); mkdirs() }
        try {
            val wanted = data.meals.mapNotNull { it.photoFile }.filter { SAFE_NAME.matches(it) }.toSet()
            val photos = folder.folder(PHOTOS)
            var copied = 0
            photos?.list()?.filter { it in wanted }?.forEach { n ->
                photos.read(n)?.use { input -> File(staging, n).outputStream().use { input.copyTo(it) } }
                copied++
            }

            db.withTransaction {
                db.activityDao().clearEntries()
                db.activityDao().clearPresets()
                db.activityDao().clearDismissed()
                db.mealDao().clear()
                db.weightDao().clear()
                db.bodyDao().clearWaists()
                db.bodyDao().clearHeartRates()
                db.feelingDao().clear()
                db.weightDao().insertAll(data.weights)
                db.mealDao().insertAllMeals(data.meals)
                db.mealDao().insertAllItems(data.mealItems)
                db.activityDao().insertAllPresets(data.activityPresets)
                db.activityDao().insertAllEntries(data.activityEntries)
                db.activityDao().insertAllDismissed(data.dismissedWorkouts)
                db.bodyDao().insertAllWaists(data.waists)
                db.bodyDao().insertAllHeartRates(data.restingHeartRates)
                db.feelingDao().insertAll(data.feelings)
            }
            settings.replace(restoredSettings)

            photoDir.deleteRecursively()
            if (!staging.renameTo(photoDir)) {
                staging.copyRecursively(photoDir, overwrite = true)
            }
            BackupCounts(
                data.weights.size, data.meals.size, data.mealItems.size,
                data.activityPresets.size, data.activityEntries.size, copied,
                data.waists.size, data.restingHeartRates.size, data.feelings.size,
            )
        } finally {
            staging.deleteRecursively()
            photoDir.mkdirs()
        }
    }

    companion object {
        const val APP_ID = "Meal Tracker"
        const val FORMAT_VERSION = 1
        const val PREFIX = "MealTracker-backup-"
        /** The automatic backup, kept up to date in place. Sorts after the dated ones, so Restore picks it first. */
        const val LATEST = "${PREFIX}latest"
        const val MANIFEST = "manifest.json"
        const val DATA = "data.json"
        const val SETTINGS = "settings.json"
        const val PHOTOS = "photos"
        private val SAFE_NAME = Regex("[A-Za-z0-9._-]+")

        val BackupJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }
}

/**
 * Upgrades data.json from an older database layout. Add a step here whenever
 * [BuildInfo.SCHEMA_VERSION] is raised (and a Room migration is written).
 */
object BackupMigrations {
    fun upgrade(data: JsonObject, from: Int, to: Int): JsonObject {
        var d = data
        for (v in from until to) {
            d = when (v) {
                // 1 -> 2 added activityEntries[].externalId and dismissedWorkouts; both have
                // defaults, so version 1 files load unchanged.
                1 -> d
                // 2 -> 3 added waists and restingHeartRates, which default to empty.
                2 -> d
                // 3 -> 4 added feelings, which defaults to empty.
                3 -> d
                else -> d
            }
        }
        return d
    }
}
