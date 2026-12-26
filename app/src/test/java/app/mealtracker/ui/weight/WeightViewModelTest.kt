package app.mealtracker.ui.weight

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.data.settings.Units
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import app.mealtracker.domain.WeightParser
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class WeightViewModelTest {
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

    private fun vm() = WeightViewModel(settings, db.weightDao(), today = { today }, now = { 1_000L })

    @Test fun savesSpokenWeightInUsersUnit() {
        runBlocking { settings.update { it.copy(units = Units(weight = WeightUnit.STONE)) } }
        val vm = vm()
        waitForMain { vm.settings.value?.units?.weight == WeightUnit.STONE }
        vm.onInput("eleven stone six")
        assertTrue(vm.parsed is WeightParser.Result.Ok)
        vm.save()
        waitForMain { vm.entries.value.size == 1 }
        val e = vm.entries.value.single()
        assertEquals(UnitConversions.lbToKg(160.0), e.weightKg, 1e-9)
        assertEquals(today.toEpochDay(), e.epochDay)
        assertEquals("", vm.input)
    }

    @Test fun invalidInputIsNotSaved() {
        val vm = vm()
        vm.onInput("7.24")
        assertTrue(vm.parsed is WeightParser.Result.Error)
        vm.save()
        waitForMain { true }
        assertTrue(runBlocking { db.weightDao().all() }.isEmpty())
    }

    @Test fun editAndDelete() {
        val vm = vm()
        vm.onInput("80"); vm.save()
        waitForMain { vm.entries.value.size == 1 }
        vm.startEdit(vm.entries.value.single())
        assertEquals("80 kg", vm.input)
        vm.onInput("79.5")
        vm.onDate(today.minusDays(1))
        vm.save()
        waitForMain { vm.entries.value.singleOrNull()?.weightKg == 79.5 }
        assertEquals(today.minusDays(1).toEpochDay(), vm.entries.value.single().epochDay)
        assertNull(vm.editing)
        vm.delete(vm.entries.value.single())
        waitForMain { vm.entries.value.isEmpty() }
    }

    @Test fun anEmptyEntryMovesToTheNewDayButATypedOrPastOneDoesNot() {
        val next = today.plusDays(1)
        assertEquals(next, vm().apply { onToday(next) }.date)
        assertEquals(today, vm().apply { onInput("72.4"); onToday(next) }.date)
        assertEquals(today.minusDays(3), vm().apply { onDate(today.minusDays(3)); onToday(next) }.date)
    }
}
