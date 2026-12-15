package app.mealtracker.ui.meal

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealtracker.ai.AiSharer
import app.mealtracker.ai.PhotoPrep
import app.mealtracker.ai.ReplyInbox
import app.mealtracker.ai.ShareTarget
import app.mealtracker.meal.ItemDraft
import app.mealtracker.speech.SpeechTextField
import app.mealtracker.ui.common.DateField
import app.mealtracker.ui.common.Thumbnail
import app.mealtracker.ui.common.rememberPhotoPicker
import java.io.File

private val AI_TARGETS = listOf(ShareTarget.CLAUDE, ShareTarget.CHATGPT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMealScreen(
    vm: AddMealViewModel,
    sharer: AiSharer,
    inbox: ReplyInbox,
    onDone: () -> Unit,
    onBack: () -> Unit,
    /** Where a new meal starts (from the Today screen's quick starts or Log menu): once only. */
    start: app.mealtracker.ui.home.MealStart? = null,
) {
    val context = LocalContext.current
    val installed = remember { AI_TARGETS.associateWith { sharer.support(it.packageName!!).installed } }

    LaunchedEffect(vm.done) { if (vm.done) onDone() }

    // The answer comes back on the clipboard; Android only lets us read it while focused.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused, vm.stage) {
        if (focused && vm.stage == MealStage.WAITING) vm.onClipboard(sharer.readClipboard())
    }
    // Or shared to Meal Tracker.
    val incoming by inbox.latest.collectAsState()
    LaunchedEffect(incoming, vm.stage) {
        incoming?.let { if (vm.onShared(it.text)) inbox.take() }
    }

    val photos = rememberPhotoPicker(
        sharer,
        onReady = { p, _ -> vm.onPhotoReady(p.file.path, PhotoPrep.describe(p)) },
        onError = vm::onPhotoFailed,
    )

    // Open straight at the camera, the description or the by-hand form, once.
    val noteFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start) {
        if (started || start == null || vm.isEdit || vm.stage != MealStage.COMPOSE) return@LaunchedEffect
        started = true
        when (start) {
            app.mealtracker.ui.home.MealStart.PHOTO -> photos.take()
            app.mealtracker.ui.home.MealStart.DESCRIBE -> runCatching { noteFocus.requestFocus() }
            app.mealtracker.ui.home.MealStart.HAND -> vm.enterByHand()
        }
    }

    fun send() {
        val prompt = vm.prompt()
        sharer.copyToClipboard("Meal Tracker request", prompt)
        val photo = vm.photoPath?.let { sharer.uriFor(File(it)) }
        try {
            context.startActivity(sharer.buildIntent(vm.target, photo, prompt, includeText = true))
            vm.onSent()
        } catch (_: ActivityNotFoundException) {
            vm.onSendFailed()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isEdit) "Edit meal" else "Add meal") },
                navigationIcon = { app.mealtracker.ui.common.BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (vm.stage) {
                MealStage.COMPOSE -> Compose(vm, installed, photos.take, photos.choose, ::send, noteFocus)
                MealStage.WAITING -> Waiting(vm, sharer, ::send)
                MealStage.REVIEW -> Review(vm)
            }
        }
    }
}

