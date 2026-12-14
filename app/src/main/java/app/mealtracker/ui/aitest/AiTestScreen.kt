package app.mealtracker.ui.aitest

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.mealtracker.BuildInfo
import app.mealtracker.ai.AiSharer
import app.mealtracker.ai.AppSupport
import app.mealtracker.ai.ParseResult
import app.mealtracker.ai.PhotoPrep
import app.mealtracker.ai.ReplyInbox
import app.mealtracker.ai.ShareTarget
import app.mealtracker.speech.SpeechTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Spike screen (mt-czx.4): tries the round trip to Claude / ChatGPT on the user's phone and
 * produces a report. Nothing here is saved as a meal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTestScreen(vm: AiTestViewModel, sharer: AiSharer, inbox: ReplyInbox, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val support = remember { ShareTarget.entries.mapNotNull { t -> t.packageName?.let { t to sharer.support(it) } }.toMap() }

    // Reply routes 1 and 2: the clipboard, read when we come back. Android 10+ only allows
    // clipboard reads while our window has focus, which can be after ON_RESUME, so try both.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onClipboard(sharer.readClipboard(), ReplyRoute.CLIPBOARD_RESUME) }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) { if (focused) vm.onClipboard(sharer.readClipboard(), ReplyRoute.CLIPBOARD_FOCUS) }

    // Reply route 3: shared into Meal Tracker.
    val incoming by inbox.latest.collectAsState()
    LaunchedEffect(incoming) { inbox.take()?.let(vm::onShared) }

    fun usePhoto(source: Uri, label: String) {
        scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) {
                    sharer.sharedDir.listFiles()?.forEach { it.delete() }
                    PhotoPrep.prepare(context.contentResolver, source, File(sharer.sharedDir, "meal-${System.currentTimeMillis()}.jpg"))
                }
                vm.onPhotoReady(prepared.file.path, PhotoPrep.describe(prepared), label)
            } catch (e: Exception) {
                vm.onPhotoFailed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { usePhoto(it, "gallery") }
    }
    val captureUri = remember { sharer.uriFor(sharer.captureFile) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) usePhoto(captureUri, "camera") else vm.addLog("Camera: no photo taken")
    }

    fun send() {
        val prompt = vm.prompt()
        val photo = vm.photoPath?.let { sharer.uriFor(File(it)) }
        if (vm.copyPrompt) sharer.copyToClipboard("Meal Tracker prompt", prompt)
        val intent = sharer.buildIntent(vm.target, photo, prompt, vm.includeTextInIntent)
        try {
            context.startActivity(intent)
            vm.onSent(SentRecord(vm.target, photo != null, photo == null || vm.includeTextInIntent, vm.copyPrompt))
        } catch (e: ActivityNotFoundException) {
            vm.onSendFailed(vm.target, "no app accepted the share")
        } catch (e: SecurityException) {
            vm.onSendFailed(vm.target, e.message ?: "not allowed")
        }
    }

    fun reportHeader(): List<String> = buildList {
        add("Meal Tracker ${BuildInfo.VERSION} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        support.forEach { (t, s) -> add("${t.label}: ${supportLine(s)}") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI link test") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Checks how a meal photo and request reach Claude or ChatGPT, and how the answer gets back. " +
                    "Nothing on this screen is saved as a meal.",
                style = MaterialTheme.typography.bodyMedium,
            )
            support.forEach { (t, s) ->
                Text("${t.label}: ${supportLine(s)}", style = MaterialTheme.typography.bodySmall)
            }

            Section("1. Meal") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { take.launch(captureUri) }) { Text("Take photo") }
                    OutlinedButton(onClick = {
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Choose photo") }
                }
                vm.photoPath?.let { path ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Thumbnail(path)
                        Column(Modifier.weight(1f)) {
                            Text(vm.photoInfo ?: "", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = vm::clearPhoto) { Text("Remove photo") }
                        }
                    }
                }
                SpeechTextField(
                    value = vm.note, onValueChange = { vm.note = it },
                    label = "Description (optional with a photo)",
                    modifier = Modifier.fillMaxWidth().testTag("note"),
                    append = true, singleLine = false,
                    supportingText = "e.g. \"chicken curry, the bowl weighs 160 g\"",
                )
            }

            Section("2. Send") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShareTarget.entries.forEach { t ->
                        FilterChip(selected = vm.target == t, onClick = { vm.target = t }, label = { Text(t.label) })
                    }
                }
                SwitchRow(
                    "Put the request in the message box",
                    vm.includeTextInIntent || vm.photoPath == null, enabled = vm.photoPath != null,
                ) { vm.includeTextInIntent = it }
                SwitchRow("Also copy the request to the clipboard", vm.copyPrompt) { vm.copyPrompt = it }
                Button(onClick = ::send, enabled = vm.canSend, modifier = Modifier.testTag("send")) {
                    Text("Send to ${vm.target.label}")
                }
                if (!vm.canSend) Text("Add a photo or a description first.", style = MaterialTheme.typography.bodySmall)
            }

            vm.lastSent?.let { sent ->
                Section("3. Get the answer back") {
                    Text(
                        "In ${sent.target.label}: if the request isn't in the message box, paste it. When the answer " +
                            "arrives, either copy the whole answer and come back here, or use Share and pick Meal Tracker.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("What did you see in ${sent.target.label}?", style = MaterialTheme.typography.labelLarge)
                    Observation.entries.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.toggle(o) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = o in vm.observations, onCheckedChange = { vm.toggle(o) })
                            Text(o.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(onClick = { vm.onClipboard(sharer.readClipboard(), ReplyRoute.CLIPBOARD_BUTTON) }) {
                        Text("Read clipboard now")
                    }
                }
            }

            Section("Or paste the answer") {
                OutlinedTextField(
                    value = vm.pasteBox, onValueChange = { vm.pasteBox = it },
                    label = { Text("Answer") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp).testTag("pasteBox"),
                )
                OutlinedButton(onClick = vm::onPasteBox, enabled = vm.pasteBox.isNotBlank()) { Text("Read pasted answer") }
            }

            vm.reply?.let { ReplyCard(it) }

            Section("Test log") {
                if (vm.log.isEmpty()) Text("Nothing yet.", style = MaterialTheme.typography.bodySmall)
                vm.log.forEach { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        sharer.copyToClipboard("Meal Tracker test report", vm.report(reportHeader()))
                        vm.addLog("Report copied to clipboard")
                    }) { Text("Copy report") }
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "Meal Tracker AI link test")
                            .putExtra(Intent.EXTRA_TEXT, vm.report(reportHeader()))
                        context.startActivity(Intent.createChooser(send, "Share report"))
                    }) { Text("Share report") }
                }
            }
        }
    }
}

