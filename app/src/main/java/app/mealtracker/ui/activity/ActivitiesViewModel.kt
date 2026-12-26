package app.mealtracker.ui.activity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.activity.ActivityCatalog
import app.mealtracker.activity.ActivityLogger
import app.mealtracker.activity.ActivityTextParser
import app.mealtracker.activity.MetActivity
import app.mealtracker.data.db.ActivityDao
import app.mealtracker.data.db.ActivityEntry
import app.mealtracker.data.db.ActivityPreset
import app.mealtracker.data.db.ActivitySource
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.data.deleteUndoably
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A default activity being created or edited. */
data class PresetDraft(
    val id: Long = 0,
    val name: String = "",
    val activity: MetActivity? = null,
    val minutes: String = "30",
    val daysMask: Int = 0,
    val autoLog: Boolean = false,
) {
    val isValid: Boolean get() = name.isNotBlank() && activity != null && (minutes.toIntOrNull() ?: 0) in 1..1440
}

class ActivitiesViewModel(
    val catalog: ActivityCatalog,
    private val parser: ActivityTextParser,
    private val logger: ActivityLogger,
    private val dao: ActivityDao,
    /** The day shown (activities are listed and logged for it). */
    today: () -> LocalDate = LocalDate::now,
    /** The actual date, for automatic activities. */
    private val realToday: () -> LocalDate = today,
) : ViewModel() {
    /** The day activities are listed and logged for. */
    var day by mutableStateOf(today())
        private set
    private val shownDay = MutableStateFlow(day)
    private var knownToday = realToday()

    /** The date may have changed while the app stayed open: today's list moves on, unless an activity is half entered. */
    fun onToday(d: LocalDate) {
        if (day == knownToday && input.isBlank() && selected == null) { day = d; shownDay.value = d }
        knownToday = d
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val entries: StateFlow<List<ActivityEntry>> =
        shownDay.flatMapLatest { dao.observeDay(it.toEpochDay()) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val presets: StateFlow<List<ActivityPreset>> =
        dao.observePresets().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var input by mutableStateOf("")
        private set
    /** Top matches for the current input. */
    var matches by mutableStateOf<List<MetActivity>>(emptyList())
        private set
    var selected by mutableStateOf<MetActivity?>(null)
        private set
    var minutes by mutableStateOf("")
        private set
    /** Optional kcal typed by the user instead of the calculated value. */
    var manualKcal by mutableStateOf("")
        private set
    var weightKg by mutableStateOf<Double?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var draft by mutableStateOf<PresetDraft?>(null)
        private set

    init {
        viewModelScope.launch { weightKg = logger.currentWeightKg() }
    }

    fun onInput(text: String) {
        input = text
        message = null
        val p = parser.parse(text)
        matches = p.matches.map { it.activity }
        selected = matches.firstOrNull()
        if (p.minutes != null) minutes = p.minutes.toString()
        if (text.isBlank()) { minutes = ""; manualKcal = "" }
    }

    fun select(a: MetActivity) { selected = a }
    fun onMinutes(text: String) { minutes = text.filter { it.isDigit() }.take(4) }
    fun onManualKcal(text: String) { manualKcal = text.filter { it.isDigit() || it == '.' }.take(6) }

    /** kcal that will be logged, or null if it can't be worked out yet. */
    val previewKcal: Double?
        get() = manualKcal.toDoubleOrNull()
            ?: run {
                val a = selected ?: return null
                val m = minutes.toIntOrNull()?.takeIf { it > 0 } ?: return null
                weightKg?.let { CalorieEngine.activityKcal(a.met, it, m.toDouble()) }
            }

    val canAdd: Boolean
        get() = (minutes.toIntOrNull() ?: 0) > 0 && (selected != null || manualKcal.toDoubleOrNull() != null) && previewKcal != null

    fun add() {
        if (!canAdd) return
        val a = selected
        val m = minutes.toInt()
        val description = a?.name ?: input.trim().ifBlank { "Activity" }
        val d = day
        viewModelScope.launch {
            logger.log(description, a?.met ?: 0.0, m, d, kcalOverride = manualKcal.toDoubleOrNull())
            message = "Added $description"
            input = ""; matches = emptyList(); selected = null; minutes = ""; manualKcal = ""
        }
    }

    /** The entry just deleted, while Undo is offered. */
    var deleted by mutableStateOf<app.mealtracker.data.Deleted?>(null)

    fun deleteEntry(e: ActivityEntry) = viewModelScope.launch {
        deleted = dao.deleteUndoably(e)
    }

    fun addPresetNow(p: ActivityPreset) = viewModelScope.launch {
        logger.logPreset(p, day, ActivitySource.PRESET_TAP)
        message = "Added ${p.name}"
    }

    // Default activities

    fun newPreset() {
        draft = PresetDraft(activity = selected, name = selected?.name.orEmpty(), minutes = minutes.ifBlank { "30" })
    }

    fun editPreset(p: ActivityPreset) {
        draft = PresetDraft(
            id = p.id, name = p.name,
            activity = catalog.activities.firstOrNull { it.met == p.met && it.name == p.name }
                ?: MetActivity(code = "", met = p.met, name = p.name, category = ""),
            minutes = p.minutes.toString(), daysMask = p.daysMask, autoLog = p.autoLog,
        )
    }

    fun editDraft(change: (PresetDraft) -> PresetDraft) { draft = draft?.let(change) }
    fun cancelDraft() { draft = null }

    fun saveDraft() {
        val d = draft?.takeIf { it.isValid } ?: return
        val preset = ActivityPreset(
            id = d.id, name = d.name.trim(), met = d.activity!!.met, minutes = d.minutes.toInt(),
            daysMask = d.daysMask, autoLog = d.autoLog && d.daysMask != 0,
        )
        viewModelScope.launch {
            if (d.id == 0L) dao.insertPreset(preset) else dao.updatePreset(preset)
            draft = null
            logger.autoLog(realToday())   // a new automatic activity for today appears straight away
        }
    }

    fun deleteDraftPreset() {
        val d = draft ?: return
        viewModelScope.launch {
            presets.value.firstOrNull { it.id == d.id }?.let { dao.deletePreset(it) }
            draft = null
        }
    }
}
