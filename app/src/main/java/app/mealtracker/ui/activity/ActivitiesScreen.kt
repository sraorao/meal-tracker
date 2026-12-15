package app.mealtracker.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.mealtracker.ui.common.display
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.MetActivity
import app.mealtracker.activity.Weekdays
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.domain.UnitConversions
import app.mealtracker.speech.SpeechTextField

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitiesScreen(vm: ActivitiesViewModel, onBack: () -> Unit, bandCard: @Composable () -> Unit = {}) {
    val entries by vm.entries.collectAsState()
    val presets by vm.presets.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    app.mealtracker.ui.common.UndoSnackbar(snackbar, vm.deleted) { vm.deleted = null }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Activities") },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SpeechTextField(
                    value = vm.input,
                    onValueChange = vm::onInput,
                    label = "Type or say an activity",
                    supportingText = vm.message ?: "e.g. \"40 minutes brisk walking\"",
                    modifier = Modifier.fillMaxWidth().testTag("activityInput"),
                )
            }
            if (vm.input.isNotBlank()) {
                item { ConfirmCard(vm, onChooseFromList = { picking = true }) }
            } else {
                item { TextButton(onClick = { picking = true }) { Text("Choose from the activity list") } }
            }

            item { bandCard() }

            item { SectionTitle(vm.day.display(), entries.sumOf { it.kcal }.takeIf { entries.isNotEmpty() }) }
            if (entries.isEmpty()) item { Text("Nothing logged yet for this day.", style = MaterialTheme.typography.bodySmall) }
            else item { Text("Swipe an entry sideways to delete it.", style = MaterialTheme.typography.bodySmall) }
            items(entries, key = { it.id }) { e ->
                app.mealtracker.ui.common.SwipeToDelete(onDelete = { vm.deleteEntry(e) }) { EntryRow(e) }
                HorizontalDivider()
            }

            item { SectionTitle("Default activities", null) }
            item {
                Text(
                    "Activities you do regularly. Add them with one tap, or have them logged automatically on chosen days.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            items(presets, key = { "p${it.id}" }) { p ->
                PresetRow(p, onAdd = { vm.addPresetNow(p) }, onEdit = { vm.editPreset(p) })
            }
            item { OutlinedButton(onClick = vm::newPreset) { Text("New default activity") } }
            item {
                Text(
                    "Calories per activity use MET values from the 2024 Adult Compendium of Physical Activities, " +
                        "minus resting energy, which your daily baseline already includes.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }

    if (picking) {
        ActivityPicker(vm.catalog, onPick = { a -> if (vm.input.isBlank()) vm.onInput(a.name); vm.select(a); picking = false }, onDismiss = { picking = false })
    }
    vm.draft?.let { d ->
        PresetDialog(
            draft = d,
            catalog = vm.catalog,
            onChange = vm::editDraft,
            onSave = vm::saveDraft,
            onDelete = if (d.id != 0L) vm::deleteDraftPreset else null,
            onDismiss = vm::cancelDraft,
        )
    }
}

@Composable
private fun SectionTitle(title: String, totalKcal: Double?) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        totalKcal?.let { Text("+ " + kcal(it), style = MaterialTheme.typography.titleSmall) }
    }
}

@Composable
private fun ConfirmCard(vm: ActivitiesViewModel, onChooseFromList: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val sel = vm.selected
            if (sel != null) {
                Text(sel.name, style = MaterialTheme.typography.titleMedium)
                Text("${sel.category} · ${UnitConversions.num(sel.met)} MET", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("No matching activity found.", style = MaterialTheme.typography.titleSmall)
                Text("Choose one from the list, or enter the calories yourself.", style = MaterialTheme.typography.bodySmall)
            }
            if (vm.matches.size > 1) {
                Text("Or did you mean:", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    vm.matches.filter { it != sel }.take(4).forEach { m ->
                        FilterChip(selected = false, onClick = { vm.select(m) }, label = { Text(m.name) })
                    }
                }
            }
            TextButton(onClick = onChooseFromList) { Text("Choose from list…") }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = vm.minutes,
                    onValueChange = vm::onMinutes,
                    label = { Text("Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("activityMinutes"),
                )
                OutlinedTextField(
                    value = vm.manualKcal,
                    onValueChange = vm::onManualKcal,
                    label = { Text("kcal (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                when {
                    vm.weightKg == null && vm.manualKcal.isBlank() -> "Log your weight first so calories can be worked out."
                    vm.previewKcal != null -> "≈ " + kcal(vm.previewKcal!!) + if (vm.manualKcal.isBlank()) " burned above resting" else " (entered)"
                    else -> "Enter how many minutes."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = vm::add, enabled = vm.canAdd, modifier = Modifier.fillMaxWidth().testTag("addActivity")) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun EntryRow(e: ActivityEntry) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.description, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${e.minutes} min · " + kcal(e.kcal) + when (e.source) {
                    ActivitySource.PRESET_AUTO -> " · automatic"
                    ActivitySource.STEPS -> " · from band, updates through the day"
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PresetRow(p: ActivityPreset, onAdd: () -> Unit, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${p.minutes} min · " + if (p.autoLog && p.daysMask != 0) "automatic, ${Weekdays.describe(p.daysMask)}" else "tap Add to log",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = onAdd) { Text("Add") }
    }
}

@Composable
fun ActivityPicker(catalog: ActivityCatalog, onPick: (MetActivity) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { catalog.search(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Choose an activity") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(results, key = { it.code }) { a ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(a) }.padding(vertical = 8.dp)) {
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                            Text("${a.category} · ${UnitConversions.num(a.met)} MET", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun PresetDialog(
    draft: PresetDraft,
    catalog: ActivityCatalog,
    onChange: ((PresetDraft) -> PresetDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == 0L) "New default activity" else "Default activity") },
        confirmButton = { TextButton(onClick = onSave, enabled = draft.isValid) { Text("Save") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = draft.name, onValueChange = { v -> onChange { it.copy(name = v) } },
                    label = { Text("Name, e.g. Cycle to work") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(draft.activity?.let { "${it.name} (${UnitConversions.num(it.met)} MET)" } ?: "Choose activity type")
                }
                OutlinedTextField(
                    value = draft.minutes,
                    onValueChange = { v -> onChange { it.copy(minutes = v.filter(Char::isDigit).take(4)) } },
                    label = { Text("Minutes") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Days", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Weekdays.LETTERS.forEachIndexed { i, letter ->
                        val bit = 1 shl i
                        FilterChip(
                            selected = draft.daysMask and bit != 0,
                            onClick = { onChange { it.copy(daysMask = it.daysMask xor bit) } },
                            label = { Text(letter) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Log automatically on these days", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = draft.autoLog,
                        onCheckedChange = { v -> onChange { it.copy(autoLog = v) } },
                        enabled = draft.daysMask != 0,
                    )
                }
            }
        },
    )
    if (picking) {
        ActivityPicker(
            catalog,
            onPick = { a -> onChange { it.copy(activity = a, name = it.name.ifBlank { a.name }) }; picking = false },
            onDismiss = { picking = false },
        )
    }
}
