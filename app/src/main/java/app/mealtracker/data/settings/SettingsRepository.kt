package app.mealtracker.data.settings

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** JSON format shared by the settings file and the backup's settings.json. */
val SettingsJson = Json {
    ignoreUnknownKeys = true   // a newer backup can still be read by an older app
    encodeDefaults = true      // write every field, so the file documents itself
    prettyPrint = true
}

object SettingsSerializer : Serializer<Settings> {
    override val defaultValue = Settings()

    override suspend fun readFrom(input: InputStream): Settings =
        try {
            SettingsJson.decodeFromString(Settings.serializer(), input.readBytes().decodeToString())
        } catch (e: SerializationException) {
            throw CorruptionException("settings.json is not valid", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("settings.json has an invalid value", e)
        }

    override suspend fun writeTo(t: Settings, output: OutputStream) {
        output.write(SettingsJson.encodeToString(Settings.serializer(), t).encodeToByteArray())
    }
}

class SettingsRepository(private val store: DataStore<Settings>) {
    val settings: Flow<Settings> = store.data

    suspend fun current(): Settings = store.data.first()

    suspend fun update(transform: (Settings) -> Settings): Settings = store.updateData(transform)

    /** Replaces all settings, e.g. when restoring a backup. */
    suspend fun replace(settings: Settings) { store.updateData { settings } }

    companion object {
        const val FILE_NAME = "settings.json"

        fun create(context: Context, scope: CoroutineScope): SettingsRepository =
            fromFile(context.dataStoreFile(FILE_NAME), scope)

        fun fromFile(file: File, scope: CoroutineScope): SettingsRepository =
            SettingsRepository(
                DataStoreFactory.create(
                    serializer = SettingsSerializer,
                    scope = scope,
                    produceFile = { file },
                )
            )
    }
}
