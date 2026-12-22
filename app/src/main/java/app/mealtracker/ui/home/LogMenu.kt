package app.mealtracker.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.ui.theme.AppIcons
import app.mealtracker.ui.theme.Section
import app.mealtracker.ui.theme.sectionColours

/** How a new meal starts: a photo, a description, or calories entered by hand. */
enum class MealStart { PHOTO, DESCRIBE, HAND }

/** One thing the Log button can log. */
class LogChoice(val label: String, val icon: ImageVector, val section: Section, val tag: String, val onClick: () -> Unit)

/** The Today screen's Log button, closed. */
@Composable
fun LogButton(onOpen: () -> Unit) {
    val c = sectionColours(Section.MEALS)
    ExtendedFloatingActionButton(
        onClick = onOpen,
        containerColor = c.ink,
        contentColor = c.container,
        icon = { Icon(AppIcons.Add, contentDescription = null) },
        text = { Text("Log", fontWeight = FontWeight.SemiBold) },
        modifier = Modifier.testTag("logButton").semantics { contentDescription = "Log something" },
    )
}

/**
 * The Log button opened: a dimmed screen with everything that can be logged above the button.
 * Tapping outside, the close button or Back closes it.
 */
@Composable
fun LogMenu(open: Boolean, choices: List<LogChoice>, onClose: () -> Unit) {
    BackHandler(open, onClose)
    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                .testTag("logMenu"),
        ) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnimatedVisibility(open, enter = slideInVertically { it / 3 } + fadeIn()) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        choices.forEach { c -> ChoiceRow(c, onClose) }
                    }
                }
                FloatingActionButton(
                    onClick = onClose,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(top = 6.dp),
                ) { Icon(AppIcons.Close, contentDescription = "Close") }
            }
        }
    }
}

@Composable
private fun ChoiceRow(c: LogChoice, onClose: () -> Unit) {
    val colours = sectionColours(c.section)
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        modifier = Modifier.heightIn(min = 52.dp).testTag("log_${c.tag}"),
        onClick = { onClose(); c.onClick() },
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).background(colours.container, CircleShape), contentAlignment = Alignment.Center) {
                Icon(c.icon, contentDescription = null, tint = colours.ink, modifier = Modifier.size(20.dp))
            }
            Text(c.label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 400, heightDp = 760)
@Composable
private fun LogMenuPreview() {
    app.mealtracker.ui.theme.MealTrackerTheme {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            LogMenu(true, logChoices({}, {}, {}, {}, {})) {}
        }
    }
}

/** Everything the Log button offers, in order. */
fun logChoices(
    onMeal: (MealStart) -> Unit,
    onActivity: () -> Unit,
    onWeight: () -> Unit,
    onWaist: () -> Unit,
    onHeartRate: () -> Unit,
    onFeeling: () -> Unit = {},
) = listOf(
    LogChoice("Meal from a photo", AppIcons.Camera, Section.MEALS, "photo") { onMeal(MealStart.PHOTO) },
    LogChoice("Describe a meal", AppIcons.Mic, Section.MEALS, "describe") { onMeal(MealStart.DESCRIBE) },
    LogChoice("Meal, calories by hand", AppIcons.Edit, Section.MEALS, "hand") { onMeal(MealStart.HAND) },
    LogChoice("Activity", AppIcons.Activity, Section.ACTIVITY, "activity", onActivity),
    LogChoice("Weight", AppIcons.Weight, Section.WEIGHT, "weight", onWeight),
    LogChoice("Waist", AppIcons.Ruler, Section.WEIGHT, "waist", onWaist),
    LogChoice("Resting heart rate", AppIcons.Heart, Section.ACTIVITY, "heart", onHeartRate),
    LogChoice("Feeling", AppIcons.Feeling, Section.FEELING, "feeling", onFeeling),
)