private fun supportLine(s: AppSupport): String =
    if (!s.installed) "not installed"
    else "version ${s.versionName}; takes photos: ${if (s.imageActivities.isEmpty()) "no" else "yes"}" +
        ", takes text: ${if (s.textActivities.isEmpty()) "no" else "yes"}"

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun Thumbnail(path: String) {
    if (LocalInspectionMode.current) return
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
        }
    }
    bitmap?.let { Image(it, contentDescription = "Meal photo", Modifier.size(96.dp), contentScale = ContentScale.Crop) }
}

@Composable
private fun ReplyCard(reply: ReceivedReply) {
    Section("Answer received via ${reply.route.label}") {
        when (val r = reply.result) {
            is ParseResult.Failed -> Text(r.reason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            is ParseResult.Ok -> with(r.meal) {
                mealName?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Text("%,.0f kcal".format(totalKcal), style = MaterialTheme.typography.headlineSmall)
                scaleReadingG?.let { Text("Scale reading: %.0f g".format(it), style = MaterialTheme.typography.bodyMedium) }
                if (!fromJson) Text("Only a total was found; no item list.", style = MaterialTheme.typography.bodySmall)
                if (items.isNotEmpty()) HorizontalDivider()
                items.forEach { item ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            item.name + (item.grams?.let { " · %.0f g".format(it) } ?: "") +
                                (item.confidence?.let { " · $it" } ?: ""),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        )
                        Text(item.kcal?.let { "%,.0f kcal".format(it) } ?: "?", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (totalMismatch) {
                    Text(
                        "The items add up to %,.0f kcal.".format(itemsKcal),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                }
                notes?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, heightDp = 1400)
@Composable
private fun AiTestPreview() {
    val vm = remember {
        AiTestViewModel { java.time.LocalTime.of(12, 1, 2) }.apply {
            onPhotoReady("/nonexistent.jpg", "2048×1536, 412.3 KB", "camera")
            note = "chicken curry, the bowl weighs 160 g"
            onSent(SentRecord(ShareTarget.CLAUDE, withPhoto = true, textInIntent = true, promptCopied = true))
            onClipboard(
                """Food is about 252 g. ```json
                {"meal_name":"Chicken curry","scale_reading_g":412,"items":[{"name":"chicken curry","grams":252,"kcal":340,"confidence":"med"}],"total_kcal":340}
                ```""",
                ReplyRoute.CLIPBOARD_FOCUS,
            )
        }
    }
    app.mealtracker.ui.theme.MealTrackerTheme {
        AiTestPreviewBody(vm)
    }
}

/** Preview helper: the screen needs Android services, so preview just the answer card and log. */
@Composable
private fun AiTestPreviewBody(vm: AiTestViewModel) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        vm.reply?.let { ReplyCard(it) }
        Section("Test log") {
            vm.log.forEach { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
        }
    }
}
