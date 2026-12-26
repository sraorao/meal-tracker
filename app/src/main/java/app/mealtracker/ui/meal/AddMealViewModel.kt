package app.mealtracker.ui.meal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.ai.ParseResult
import app.mealtracker.ai.PromptBuilder
import app.mealtracker.ai.ReplyParser
import app.mealtracker.ai.ShareTarget
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealDao
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealWithItems
import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.meal.ItemDraft
import app.mealtracker.meal.MealDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class MealStage { COMPOSE, WAITING, REVIEW }

/**
 * Adding a meal: describe it (photo and/or words) → send to the AI app → bring the answer back
 * → review and save. Also edits a saved meal ([mealId] ≠ 0), starting at review.
 *
 * The stage, photo, description, chosen app and the AI answer are kept in [handle], so the
 * flow survives Android stopping the app while you're in Claude or ChatGPT.
 */
class AddMealViewModel(
    private val handle: SavedStateHandle,
    private val settings: SettingsRepository,
    private val meals: MealDao,
    private val photoDir: File,
    private val mealId: Long = 0,
    /** For a new meal logged from a past day's screen. */
    initialDate: LocalDate? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    val isEdit get() = mealId != 0L

    var stage by mutableStateOf(handle.get<String>(K_STAGE)?.let(MealStage::valueOf) ?: MealStage.COMPOSE); private set
    var photoPath by mutableStateOf(handle.get<String>(K_PHOTO)); private set
    var photoInfo by mutableStateOf(handle.get<String>(K_PHOTO_INFO)); private set
    var note by mutableStateOf(handle.get<String>(K_NOTE) ?: "")
        private set
    var target by mutableStateOf(handle.get<String>(K_TARGET)?.let(ShareTarget::valueOf) ?: ShareTarget.CLAUDE)
        private set

    var draft by mutableStateOf(MealDraft()); private set
    /** What "today" was when this meal was started; kept so a restart after midnight can tell. */
    private var knownToday: LocalDate =
        handle.get<Long>(K_TODAY)?.let(LocalDate::ofEpochDay) ?: today().also { handle[K_TODAY] = it.toEpochDay() }
    var date by mutableStateOf(handle.get<Long>(K_DATE)?.let(LocalDate::ofEpochDay) ?: initialDate ?: knownToday); private set

    /** Guidance or a problem with the answer, shown while waiting. */
    var message by mutableStateOf<String?>(null); private set
    var reviewError by mutableStateOf<String?>(null); private set
    var badItems by mutableStateOf(emptySet<Int>()); private set
    var existing by mutableStateOf<MealWithItems?>(null); private set
    /** Saved or deleted: the screen closes. */
    var done by mutableStateOf(false); private set

    private var reply: String? = handle.get<String>(K_REPLY)
    private var source: MealSource = handle.get<String>(K_SOURCE)?.let(MealSource::valueOf) ?: MealSource.MANUAL
    private var lastClipboard: String? = null

    init {
        when {
            isEdit -> viewModelScope.launch {
                meals.get(mealId)?.let {
                    existing = it
                    draft = MealDraft.fromSaved(it)
                    date = LocalDate.ofEpochDay(it.meal.epochDay)
                    moveTo(MealStage.REVIEW)
                }
            }
            stage == MealStage.REVIEW -> {
                // Restored after the app was stopped: rebuild the review from the saved answer.
                val r = reply?.let(ReplyParser::parse)
                draft = if (r is ParseResult.Ok) MealDraft.fromParsed(r.meal) else manualDraft()
            }
            handle.get<String>(K_TARGET) == null -> viewModelScope.launch {
                val app = settings.current().aiApp
                if (handle.get<String>(K_TARGET) == null) chooseTarget(if (app == AiApp.CHATGPT) ShareTarget.CHATGPT else ShareTarget.CLAUDE)
            }
        }
    }

    // ---- Compose ----

    val canSend get() = photoPath != null || note.isNotBlank()

    /** The date may have changed while the app stayed open: a meal not started yet moves to the new day. */
    fun onToday(d: LocalDate) {
        if (isEdit || d == knownToday || stage != MealStage.COMPOSE || canSend) return
        if (date == knownToday) pickDate(d)
        knownToday = d; handle[K_TODAY] = d.toEpochDay()
    }

    fun changeNote(text: String) { note = text; handle[K_NOTE] = text }

    fun chooseTarget(t: ShareTarget) { target = t; handle[K_TARGET] = t.name }

    fun onPhotoReady(path: String, info: String) {
        photoPath = path; photoInfo = info
        handle[K_PHOTO] = path; handle[K_PHOTO_INFO] = info
    }

    fun clearPhoto() {
        photoPath = null; photoInfo = null
        handle[K_PHOTO] = null; handle[K_PHOTO_INFO] = null
    }

    fun onPhotoFailed(error: String) { message = "Couldn't use that photo: $error" }

    fun prompt(): String = PromptBuilder.build(note, hasPhoto = photoPath != null)

    /** The AI app has been opened with the photo/request, and the request copied. */
    fun onSent() {
        lastClipboard = null
        message = null
        moveTo(MealStage.WAITING)
        val app = if (target == ShareTarget.CHATGPT) AiApp.CHATGPT else AiApp.CLAUDE
        viewModelScope.launch { settings.update { if (it.aiApp == app) it else it.copy(aiApp = app) } }
    }

    fun onSendFailed() { message = "Couldn't open ${target.label}. Is it installed?" }

    fun enterByHand() {
        reply = null; handle[K_REPLY] = null
        source = MealSource.MANUAL; handle[K_SOURCE] = source.name
        draft = manualDraft()
        moveTo(MealStage.REVIEW)
    }

    private fun manualDraft(): MealDraft {
        val label = note.trim().takeIf { it.isNotEmpty() && it.length <= 40 } ?: ""
        return MealDraft(name = label, items = listOf(ItemDraft(name = label)))
    }

    // ---- Waiting for the answer ----

    /** Clipboard contents when the screen regains focus (or on request) while waiting. */
    fun onClipboard(text: String?, manual: Boolean = false) {
        if (stage != MealStage.WAITING) return
        if (text == null) {
            if (manual) message = "The clipboard is empty."
            return
        }
        if (!manual && text == lastClipboard) return
        lastClipboard = text
        if (PromptBuilder.isOwnPrompt(text)) {
            message = "In ${target.label}, paste the request and send it. When the answer arrives, " +
                "tap the copy button on its code block, then come back here."
            return
        }
        accept(text, sourceFor(target))
    }

    /** Text shared into Meal Tracker. Ignored when editing a saved meal. */
    fun onShared(text: String): Boolean {
        if (isEdit || stage == MealStage.REVIEW) return false
        accept(text, sourceFor(target))
        return true
    }

    fun onPaste(text: String) {
        if (text.isNotBlank()) accept(text, sourceFor(target))
    }

    private fun accept(text: String, from: MealSource) {
        when (val r = ReplyParser.parse(text)) {
            is ParseResult.Failed -> { message = r.reason; if (stage == MealStage.COMPOSE) moveTo(MealStage.WAITING) }
            is ParseResult.Ok -> {
                if (MealDraft.isNoFood(r.meal)) {
                    message = "The answer found no food" + (r.meal.notes?.let { ": $it" } ?: ".")
                    if (stage == MealStage.COMPOSE) moveTo(MealStage.WAITING)
                    return
                }
                reply = text; handle[K_REPLY] = text
                source = from; handle[K_SOURCE] = from.name
                draft = MealDraft.fromParsed(r.meal)
                message = null
                moveTo(MealStage.REVIEW)
            }
        }
    }

    fun backToCompose() { message = null; moveTo(MealStage.COMPOSE) }

    // ---- Review ----

    fun setName(s: String) { draft = draft.copy(name = s) }
    fun setNotes(s: String) { draft = draft.copy(notes = s) }
    fun pickDate(d: LocalDate) { date = d; handle[K_DATE] = d.toEpochDay() }

    fun updateItem(index: Int, change: (ItemDraft) -> ItemDraft) {
        draft = draft.copy(items = draft.items.mapIndexed { i, it -> if (i == index) change(it) else it })
        badItems = badItems - index
    }

    fun addItem() { draft = draft.copy(items = draft.items + ItemDraft()) }

    fun removeItem(index: Int) {
        draft = draft.copy(items = draft.items.filterIndexed { i, _ -> i != index })
        badItems = emptySet()
    }

    fun save() {
        val old = existing?.meal
        val day = date.toEpochDay()
        val timestamp = when {
            old != null && old.epochDay == day -> old.timestamp
            date == today() -> nowMillis()
            else -> date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        val base = (old ?: Meal(
            epochDay = day, timestamp = timestamp, name = "", totalKcal = 0.0,
            description = note.trim().ifEmpty { null }, source = source, rawReply = reply,
        )).copy(epochDay = day, timestamp = timestamp)

        when (val c = draft.check(base)) {
            is MealDraft.Check.Invalid -> { reviewError = c.message; badItems = c.badItems }
            is MealDraft.Check.Ok -> viewModelScope.launch {
                reviewError = null
                if (old != null) {
                    meals.updateWithItems(c.meal, c.items)
                } else {
                    val photoFile = photoPath?.let { keepPhoto(File(it)) }
                    meals.insertWithItems(c.meal.copy(photoFile = photoFile), c.items)
                    clearPending()
                }
                done = true
            }
        }
    }

    fun delete() {
        val m = existing ?: return
        viewModelScope.launch {
            meals.deleteMeal(m.meal)
            m.meal.photoFile?.let { withContext(Dispatchers.IO) { File(photoDir, it).delete() } }
            done = true
        }
    }

    /** The AI app's whole answer, if this meal came from one. */
    val aiAnswer: String? get() = reply ?: existing?.meal?.rawReply

    /** "Claude" or "ChatGPT" for an AI estimate; null when entered by hand. */
    val aiName: String?
        get() = when (existing?.meal?.source ?: source) {
            MealSource.CLAUDE -> "Claude"; MealSource.CHATGPT -> "ChatGPT"; MealSource.MANUAL -> null
        }

    /** Photo of the meal being edited, or the one about to be sent. */
    val shownPhoto: String?
        get() = existing?.meal?.photoFile?.let { File(photoDir, it).path } ?: photoPath

    /** Copies the shared-cache photo into the app's private photo folder; returns the file name. */
    private suspend fun keepPhoto(src: File): String? = withContext(Dispatchers.IO) {
        if (!src.exists()) return@withContext null
        val name = "meal-${UUID.randomUUID()}.jpg"
        photoDir.mkdirs()
        src.copyTo(File(photoDir, name))
        name
    }

    private fun clearPending() {
        listOf(K_STAGE, K_PHOTO, K_PHOTO_INFO, K_NOTE, K_REPLY, K_SOURCE, K_DATE, K_TODAY).forEach { handle.remove<Any>(it) }
    }

    private fun moveTo(s: MealStage) { stage = s; handle[K_STAGE] = s.name }

    private fun sourceFor(t: ShareTarget) = MealDraft.sourceFor(t.packageName)

    companion object {
        private const val K_STAGE = "stage"
        private const val K_PHOTO = "photo"
        private const val K_PHOTO_INFO = "photoInfo"
        private const val K_NOTE = "note"
        private const val K_TARGET = "target"
        private const val K_REPLY = "reply"
        private const val K_SOURCE = "source"
        private const val K_DATE = "date"
        private const val K_TODAY = "today"
    }
}
