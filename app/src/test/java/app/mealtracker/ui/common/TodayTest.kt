package app.mealtracker.ui.common

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class TodayTest {
    @get:Rule val compose = createComposeRule()

    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    @Test fun theDateFollowsMidnightWhileOpenAndReturningFromTheBackground() {
        val owner = Owner()
        var clock = LocalDate.of(2026, 12, 14)
        var seen: LocalDate? = null
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { seen = rememberToday { clock } }
        }
        compose.runOnIdle { assertEquals(LocalDate.of(2026, 12, 14), seen) }

        // Midnight with the app open.
        clock = LocalDate.of(2026, 12, 15)
        compose.mainClock.advanceTimeBy(31_000)
        compose.runOnIdle { assertEquals(LocalDate.of(2026, 12, 15), seen) }

        // In the background overnight, then opened again.
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        clock = LocalDate.of(2026, 12, 16)
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.runOnIdle { assertEquals(LocalDate.of(2026, 12, 16), seen) }
    }
}
