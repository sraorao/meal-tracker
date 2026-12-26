package app.mealtracker.ui.body

import androidx.compose.runtime.getValue
import app.mealtracker.data.Deleted
import app.mealtracker.data.deleteUndoably
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.data.db.BodyDao
import app.mealtracker.data.db.DismissedWorkout
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.db.WaistEntry
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.domain.MeasureParser
import app.mealtracker.domain.Parsed
import app.mealtracker.domain.UnitConversions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** One stored reading, whatever it measures. */
data class Reading(
    val id: Long,
    val date: LocalDate,
    val timestamp: Long,
    /** cm for waist, bpm for heart rate. */
    val value: Double,
    /** e.g. "from your band"; null for your own. */
    val origin: String? = null,
)

/** The two kinds of reading: how they're stored, read from text and shown. */
sealed interface ReadingKind {
    val title: String
    fun observe(): Flow<List<Reading>>
    suspend fun add(epochDay: Long, timestamp: Long, value: Double)
    suspend fun update(r: Reading, epochDay: Long, timestamp: Long, value: Double)
    suspend fun delete(r: Reading): Deleted
    fun parse(text: String, settings: Settings?): Parsed
    fun format(value: Double, settings: Settings?): String
    fun example(settings: Settings?): String
    fun label(editing: Boolean): String

    class Waist(private val dao: BodyDao) : ReadingKind {
        override val title = "Waist"
        private fun unit(s: Settings?) = s?.units?.height ?: HeightUnit.CM
        override fun observe() = dao.observeWaists().map { list ->
            list.map { Reading(it.id, LocalDate.ofEpochDay(it.epochDay), it.timestamp, it.waistCm) }
        }
        override suspend fun add(epochDay: Long, timestamp: Long, value: Double) {
            dao.insertWaist(WaistEntry(epochDay = epochDay, timestamp = timestamp, waistCm = value))
        }
        override suspend fun update(r: Reading, epochDay: Long, timestamp: Long, value: Double) {
            dao.updateWaist(WaistEntry(id = r.id, epochDay = epochDay, timestamp = timestamp, waistCm = value))
        }
        override suspend fun delete(r: Reading): Deleted =
            dao.deleteUndoably(WaistEntry(id = r.id, epochDay = r.date.toEpochDay(), timestamp = r.timestamp, waistCm = r.value))
        override fun parse(text: String, settings: Settings?) = MeasureParser.waist(text, unit(settings))
        override fun format(value: Double, settings: Settings?) = UnitConversions.formatLength(value, unit(settings))
        override fun example(settings: Settings?) =
            if (unit(settings) == HeightUnit.CM) "e.g. 92 (cm), or 36 inches" else "e.g. 36 (inches), or 92 cm"
        override fun label(editing: Boolean) = if (editing) "Edit waist" else "Type or say your waist measurement"
    }

    class HeartRate(private val dao: BodyDao, private val clock: () -> Long = System::currentTimeMillis) : ReadingKind {
        override val title = "Resting heart rate"
        private val stored = mutableMapOf<Long, RestingHeartRate>()
        override fun observe() = dao.observeHeartRates().map { list ->
            stored.clear(); list.forEach { stored[it.id] = it }
            list.map {
                Reading(
                    it.id, LocalDate.ofEpochDay(it.epochDay), it.timestamp, it.bpm.toDouble(),
                    origin = when (it.source) {
                        HeartRateSource.MANUAL -> null
                        HeartRateSource.BAND -> "from your band"
                        HeartRateSource.BAND_ESTIMATE -> "worked out from your band's readings"
                    },
                )
            }
        }
        override suspend fun add(epochDay: Long, timestamp: Long, value: Double) {
            dao.insertHeartRate(RestingHeartRate(epochDay = epochDay, timestamp = timestamp, bpm = value.toInt()))
        }
        /** Editing a band reading makes it your own, and the band's value for that day isn't added again. */
        override suspend fun update(r: Reading, epochDay: Long, timestamp: Long, value: Double) {
            val old = stored[r.id] ?: return
            old.externalId?.let { dao.dismiss(DismissedWorkout(it, clock())) }
            dao.updateHeartRate(
                old.copy(epochDay = epochDay, timestamp = timestamp, bpm = value.toInt(), source = HeartRateSource.MANUAL, externalId = null),
            )
        }
        override suspend fun delete(r: Reading): Deleted {
            val old = stored.getValue(r.id)
            return dao.deleteUndoably(old, clock)
        }
        override fun parse(text: String, settings: Settings?) = MeasureParser.heartRate(text)
        override fun format(value: Double, settings: Settings?) = "${value.toInt()} bpm"
        override fun example(settings: Settings?) = "e.g. 58 (beats a minute)"
        override fun label(editing: Boolean) = if (editing) "Edit resting heart rate" else "Type or say your resting heart rate"
    }
}

/** Adding, editing and deleting waist measurements or resting heart rates. */
class ReadingsViewModel(
    settings: SettingsRepository,
    val kind: ReadingKind,
    private val today: () -> LocalDate = LocalDate::now,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val settings: StateFlow<Settings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val entries: StateFlow<List<Reading>> = kind.observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var input by mutableStateOf(""); private set
    var date by mutableStateOf(today()); private set
    var editing by mutableStateOf<Reading?>(null); private set
    var message by mutableStateOf<String?>(null); private set

    /** The unit a bare waist number is read in, if switched on the entry sheet. */
    var inputHeightUnit by mutableStateOf<HeightUnit?>(null)

    /** The settings, with the entry sheet's unit if one was chosen. */
    val inputSettings: Settings?
        get() = settings.value?.let { s -> inputHeightUnit?.let { s.copy(units = s.units.copy(height = it)) } ?: s }

    val parsed: Parsed? get() = if (input.isBlank()) null else kind.parse(input, inputSettings)

    fun onInput(text: String) { input = text; message = null }
    fun onDate(d: LocalDate) { date = d }

    private var knownToday = today()

    /** The date may have changed while the app stayed open: an entry not started yet moves to the new day. */
    fun onToday(d: LocalDate) {
        if (editing == null && input.isBlank() && date == knownToday) date = d
        knownToday = d
    }

    fun startEdit(r: Reading) {
        editing = r
        input = kind.format(r.value, settings.value)
        date = r.date
        message = null
    }

    fun cancelEdit() { editing = null; input = ""; date = today() }

    /** A fresh entry, as the quick entry sheet opens. */
    fun reset() { cancelEdit(); inputHeightUnit = null; message = null }

    fun save() {
        val value = (parsed as? Parsed.Ok)?.value ?: return
        val e = editing
        viewModelScope.launch {
            if (e == null) {
                kind.add(date.toEpochDay(), timestampFor(date), value)
                message = "Saved"
            } else {
                val ts = if (date == e.date) e.timestamp else timestampFor(date)
                kind.update(e, date.toEpochDay(), ts, value)
                message = "Updated"
            }
            editing = null; input = ""; date = today()
        }
    }

    /** The reading just deleted, while Undo is offered. */
    var deleted by mutableStateOf<Deleted?>(null)

    fun delete(r: Reading) {
        viewModelScope.launch {
            deleted = kind.delete(r)
            if (editing?.id == r.id) cancelEdit()
        }
    }

    private fun timestampFor(d: LocalDate): Long =
        if (d == today()) now() else d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
