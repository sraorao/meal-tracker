package app.mealtracker.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.backup.AutoBackup
import app.mealtracker.backup.AutoBackupStatus
import app.mealtracker.backup.BackupCounts
import app.mealtracker.backup.BackupFolder
import app.mealtracker.backup.BackupManager
import app.mealtracker.backup.DocFolder
import app.mealtracker.backup.Inspection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

class BackupViewModel(private val manager: BackupManager, private val auto: AutoBackup? = null) : ViewModel() {
    val autoStatus: StateFlow<AutoBackupStatus> = auto?.status ?: MutableStateFlow(AutoBackupStatus())

    fun chooseAutoFolder(uri: String) { viewModelScope.launch { auto?.choose(uri) } }
    fun resolveConflict(replace: Boolean) { viewModelScope.launch { auto?.resolveConflict(replace) } }
    fun autoBackUpNow() { viewModelScope.launch { auto?.runNow() } }
    fun turnOffAuto() { viewModelScope.launch { auto?.turnOff() } }

    var busy by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null); private set
    var isError by mutableStateOf(false); private set
    /** A backup that has been checked and is waiting for the user to confirm the restore. */
    var pending by mutableStateOf<Inspection.Found?>(null); private set

    private fun run(block: suspend () -> Unit) {
        busy = true
        message = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                isError = true
                message = "Something went wrong: ${e.message ?: e.javaClass.simpleName}."
            } finally {
                busy = false
            }
        }
    }

    fun export(parent: BackupFolder) = run {
        val (name, counts) = manager.export(parent, auto?.source)
        isError = false
        message = "Saved \"$name\" in \"${parent.name}\": ${describe(counts)}."
    }

    fun inspect(folder: BackupFolder) = run {
        when (val r = manager.inspect(folder)) {
            is Inspection.Found -> { pending = r; isError = false }
            is Inspection.Problem -> { pending = null; isError = true; message = r.message }
        }
    }

    fun cancelRestore() { pending = null }

    fun restore() {
        val found = pending ?: return
        pending = null
        run {
            val counts = manager.restore(found)
            auto?.adopt(found.manifest.source)
            isError = false
            message = "Restored: ${describe(counts)}."
        }
    }

    fun failed(error: String) { isError = true; message = error }

    companion object {
        fun describe(c: BackupCounts): String = listOfNotNull(
            plural(c.meals, "meal"), plural(c.weights, "weight"), plural(c.activityEntries, "activity", "activities"),
            plural(c.activityPresets, "default activity", "default activities"),
            c.waists.takeIf { it > 0 }?.let { plural(it, "waist measurement") },
            c.restingHeartRates.takeIf { it > 0 }?.let { plural(it, "heart rate") },
            c.feelings.takeIf { it > 0 }?.let { plural(it, "feeling") },
            plural(c.photos, "photo"),
        ).joinToString(", ")

        private fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

        fun whenMade(iso: String): String = runCatching {
            OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
        }.getOrDefault(iso)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(vm: BackupViewModel, onBack: () -> Unit, restoreOnly: Boolean = false) {
    val context = LocalContext.current
    fun folder(uri: android.net.Uri?, use: (BackupFolder) -> Unit) {
        if (uri == null) return
        try { use(DocFolder.fromTree(context, uri)) } catch (e: Exception) { vm.failed(e.message ?: "That folder can't be used.") }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> folder(uri, vm::export) }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> folder(uri, vm::inspect) }
    val autoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { vm.chooseAutoFolder(it.toString()) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (restoreOnly) "Restore a backup" else "Backup and restore") },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!restoreOnly) {
                AutoBackupSection(vm, onChoose = { autoPicker.launch(null) })
                Section("Save an extra copy") {
                    Text(
                        "Saves everything (meals with their photos, weights, activities, default activities and " +
                            "settings) into a new dated folder, MealTracker-backup-<date>, wherever you choose: " +
                            "a USB stick, an SD card, or a cloud folder such as Google Drive.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "A copy is only as private as where you put it: in a cloud folder, it is uploaded there.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = { exportPicker.launch(null) }, enabled = !vm.busy) { Text("Save a copy to…") }
                }
            }
            Section("Restore") {
                Text(
                    "Choose a MealTracker-backup folder, or the folder that holds it (the automatic backup, " +
                        "MealTracker-backup-latest, is used if it's there; otherwise the newest dated one). " +
                        "Restoring replaces everything in Meal Tracker on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = { restorePicker.launch(null) }, enabled = !vm.busy) { Text("Choose backup") }
            }

            vm.pending?.let { found ->
                Section("Restore this backup?") {
                    val m = found.manifest
                    Text("\"${found.folder.name}\"", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Made ${BackupViewModel.whenMade(m.exportedAt)} by Meal Tracker ${m.appVersion}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(BackupViewModel.describe(m.counts), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Everything currently in Meal Tracker on this phone will be replaced.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::restore) { Text("Restore") }
                        TextButton(onClick = vm::cancelRestore) { Text("Cancel") }
                    }
                }
            }

            if (vm.busy) CircularProgressIndicator()
            vm.message?.let {
                Text(
                    it,
                    color = if (vm.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoBackupSection(vm: BackupViewModel, onChoose: () -> Unit) {
    val st by vm.autoStatus.collectAsState()
    Section("Automatic backup") {
        if (st.location == null) {
            Text(
                "Choose a folder once, and Meal Tracker keeps an up-to-date copy of everything there " +
                    "(MealTracker-backup-latest), refreshed a few seconds after every entry or change.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Pick a folder inside Downloads or Documents (Android won't let apps use the top of either), " +
                    "for example Documents/Meal Tracker. A folder on an SD card survives losing the phone's storage.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onChoose, modifier = Modifier.testTag("chooseAutoFolder")) { Text("Choose folder") }
        } else {
            Text("Folder: ${st.label}", style = MaterialTheme.typography.bodyMedium)
            Text(
                when {
                    st.running -> "Backing up…"
                    st.lastBackupAt != null -> "Last backed up ${lastTime(st.lastBackupAt!!)}" +
                        (st.lastCounts?.let { ": ${BackupViewModel.describe(it)}" } ?: "")
                    else -> "Not backed up yet."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            st.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = vm::autoBackUpNow, enabled = !st.running) { Text("Back up now") }
                OutlinedButton(onClick = onChoose, enabled = !st.running) { Text("Change folder") }
                TextButton(onClick = vm::turnOffAuto) { Text("Turn off") }
            }
            Text(
                "Changing the folder moves the backup: it is written to the new folder, then removed from the old one.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    st.conflict?.let { c ->
        AlertDialog(
            onDismissRequest = { vm.resolveConflict(false) },
            title = { Text("That folder already has a backup") },
            text = {
                Text(
                    "\"${c.label}\" holds an automatic backup made ${BackupViewModel.whenMade(c.manifest.exportedAt)} " +
                        "by another install of Meal Tracker (${BackupViewModel.describe(c.manifest.counts)}).\n\n" +
                        "To get that data back, cancel and use Restore below with this folder. " +
                        "Replacing it overwrites it with what's on this phone now.",
                )
            },
            confirmButton = { TextButton(onClick = { vm.resolveConflict(true) }) { Text("Replace it") } },
            dismissButton = { TextButton(onClick = { vm.resolveConflict(false) }) { Text("Cancel") } },
        )
    }
}

private fun lastTime(ms: Long): String {
    val t = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
    val today = java.time.LocalDate.now()
    val time = t.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when (t.toLocalDate()) {
        today -> "today at $time"
        today.minusDays(1) -> "yesterday at $time"
        else -> t.format(DateTimeFormatter.ofPattern("d MMM yyyy 'at' HH:mm"))
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
