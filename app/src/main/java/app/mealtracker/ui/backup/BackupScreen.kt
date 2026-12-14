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
import androidx.compose.material3.Button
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
import app.mealtracker.backup.BackupCounts
import app.mealtracker.backup.BackupFolder
import app.mealtracker.backup.BackupManager
import app.mealtracker.backup.DocFolder
import app.mealtracker.backup.Inspection
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

class BackupViewModel(private val manager: BackupManager) : ViewModel() {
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
        val (name, counts) = manager.export(parent)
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
            isError = false
            message = "Restored: ${describe(counts)}."
        }
    }

    fun failed(error: String) { isError = true; message = error }

    companion object {
        fun describe(c: BackupCounts): String = listOf(
            plural(c.meals, "meal"), plural(c.weights, "weight"), plural(c.activityEntries, "activity", "activities"),
            plural(c.activityPresets, "default activity", "default activities"), plural(c.photos, "photo"),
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (restoreOnly) "Restore a backup" else "Backup and restore") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!restoreOnly) {
                Section("Back up") {
                    Text(
                        "Saves everything (meals with their photos, weights, activities, default activities and " +
                            "settings) into one new folder, MealTracker-backup-<date>, inside a folder you choose.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "To move to a new phone, copy that folder across (USB cable, SD card or USB stick), " +
                            "install Meal Tracker there, and choose Restore.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "The backup is only as private as where you put it: if you choose a cloud folder such as " +
                            "Google Drive, it is uploaded there.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Android won't let apps use the top of Downloads or of the phone's storage, so choose " +
                            "or create a folder inside one (for example Downloads/Backups).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { exportPicker.launch(null) }, enabled = !vm.busy) { Text("Back up now") }
                }
            }
            Section("Restore") {
                Text(
                    "Choose the MealTracker-backup folder, or the folder that holds it (the newest backup is used). " +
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

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
