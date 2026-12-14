package app.mealtracker

/** Static app facts shared by the UI and, later, the backup manifest. */
object BuildInfo {
    /** From versionName in app/build.gradle.kts. */
    const val VERSION = BuildConfig.VERSION_NAME

    /** Bump when the backup/database layout changes; restore checks it. */
    const val SCHEMA_VERSION = 1
}
