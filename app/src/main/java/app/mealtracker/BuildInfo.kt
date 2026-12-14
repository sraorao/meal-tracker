package app.mealtracker

/** Static app facts shared by the UI and, later, the backup manifest. */
object BuildInfo {
    const val VERSION = "0.1.0"

    /** Bump when the backup/database layout changes; restore checks it. */
    const val SCHEMA_VERSION = 1
}
