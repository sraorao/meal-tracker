package app.mealtracker.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Today's date as the app root sees it, so labels change with the day. Null outside the app (previews, tests). */
val LocalToday = compositionLocalOf<LocalDate?> { null }

/** "Today", "Yesterday" or the date, kept right when the day changes while the screen is open. */
@Composable
fun LocalDate.label(): String = display(LocalToday.current ?: LocalDate.now())

private const val CHECK_EVERY_MS = 30_000L

/**
 * Today's date, kept up to date: checked whenever the app comes back into view (it may have been
 * in the background overnight) and regularly while it is open (midnight, or a clock or time zone change).
 */
@Composable
fun rememberToday(now: () -> LocalDate = LocalDate::now): LocalDate {
    var today by remember { mutableStateOf(now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                today = now()
                delay(CHECK_EVERY_MS)
            }
        }
    }
    return today
}

/** Hides the keyboard when an empty part of the screen is tapped. Buttons and boxes still get their taps. */
@Composable
fun Modifier.hideKeyboardOnTapOutside(): Modifier {
    val focus = LocalFocusManager.current
    return pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
}
