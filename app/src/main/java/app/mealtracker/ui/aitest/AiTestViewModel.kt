package app.mealtracker.ui.aitest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import app.mealtracker.ai.IncomingText
import app.mealtracker.ai.ParseResult
import app.mealtracker.ai.PromptBuilder
import app.mealtracker.ai.ReplyParser
import app.mealtracker.ai.ShareTarget
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Things only the user can see in the other app; ticked on the test screen and put in the report. */
enum class Observation(val text: String) {
    PHOTO_ARRIVED("The photo arrived in the AI app"),
    PROMPT_PREFILLED("The prompt was already in the message box"),
    PASTED_PROMPT("I had to paste the prompt myself"),
    SHARE_OFFERED("The AI app let me share its reply to Meal Tracker"),
}

data class SentRecord(
    val target: ShareTarget,
    val withPhoto: Boolean,
    val textInIntent: Boolean,
    val promptCopied: Boolean,
)

/** Where a reply came from. */
enum class ReplyRoute(val label: String) {
    CLIPBOARD_RESUME("clipboard (on resume)"),
    CLIPBOARD_FOCUS("clipboard (on window focus)"),
    CLIPBOARD_BUTTON("clipboard (button)"),
    SHARE_IN("share to Meal Tracker"),
    PASTE_BOX("paste box"),
}

data class ReceivedReply(val route: ReplyRoute, val chars: Int, val result: ParseResult)

/**
 * Spike screen state (mt-czx.4): send a photo/description to an AI app, get the reply back by
 * any route, and keep a log the user can copy into a report. Android calls live in the screen.
 */
class AiTestViewModel(private val clock: () -> LocalTime = { LocalTime.now() }) : ViewModel() {

    /** The prepared copy of the photo (in the shared cache folder), and a description of it. */
    var photoPath by mutableStateOf<String?>(null); private set
    var photoInfo by mutableStateOf<String?>(null); private set
    var note by mutableStateOf("")
    var target by mutableStateOf(ShareTarget.CLAUDE)
    var includeTextInIntent by mutableStateOf(true)
    var copyPrompt by mutableStateOf(true)
    var pasteBox by mutableStateOf("")

    var lastSent by mutableStateOf<SentRecord?>(null); private set
    var awaitingReply by mutableStateOf(false); private set
    var reply by mutableStateOf<ReceivedReply?>(null); private set
    val observations = mutableStateListOf<Observation>()
    val log = mutableStateListOf<String>()

    val canSend get() = photoInfo != null || note.isNotBlank()

    fun prompt(): String = PromptBuilder.build(note, hasPhoto = photoInfo != null)

    fun addLog(line: String) { log += "${clock().format(TIME)}  $line" }

    fun onPhotoReady(path: String, info: String, source: String) {
        photoPath = path
        photoInfo = info
        addLog("Photo from $source: $info")
    }

    fun clearPhoto() { photoPath = null; photoInfo = null }

    fun onPhotoFailed(message: String) = addLog("Photo failed: $message")

    fun onSent(record: SentRecord) {
        lastSent = record
        awaitingReply = true
        reply = null
        observations.clear()
        addLog(
            "Sent to ${record.target.label}: photo ${yes(record.withPhoto)}, " +
                "prompt in intent ${yes(record.textInIntent)}, prompt copied ${yes(record.promptCopied)}",
        )
    }

    fun onSendFailed(target: ShareTarget, error: String) {
        awaitingReply = false
        addLog("Could not open ${target.label}: $error")
    }

    /** Called with whatever the clipboard holds when the screen resumes, gains focus, or on request. */
    fun onClipboard(text: String?, route: ReplyRoute) {
        val manual = route == ReplyRoute.CLIPBOARD_BUTTON
        if (!awaitingReply && !manual) return
        when {
            text == null -> addLog("${route.label}: empty or not readable")
            PromptBuilder.isOwnPrompt(text) -> addLog("${route.label}: still holds our prompt (reply not copied yet)")
            text.startsWith(REPORT_TITLE) -> addLog("${route.label}: holds the test report")
            else -> accept(text, route)
        }
    }

    fun onShared(incoming: IncomingText) {
        addLog(
            "Share-in from ${incoming.fromPackage ?: "unknown app"}" +
                if (lastSent == null) " (no send in this session: app may have restarted)" else "",
        )
        accept(incoming.text, ReplyRoute.SHARE_IN)
    }

    fun onPasteBox() {
        if (pasteBox.isNotBlank()) accept(pasteBox, ReplyRoute.PASTE_BOX)
    }

    private fun accept(text: String, route: ReplyRoute) {
        val result = ReplyParser.parse(text)
        reply = ReceivedReply(route, text.length, result)
        addLog("${route.label}: ${"%,d".format(text.length)} chars → ${summary(result)}")
        if (result is ParseResult.Ok) awaitingReply = false
    }

    fun toggle(o: Observation) { if (!observations.remove(o)) observations += o }

    fun report(header: List<String>): String = buildString {
        appendLine(REPORT_TITLE)
        header.forEach { appendLine(it) }
        appendLine()
        appendLine("Log:")
        log.forEach { appendLine(it) }
        lastSent?.let {
            appendLine()
            appendLine("What I saw in ${it.target.label}:")
            Observation.entries.forEach { o -> appendLine("[${if (o in observations) "x" else " "}] ${o.text}") }
        }
    }.trimEnd()

    companion object {
        const val REPORT_TITLE = "Meal Tracker AI link test report"
        private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
        private fun yes(b: Boolean) = if (b) "yes" else "no"

        fun summary(r: ParseResult): String = when (r) {
            is ParseResult.Failed -> "not understood (${r.reason})"
            is ParseResult.Ok -> with(r.meal) {
                buildString {
                    append(if (fromJson) "JSON" else "total line only")
                    if (truncated) append(" (cut off, repaired)")
                    append(": ${"%,.0f".format(totalKcal)} kcal")
                    if (items.isNotEmpty()) append(", ${items.size} item${if (items.size == 1) "" else "s"}")
                    scaleReadingG?.let { append(", scale ${"%.0f".format(it)} g") }
                    if (totalMismatch) append(", items add up to ${"%,.0f".format(itemsKcal)}")
                }
            }
        }
    }
}
