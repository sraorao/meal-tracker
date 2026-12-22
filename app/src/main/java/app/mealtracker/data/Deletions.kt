package app.mealtracker.data

import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.data.db.BodyDao
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.data.db.FeelingDao
import app.mealtracker.data.db.FeelingEntry
import app.mealtracker.data.db.MealDao
import app.mealtracker.data.db.MealWithItems
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.WaistEntry
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.db.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Something just deleted, with how to put it back. [finish] runs once Undo is no longer offered
 * (e.g. removing a deleted meal's photo, which is kept until then so Undo can restore it).
 */
class Deleted(
    val message: String,
    val undo: suspend () -> Unit,
    val finish: suspend () -> Unit = {},
)

// Deleting records in a way that can be undone. Each returns what Undo needs.

suspend fun MealDao.deleteUndoably(m: MealWithItems, photoDir: File): Deleted {
    deleteMeal(m.meal)  // its items go with it
    return Deleted(
        "Deleted ${m.meal.name}",
        undo = { restore(m.meal, m.items) },
        finish = { m.meal.photoFile?.let { withContext(Dispatchers.IO) { File(photoDir, it).delete() } } },
    )
}

suspend fun ActivityDao.deleteUndoably(e: ActivityEntry, clock: () -> Long = System::currentTimeMillis): Deleted {
    deleteEntry(e)
    // A day's steps would otherwise be added again at the next sync.
    val dismissed = e.externalId?.takeIf { e.source == ActivitySource.STEPS }
    dismissed?.let { dismiss(DismissedWorkout(it, clock())) }
    return Deleted(
        "Deleted ${e.description}",
        undo = {
            dismissed?.let { undismiss(it) }
            insertEntry(e)
        },
    )
}

suspend fun WeightDao.deleteUndoably(e: WeightEntry): Deleted {
    delete(e)
    return Deleted("Deleted weigh-in", undo = { insert(e) })
}

suspend fun BodyDao.deleteUndoably(e: WaistEntry): Deleted {
    deleteWaist(e)
    return Deleted("Deleted waist measurement", undo = { insertWaist(e) })
}

suspend fun FeelingDao.deleteUndoably(e: FeelingEntry): Deleted {
    delete(e)
    return Deleted("Deleted feeling", undo = { insert(e) })
}

/** A band reading is remembered as deleted, so the next sync doesn't bring it back. */
suspend fun BodyDao.deleteUndoably(e: RestingHeartRate, clock: () -> Long = System::currentTimeMillis): Deleted {
    e.externalId?.let { dismiss(DismissedWorkout(it, clock())) }
    deleteHeartRate(e)
    return Deleted(
        "Deleted heart rate",
        undo = {
            e.externalId?.let { undismiss(it) }
            insertHeartRate(e)
        },
    )
}
