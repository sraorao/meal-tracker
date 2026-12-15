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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.combinedClickable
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

/** One choice in a row's touch-and-hold menu. */
class RowAction(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

/**
 * A row inside something that already swipes sideways (the Today cards), so it can't be swiped
 * itself: tap does [onClick]; touch and hold buzzes and opens a small menu of [actions] (e.g. Edit,
 * Delete). TalkBack offers the same actions directly.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HoldForMenu(
    actions: List<RowAction>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClickLabel = "Options",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    open = true
                },
            )
            .semantics { customActions = actions.map { a -> CustomAccessibilityAction(a.label) { a.onClick(); true } } },
    ) {
        content()
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { a ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(a.label) },
                    leadingIcon = { Icon(a.icon, contentDescription = null) },
                    onClick = { open = false; a.onClick() },
                )
            }
        }
    }
}
