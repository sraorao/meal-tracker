package app.mealtracker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mealtracker.data.Deleted
import app.mealtracker.ui.theme.AppIcons
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * A row that is deleted by swiping it sideways (either way). TalkBack users get a "Delete" action
 * instead. Deleting is undone from the snackbar, so there's no "Are you sure?".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Delete") { onDelete(); true })
        },
        onDismiss = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onDelete()
        },
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val toLeft = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Row(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 20.dp),
                horizontalArrangement = if (toLeft) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(" Delete", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelLarge)
            }
        },
        content = { content() },
    )
}

/**
 * Shows "Deleted … · Undo" for [deleted]. Undo puts it back; otherwise (time out, another delete,
 * or leaving the screen) its clean-up runs. [onHandled] clears it from the screen's state.
 */
@Composable
fun UndoSnackbar(host: SnackbarHostState, deleted: Deleted?, onHandled: () -> Unit) {
    LaunchedEffect(deleted) {
        val d = deleted ?: return@LaunchedEffect
        var undone = false
        try {
            val r = host.showSnackbar(d.message, actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) {
                undone = true
                withContext(NonCancellable) { d.undo() }
            }
        } finally {
            withContext(NonCancellable) { if (!undone) d.finish() }
            onHandled()
        }
    }
}
