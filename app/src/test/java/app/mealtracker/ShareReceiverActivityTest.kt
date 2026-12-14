package app.mealtracker

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ShareReceiverActivityTest {
    private val app = ApplicationProvider.getApplicationContext<MealTrackerApp>()

    private fun share(intent: Intent) =
        Robolectric.buildActivity(ShareReceiverActivity::class.java, intent).create().get()

    @Test fun sharedTextGoesToInboxAndOpensApp() {
        val activity = share(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Total: 500 kcal"),
        )
        assertEquals("Total: 500 kcal", app.container.replyInbox.take()?.text)
        assertTrue(activity.isFinishing)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(MainActivity::class.java.name, started.component?.className)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
    }

    @Test fun emptyShareIsIgnored() {
        val activity = share(Intent(Intent.ACTION_SEND).setType("text/plain"))
        assertNull(app.container.replyInbox.take())
        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.isFinishing)
    }
}
