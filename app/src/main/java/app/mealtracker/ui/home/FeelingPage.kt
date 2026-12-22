package app.mealtracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.mealtracker.data.db.FeelingEntry
import app.mealtracker.speech.SpeechTextField
import app.mealtracker.ui.common.HoldForMenu
import app.mealtracker.ui.common.RowAction
import app.mealtracker.ui.theme.AppIcons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The words offered under each box, and adding them to or removing them from its text. */
object FeelingWords {
    val PHYSICAL = listOf(
        "Bloated", "Constipated", "Loose stools", "Stomach ache", "Heartburn", "Nauseous", "Headache", "Tired", "Energetic", "Fine",
    )
    val MENTAL = listOf("Calm", "Happy", "Focused", "Stressed", "Anxious", "Low", "Irritable", "Foggy")

    private fun parts(text: String) = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /** True if [word] is one of the comma-separated parts of [text] (so "Low" isn't found in "slow"). */
    fun has(text: String, word: String) = parts(text).any { it.equals(word, ignoreCase = true) }

    /** Adds [word] to the end of [text], or takes it out if it's there. Everything else typed is kept. */
    fun toggle(text: String, word: String): String {
        val now = parts(text)
        val next = if (has(text, word)) now.filterNot { it.equals(word, ignoreCase = true) }
        else now + if (now.isEmpty()) word else word.lowercase()
        return next.joinToString(", ")
    }
}

/** What's typed on the Feeling card but not saved yet. */
class FeelingForm {
    var physical by mutableStateOf("")
    var mental by mutableStateOf("")
    /** The entry being changed, or null for a new one. */
    var editing by mutableStateOf<FeelingEntry?>(null)

    val canSave get() = physical.isNotBlank() || mental.isNotBlank()

    fun edit(e: FeelingEntry) {
        editing = e
        physical = e.physical.orEmpty()
        mental = e.mental.orEmpty()
    }

    fun clear() {
        editing = null
        physical = ""
        mental = ""
    }
}

/** The Feeling card: two boxes with words to tap, then the day's entries. */
@Composable
internal fun FeelingPage(
    entries: List<FeelingEntry>,
    form: FeelingForm,
    onSave: () -> Unit,
    onDelete: (FeelingEntry) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    FeelingBox("Physically", "e.g. bloated, constipated, full of energy", form.physical, { form.physical = it }, FeelingWords.PHYSICAL, "feelingPhysical")
    FeelingBox("Mentally", "e.g. calm, stressed, low", form.mental, { form.mental = it }, FeelingWords.MENTAL, "feelingMental")
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onSave()
        },
        enabled = form.canSave,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("feelingSave"),
    ) { Text(if (form.editing == null) "Save" else "Save changes") }
    if (form.editing != null) TextButton(onClick = form::clear, modifier = Modifier.fillMaxWidth()) { Text("Cancel editing") }

    if (entries.isEmpty()) {
        Text("Nothing noted this day.", style = MaterialTheme.typography.bodySmall)
        return
    }
    entries.forEach { e ->
        key(e.id) {
            HoldForMenu(
                listOf(
                    RowAction("Edit", AppIcons.Edit) { form.edit(e) },
                    RowAction("Delete", AppIcons.Delete) { onDelete(e) },
                ),
                Modifier.testTag("feeling${e.id}"),
            ) {
                Tile { FeelingText(e, Modifier.weight(1f)) }
            }
        }
    }
    Text("Touch and hold an entry to edit or delete it.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FeelingBox(label: String, example: String, text: String, onText: (String) -> Unit, words: List<String>, tag: String) {
    Column(Modifier.fillMaxWidth()) {
        SpeechTextField(
            value = text, onValueChange = onText, label = label, supportingText = example,
            append = true, appendWith = ", ", singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
        // Slightly closer rows than the usual 48dp, so Save stays clear of the Log button.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            words.forEach { w ->
                FilterChip(
                    selected = FeelingWords.has(text, w),
                    onClick = { onText(FeelingWords.toggle(text, w)) },
                    label = { Text(w) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("word$w"),
                )
            }
        }
        }
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** An entry's time and what was noted, as on the card and the day screen. */
@Composable
fun FeelingText(e: FeelingEntry, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(
            TIME.format(Instant.ofEpochMilli(e.timestamp).atZone(ZoneId.systemDefault())),
            Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            e.physical?.let { Text("Physically: $it", style = MaterialTheme.typography.bodyMedium) }
            e.mental?.let { Text("Mentally: $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
