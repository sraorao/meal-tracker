package app.mealtracker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.mealtracker.speech.SpeechTextField
import app.mealtracker.ui.theme.Section
import app.mealtracker.ui.theme.SectionTheme
import app.mealtracker.ui.theme.sectionColours
import java.time.LocalDate

/** Everything the quick entry sheet shows and does, for one kind of reading. */
class QuickEntry(
    val title: String,
    val icon: ImageVector,
    val section: Section,
    val input: String,
    val onInput: (String) -> Unit,
    val label: String,
    /** The value as understood so far, shown large ("94.6 cm"); null while nothing valid is entered. */
    val value: String?,
    /** An example, or what's wrong with the input. */
    val hint: String,
    val isError: Boolean,
    /** Unit choices for a bare number (empty for none) and the one chosen. */
    val units: List<String> = emptyList(),
    val unitIndex: Int = 0,
    val onUnit: (Int) -> Unit = {},
    val date: LocalDate,
    val onDate: (LocalDate) -> Unit,
    /** The last value, for comparison ("Last: 95.0 cm, 7 December"). */
    val previous: String?,
    val onSave: () -> Unit,
    val seeAllLabel: String,
    val onSeeAll: () -> Unit,
)

/**
 * A bottom sheet for logging a single reading (weight, waist, resting heart rate) without leaving
 * the screen: type or say it, check the big number, pick a date if it wasn't today, save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntrySheet(entry: QuickEntry, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, modifier = Modifier.testTag("quickEntry")) {
        SectionTheme(entry.section) { QuickEntryContent(entry, onClose) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntryContent(entry: QuickEntry, onClose: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val c = sectionColours(entry.section)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(c.container, CircleShape), contentAlignment = Alignment.Center) {
                Icon(entry.icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(22.dp))
            }
            Text(entry.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxWidth().background(c.container, MaterialTheme.shapes.large).padding(vertical = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val (number, unit) = entry.value?.let(::splitUnit) ?: ("–" to "")
            Figure(
                number, unit,
                style = MaterialTheme.typography.displayMedium.copy(color = c.ink),
                unitStyle = MaterialTheme.typography.titleLarge.copy(color = c.ink),
            )
            entry.previous?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.ink) }
        }
        if (entry.units.size > 1) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                entry.units.forEachIndexed { i, u ->
                    SegmentedButton(
                        selected = i == entry.unitIndex,
                        onClick = { entry.onUnit(i) },
                        shape = SegmentedButtonDefaults.itemShape(i, entry.units.size),
                        label = { Text(u) },
                    )
                }
            }
        }
        SpeechTextField(
            value = entry.input,
            onValueChange = entry.onInput,
            label = entry.label,
            supportingText = entry.hint,
            isError = entry.isError,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("quickInput"),
        )
        DateChip(entry.date, entry.onDate)
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                entry.onSave()
                onClose()
            },
            enabled = entry.value != null && !entry.isError,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quickSave"),
        ) { Text("Save ${entry.title.lowercase()}") }
        TextButton(onClick = { onClose(); entry.onSeeAll() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(entry.seeAllLabel)
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 400)
@Composable
private fun QuickEntryPreview() {
    app.mealtracker.ui.theme.MealTrackerTheme {
        SectionTheme(Section.WEIGHT) {
            Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(top = 16.dp)) {
                QuickEntryContent(
                    QuickEntry(
                        title = "Waist", icon = app.mealtracker.ui.theme.AppIcons.Ruler, section = Section.WEIGHT,
                        input = "ninety four point six", onInput = {}, label = "Type or say your waist measurement",
                        value = "94.6 cm", hint = "= 94.6 cm", isError = false,
                        units = listOf("cm", "inches"), unitIndex = 0,
                        date = LocalDate.now(), onDate = {},
                        previous = "Last: 95.0 cm, 7 December",
                        onSave = {}, seeAllLabel = "All waist measurements", onSeeAll = {},
                    ),
                    onClose = {},
                )
            }
        }
    }
}
