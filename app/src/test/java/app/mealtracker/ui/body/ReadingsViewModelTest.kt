package app.mealtracker.ui.body

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.HeartRateSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.db.RestingHeartRate
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.Units
import app.mealtracker.domain.Parsed
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class ReadingsViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private val today = LocalDate.of(2026, 12, 14)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
    }

    @After fun tearDown() = db.close()

    @Test fun waistInInchesSavedInCm() {
        runBlocking { settings.update { it.copy(units = Units(height = HeightUnit.FEET_INCHES)) } }
        val vm = ReadingsViewModel(settings, ReadingKind.Waist(db.bodyDao()), today = { today }, now = { 1L })
        waitForMain { vm.settings.value?.units?.height == HeightUnit.FEET_INCHES }
        vm.onInput("thirty six")
        assertEquals("36 in", vm.kind.format((vm.parsed as Parsed.Ok).value, vm.settings.value))
        vm.save()
        waitForMain { vm.entries.value.size == 1 }
        assertEquals(36 * 2.54, runBlocking { db.bodyDao().allWaists() }.single().waistCm, 1e-9)

        vm.startEdit(vm.entries.value.single())
        assertEquals("36 in", vm.input)
        vm.onInput("35.5"); vm.save()
        waitForMain { vm.entries.value.singleOrNull()?.value?.let { kotlin.math.abs(it - 35.5 * 2.54) < 1e-9 } == true }
        vm.delete(vm.entries.value.single())
        waitForMain { vm.entries.value.isEmpty() }
    }

    @Test fun bandHeartRateEditedOrDeletedIsNotAddedAgain() {
        runBlocking {
            db.bodyDao().insertHeartRate(RestingHeartRate(epochDay = today.toEpochDay(), timestamp = 1, bpm = 61, source = HeartRateSource.BAND, externalId = "rhr:2026-12-14"))
            db.bodyDao().insertHeartRate(RestingHeartRate(epochDay = today.toEpochDay() - 1, timestamp = 0, bpm = 64, source = HeartRateSource.BAND_ESTIMATE, externalId = "rhr:2026-12-13"))
        }
        val vm = ReadingsViewModel(settings, ReadingKind.HeartRate(db.bodyDao()), today = { today }, now = { 1L })
        waitForMain { vm.entries.value.size == 2 }
        assertEquals("from your band", vm.entries.value.first().origin)

        vm.startEdit(vm.entries.value.first())
        vm.onInput("58"); vm.save()
        waitForMain { vm.entries.value.first().origin == null }
        val edited = runBlocking { db.bodyDao().allHeartRates() }.first { it.epochDay == today.toEpochDay() }
        assertEquals(58, edited.bpm)
        assertEquals(HeartRateSource.MANUAL, edited.source)
        assertNull(edited.externalId)

        vm.delete(vm.entries.value.last())
        waitForMain { vm.entries.value.size == 1 }
        assertEquals(setOf("rhr:2026-12-14", "rhr:2026-12-13"), runBlocking { db.bodyDao().dismissedIds() }.toSet())
    }

    @Test fun anEmptyEntryMovesToTheNewDayButATypedOneDoesNot() {
        val next = today.plusDays(1)
        fun vm() = ReadingsViewModel(settings, ReadingKind.Waist(db.bodyDao()), today = { today }, now = { 1L })
        assertEquals(next, vm().apply { onToday(next) }.date)
        assertEquals(today, vm().apply { onInput("94"); onToday(next) }.date)
    }
}
