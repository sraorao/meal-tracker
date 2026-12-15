package app.mealtracker.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.testTag
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy")

fun LocalDate.display(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> format(DATE_FORMAT)
}

/** A read-only field that opens a date picker. Future dates can't be chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: LocalDate?,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    initial: LocalDate = LocalDate.now(),
    yearsBack: Int = 5,
    tag: String = "date",
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value?.format(DATE_FORMAT) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("Tap to choose") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        // The read-only field swallows taps, so cover it with a clickable layer.
        Box(Modifier.matchParentSize().clickable { open = true }.testTag(tag))
    }
    if (open) PickDate(value ?: initial, yearsBack, onPick) { open = false }
}

/** A chip showing the date ("Today", "Yesterday", "12 December 2026") that opens a date picker. */
@Composable
fun DateChip(value: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier, yearsBack: Int = 5) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.AssistChip(
        onClick = { open = true },
        label = { Text(value.display()) },
        leadingIcon = { androidx.compose.material3.Icon(app.mealtracker.ui.theme.AppIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp)) },
        trailingIcon = { androidx.compose.material3.Icon(app.mealtracker.ui.theme.AppIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
        modifier = modifier.semantics { contentDescription = "Date: ${value.display()}. Tap to change." }.testTag("dateChip"),
    )
    if (open) PickDate(value, yearsBack, onPick) { open = false }
}

/** The date picker dialog; future dates can't be chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDate(initial: LocalDate, yearsBack: Int, onPick: (LocalDate) -> Unit, onClose: () -> Unit) {
    val todayMillis = LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = (LocalDate.now().year - yearsBack)..LocalDate.now().year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < todayMillis
        },
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onClose()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}
