package app.mealtracker.ui.body

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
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
import app.mealtracker.domain.Parsed
import app.mealtracker.speech.SpeechTextField
import app.mealtracker.ui.common.DateField
import app.mealtracker.ui.common.display
import kotlin.math.abs

/** Waist measurements or resting heart rates: an entry form, then every reading, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingsScreen(vm: ReadingsViewModel, onBack: () -> Unit, intro: String? = null) {
    val settings by vm.settings.collectAsState()
    val entries by vm.entries.collectAsState()
    val kind = vm.kind
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    app.mealtracker.ui.common.UndoSnackbar(snackbar, vm.deleted) { vm.deleted = null }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(kind.title) },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            intro?.let { item { Text(it, style = MaterialTheme.typography.bodySmall) } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val parsed = vm.parsed
                    SpeechTextField(
                        value = vm.input,
                        onValueChange = vm::onInput,
                        label = kind.label(vm.editing != null),
                        supportingText = when (parsed) {
                            null -> vm.message ?: kind.example(settings)
                            is Parsed.Ok -> "= " + kind.format(parsed.value, settings)
                            is Parsed.Error -> parsed.message
                        },
                        isError = parsed is Parsed.Error,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().testTag("readingInput"),
                    )
                    DateField(label = "Date", value = vm.date, onPick = vm::onDate, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = vm::save,
                            enabled = parsed is Parsed.Ok,
                            modifier = Modifier.weight(1f).testTag("saveReading"),
                        ) { Text(if (vm.editing != null) "Update" else "Save") }
                        if (vm.editing != null) OutlinedButton(onClick = vm::cancelEdit, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    }
                }
            }
            if (entries.isNotEmpty()) {
                item { app.mealtracker.ui.weight.HistoryHeading() }
            }
            itemsIndexed(entries, key = { _, r -> r.id }) { i, r ->
                val older = entries.getOrNull(i + 1)
                app.mealtracker.ui.common.SwipeToDelete(onDelete = { vm.delete(r) }) {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                        .clickable { vm.startEdit(r) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(kind.format(r.value, settings), style = MaterialTheme.typography.bodyLarge)
                        val change = older?.let { r.value - it.value }?.takeIf { abs(it) >= 0.05 }
                        Text(
                            listOfNotNull(
                                r.date.display(),
                                change?.let { (if (it > 0) "+" else "−") + kind.format(abs(it), settings) },
                                r.origin,
                            ).joinToString("  ·  "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    androidx.compose.material3.Icon(
                        app.mealtracker.ui.theme.AppIcons.Edit, contentDescription = "Edit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                }
                HorizontalDivider()
            }
        }
    }
}
