package app.mealtracker.ui.weight

import androidx.compose.runtime.getValue
import app.mealtracker.data.deleteUndoably
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.WeightParser
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class WeightViewModel(
    settings: SettingsRepository,
    private val weights: WeightDao,
    private val today: () -> LocalDate = LocalDate::now,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val settings: StateFlow<Settings?> =
        settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val entries: StateFlow<List<WeightEntry>> =
        weights.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var input by mutableStateOf("")
        private set
    var date by mutableStateOf(today())
        private set
    /** The entry being edited, or null when adding. */
    var editing by mutableStateOf<WeightEntry?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    /** The unit a bare number is read in, if switched on the entry sheet; otherwise the settings' unit. */
    var inputUnit by mutableStateOf<WeightUnit?>(null)

    val unit: WeightUnit get() = inputUnit ?: settings.value?.units?.weight ?: WeightUnit.KG

    /** Live interpretation of the input, shown under the field. */
    val parsed: WeightParser.Result? get() = if (input.isBlank()) null else WeightParser.parse(input, unit)

    fun onInput(text: String) { input = text; message = null }
    fun onDate(d: LocalDate) { date = d }

    private var knownToday = today()

    /** The date may have changed while the app stayed open: an entry not started yet moves to the new day. */
    fun onToday(d: LocalDate) {
        if (editing == null && input.isBlank() && date == knownToday) date = d
        knownToday = d
    }

    fun startEdit(entry: WeightEntry) {
        editing = entry
        input = app.mealtracker.domain.UnitConversions.formatWeight(entry.weightKg, unit)
        date = LocalDate.ofEpochDay(entry.epochDay)
        message = null
    }

    fun cancelEdit() {
        editing = null; input = ""; date = today()
    }

    /** A fresh entry, as the quick entry sheet opens. */
    fun reset() { cancelEdit(); inputUnit = null; message = null }

    fun save() {
        val r = parsed as? WeightParser.Result.Ok ?: return
        val e = editing
        viewModelScope.launch {
            if (e == null) {
                weights.insert(WeightEntry(epochDay = date.toEpochDay(), timestamp = timestampFor(date), weightKg = r.kg))
                message = "Saved"
            } else {
                val ts = if (date.toEpochDay() == e.epochDay) e.timestamp else timestampFor(date)
                weights.update(e.copy(epochDay = date.toEpochDay(), timestamp = ts, weightKg = r.kg))
                message = "Updated"
            }
            editing = null; input = ""; date = today()
        }
    }

    /** The weigh-in just deleted, while Undo is offered. */
    var deleted by mutableStateOf<app.mealtracker.data.Deleted?>(null)

    fun delete(entry: WeightEntry) {
        viewModelScope.launch {
            deleted = weights.deleteUndoably(entry)
            if (editing?.id == entry.id) cancelEdit()
        }
    }

    /** Now for today; midday for past dates, so ordering within a day stays sensible. */
    private fun timestampFor(d: LocalDate): Long =
        if (d == today()) now() else d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
