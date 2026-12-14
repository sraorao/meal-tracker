package app.mealtracker.testutil

import android.os.Looper
import org.robolectric.Shadows.shadowOf

/**
 * Waits in real time for work on background threads (Room, DataStore) whose results are
 * delivered to the main looper. Compose's waitUntil spins on a virtual clock under
 * Robolectric and can time out before such work finishes.
 */
fun waitForMain(timeoutMs: Long = 5_000, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        Thread.sleep(10)
    }
    throw AssertionError("Condition not met within $timeoutMs ms")
}
