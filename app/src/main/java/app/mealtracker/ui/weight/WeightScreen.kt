package app.mealtracker.ui.weight

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import app.mealtracker.domain.WeightParser
import app.mealtracker.speech.SpeechTextField
import app.mealtracker.ui.common.DateField
import app.mealtracker.ui.common.display
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightScreen(vm: WeightViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val entries by vm.entries.collectAsState()
    val unit = settings?.units?.weight ?: WeightUnit.KG
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    app.mealtracker.ui.common.UndoSnackbar(snackbar, vm.deleted) { vm.deleted = null }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Weight") },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                WeightEntryForm(
                    input = vm.input,
                    onInput = vm::onInput,
                    parsed = vm.parsed,
                    unit = unit,
                    date = vm.date,
                    onDate = vm::onDate,
                    editing = vm.editing != null,
                    message = vm.message,
                    onSave = vm::save,
                    onCancel = vm::cancelEdit,
                )
            }
            if (entries.isNotEmpty()) {
                item { HistoryHeading() }
            }
            items(entries, key = { it.id }) { e ->
                val older = entries.getOrNull(entries.indexOf(e) + 1)
                app.mealtracker.ui.common.SwipeToDelete(onDelete = { vm.delete(e) }) {
                    WeightRow(e, older, unit, onEdit = { vm.startEdit(e) })
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun WeightEntryForm(
    input: String,
    onInput: (String) -> Unit,
    parsed: WeightParser.Result?,
    unit: WeightUnit,
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    editing: Boolean,
    message: String?,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val example = when (unit) {
            WeightUnit.KG -> "e.g. 72.4"
            WeightUnit.LB -> "e.g. 160"
            WeightUnit.STONE -> "e.g. 11 st 6"
        }
        SpeechTextField(
            value = input,
            onValueChange = onInput,
            label = if (editing) "Edit weight" else "Type or say your weight",
            supportingText = when (parsed) {
                null -> message ?: example
                is WeightParser.Result.Ok -> "= " + UnitConversions.formatWeight(parsed.kg, unit) +
                    if (unit != WeightUnit.KG) " (${UnitConversions.formatWeight(parsed.kg, WeightUnit.KG)})" else ""
                is WeightParser.Result.Error -> parsed.message
            },
            isError = parsed is WeightParser.Result.Error,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("weightInput"),
        )
        DateField(label = "Date", value = date, onPick = onDate, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onSave,
                enabled = parsed is WeightParser.Result.Ok,
                modifier = Modifier.weight(1f).testTag("saveWeight"),
            ) { Text(if (editing) "Update" else "Save") }
            if (editing) OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
        }
    }
}

@Composable
private fun WeightRow(e: WeightEntry, older: WeightEntry?, unit: WeightUnit, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).clickable(onClick = onEdit).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(UnitConversions.formatWeight(e.weightKg, unit), style = MaterialTheme.typography.bodyLarge)
            val change = older?.let { e.weightKg - it.weightKg }
            Text(
                LocalDate.ofEpochDay(e.epochDay).display() + (change?.let {
                    val sign = if (it > 0) "+" else if (it < 0) "−" else "±"
                    "  ·  $sign${UnitConversions.formatWeight(kotlin.math.abs(it), if (unit == WeightUnit.STONE) WeightUnit.LB else unit)}"
                } ?: ""),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Icon(app.mealtracker.ui.theme.AppIcons.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "History", with how to change or remove an entry. */
@Composable
fun HistoryHeading() {
    Column(Modifier.padding(top = 12.dp)) {
        Text("History", style = MaterialTheme.typography.titleMedium)
        Text("Tap an entry to change it; swipe it sideways to delete it.", style = MaterialTheme.typography.bodySmall)
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun WeightFormPreview() {
    app.mealtracker.ui.theme.MealTrackerTheme { app.mealtracker.ui.theme.SectionTheme(app.mealtracker.ui.theme.Section.WEIGHT) {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(20.dp)) {
            WeightEntryForm(
                input = "eleven stone six",
                onInput = {},
                parsed = WeightParser.parse("eleven stone six", WeightUnit.STONE),
                unit = WeightUnit.STONE,
                date = LocalDate.now(),
                onDate = {},
                editing = false,
                message = null,
                onSave = {},
                onCancel = {},
            )
        }
    } }
}