@Composable
private fun Compose(
    vm: AddMealViewModel,
    installed: Map<ShareTarget, Boolean>,
    takePhoto: () -> Unit,
    choosePhoto: () -> Unit,
    send: () -> Unit,
    noteFocus: androidx.compose.ui.focus.FocusRequester,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = takePhoto) { Text("Take photo") }
        OutlinedButton(onClick = choosePhoto) { Text("Choose photo") }
    }
    vm.photoPath?.let { path ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Thumbnail(path)
            TextButton(onClick = vm::clearPhoto) { Text("Remove photo") }
        }
    }
    SpeechTextField(
        value = vm.note, onValueChange = vm::changeNote,
        label = if (vm.photoPath == null) "What did you eat?" else "Anything to add? (optional)",
        modifier = Modifier.fillMaxWidth().focusRequester(noteFocus).testTag("note"),
        append = true, singleLine = false,
        supportingText = "e.g. \"chicken curry, the bowl weighs 160 g\" or \"two slices of toast with butter\"",
    )

    Text("Estimate with", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AI_TARGETS.forEach { t ->
            val ok = installed[t] == true
            FilterChip(
                selected = vm.target == t, onClick = { vm.chooseTarget(t) }, enabled = ok,
                label = { Text(if (ok) t.label else "${t.label} (not installed)") },
            )
        }
    }
    val targetInstalled = installed[vm.target] == true
    Button(onClick = send, enabled = vm.canSend && targetInstalled, modifier = Modifier.testTag("send")) {
        Text("Send to ${vm.target.label}")
    }
    Text(
        when {
            !vm.canSend -> "Take or choose a photo, or say or type what you ate."
            !targetInstalled -> "${vm.target.label} isn't installed on this phone."
            else -> "${vm.target.label} opens with the photo. The request is copied for you to paste there."
        },
        style = MaterialTheme.typography.bodySmall,
    )
    OutlinedButton(onClick = vm::enterByHand) { Text("Enter calories myself") }
    vm.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun Waiting(vm: AddMealViewModel, sharer: AiSharer, send: () -> Unit) {
    val app = vm.target.label
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("In $app", style = MaterialTheme.typography.titleMedium)
            Text("1. Paste the request into the message box (long-press, then Paste) and send it.")
            Text("2. When the answer arrives, tap the copy button on its code block.")
            Text("3. Come back here. The answer is read automatically.")
        }
    }
    vm.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { vm.onClipboard(sharer.readClipboard(), manual = true) }) { Text("Read clipboard") }
        OutlinedButton(onClick = send) { Text("Open $app again") }
    }

    var pasted by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = pasted, onValueChange = { pasted = it },
        label = { Text("Or paste the answer here") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp).testTag("pasteBox"),
    )
    OutlinedButton(onClick = { vm.onPaste(pasted) }, enabled = pasted.isNotBlank()) { Text("Use pasted answer") }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = vm::backToCompose) { Text("Change photo or description") }
        TextButton(onClick = vm::enterByHand) { Text("Enter calories myself") }
    }
}

@Composable
private fun Review(vm: AddMealViewModel) {
    val draft = vm.draft
    var confirmDelete by remember { mutableStateOf(false) }

    vm.shownPhoto?.let { Thumbnail(it, size = 140.dp) }
    OutlinedTextField(
        value = draft.name, onValueChange = vm::setName, label = { Text("Meal") },
        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mealName"),
    )
    DateField("Date", vm.date, onPick = vm::pickDate, modifier = Modifier.fillMaxWidth())
    draft.scaleReadingG?.let {
        Text("Scale reading: %.0f g".format(it), style = MaterialTheme.typography.bodyMedium)
    }

    Text("Foods", style = MaterialTheme.typography.titleMedium)
    if (draft.items.any { it.kcalPerGram != null }) {
        Text("Changing a food's grams updates its kcal.", style = MaterialTheme.typography.bodySmall)
    }
    draft.items.forEachIndexed { i, item -> ItemRow(i, item, i in vm.badItems, vm) }
    TextButton(onClick = vm::addItem) { Text("Add food") }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            "%,.0f kcal".format(draft.totalKcal),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("total"),
        )
    }
    draft.aiTotalKcal?.let {
        Text("The AI's own total was %,.0f kcal; the foods above add up differently.".format(it), style = MaterialTheme.typography.bodySmall)
    }
    OutlinedTextField(
        value = draft.notes, onValueChange = vm::setNotes, label = { Text("Notes") },
        modifier = Modifier.fillMaxWidth(),
    )
    vm.reviewError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = vm::save, modifier = Modifier.testTag("save")) { Text("Save meal") }
        if (vm.isEdit) OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete") }
        else TextButton(onClick = vm::backToCompose) { Text("Start again") }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this meal?") },
            text = { Text("${draft.name.ifBlank { "This meal" }} and its photo will be removed.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ItemRow(index: Int, item: ItemDraft, bad: Boolean, vm: AddMealViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = item.name, onValueChange = { v -> vm.updateItem(index) { it.copy(name = v) } },
                label = { Text("Food") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                OutlinedTextField(
                    value = item.grams, onValueChange = { v -> vm.updateItem(index) { it.withGrams(v) } },
                    label = { Text("g") }, singleLine = true, isError = bad, keyboardOptions = number,
                    modifier = Modifier.width(100.dp).testTag("grams$index"),
                )
                OutlinedTextField(
                    value = item.kcal, onValueChange = { v -> vm.updateItem(index) { it.withKcal(v) } },
                    label = { Text("kcal") }, singleLine = true, isError = bad, keyboardOptions = number,
                    modifier = Modifier.width(110.dp).testTag("kcal$index"),
                )
                Column(Modifier.weight(1f)) {
                    item.confidence?.let { Text("AI confidence: $it", style = MaterialTheme.typography.bodySmall) }
                    TextButton(onClick = { vm.removeItem(index) }) { Text("Remove") }
                }
            }
        }
    }
}
