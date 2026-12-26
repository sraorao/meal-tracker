package app.mealtracker.ui.meal

import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.mealtracker.ai.PromptBuilder
import app.mealtracker.ai.ShareTarget
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealTrackerDatabase
import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.SettingsRepository
import app.mealtracker.testutil.waitForMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class AddMealViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: MealTrackerDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var photoDir: File
    private val today = LocalDate.of(2026, 12, 14)

    private val answer = """Here's the estimate.
        ```json
        {"meal_name":"Toast and eggs","scale_reading_g":null,"items":[{"name":"toast","grams":60,"kcal":160},{"name":"fried eggs","grams":100,"kcal":190}],"total_kcal":350,"notes":null}
        ```"""

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MealTrackerDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository.fromFile(tmp.root.resolve("s.json"), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        photoDir = tmp.newFolder("photos")
    }

    @After fun tearDown() = db.close()

    private fun vm(handle: SavedStateHandle = SavedStateHandle(), mealId: Long = 0) =
        AddMealViewModel(handle, settings, db.mealDao(), photoDir, mealId, today = { today }, nowMillis = { 1_000L })

    @Test fun photoToClaudeToClipboardToSaved() {
        val handle = SavedStateHandle()
        val vm = vm(handle)
        val photo = tmp.newFile("shared.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        vm.onPhotoReady(photo.path, "2048×1536")
        vm.changeNote("eggs on toast")
        assertTrue(vm.prompt().contains("in this photo"))
        vm.chooseTarget(ShareTarget.CHATGPT)
        vm.onSent()
        assertEquals(MealStage.WAITING, vm.stage)
        waitForMain { runBlocking { settings.current().aiApp } == AiApp.CHATGPT }

        // Back from ChatGPT before copying the answer: the request is still on the clipboard.
        vm.onClipboard(vm.prompt())
        assertEquals(MealStage.WAITING, vm.stage)
        assertTrue(vm.message!!.contains("copy button"))

        vm.onClipboard(answer)
        assertEquals(MealStage.REVIEW, vm.stage)
        assertEquals(350.0, vm.draft.totalKcal, 0.0)

        vm.updateItem(1) { it.withGrams("50") }  // only one egg
        assertEquals(255.0, vm.draft.totalKcal, 0.0)
        vm.save()
        waitForMain { vm.done }

        val saved = runBlocking { db.mealDao().allMeals() }.single()
        assertEquals("Toast and eggs", saved.name)
        assertEquals(255.0, saved.totalKcal, 0.0)
        assertEquals(MealSource.CHATGPT, saved.source)
        assertEquals("eggs on toast", saved.description)
        assertEquals(today.toEpochDay(), saved.epochDay)
        assertEquals(1_000L, saved.timestamp)
        assertTrue(saved.rawReply!!.contains("Toast and eggs"))
        assertTrue(File(photoDir, saved.photoFile!!).readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        // The pending meal is cleared, the preferred app kept.
        assertNull(handle.get<String>("stage"))
        assertEquals("CHATGPT", handle.get<String>("target"))
    }

    @Test fun noFoodAnswerKeepsWaiting() {
        val vm = vm()
        vm.changeNote("lawn")
        vm.onSent()
        vm.onClipboard("""{"meal_name":"Lawn","items":[],"total_kcal":0,"notes":"No food visible."}""")
        assertEquals(MealStage.WAITING, vm.stage)
        assertEquals("The answer found no food: No food visible.", vm.message)
    }

    @Test fun clipboardIgnoredUnlessWaiting() {
        val vm = vm()
        vm.onClipboard(answer)
        assertEquals(MealStage.COMPOSE, vm.stage)
        // But a shared answer starts a review straight away.
        assertTrue(vm.onShared(answer))
        assertEquals(MealStage.REVIEW, vm.stage)
        assertFalse(vm.onShared(answer))
    }

    @Test fun restoredAfterAppWasStopped() {
        val handle = SavedStateHandle()
        vm(handle).apply {
            changeNote("eggs on toast")
            onSent()
            onClipboard(answer)
        }
        // A new view model with the same saved state, as after Android stops the app.
        val again = vm(handle)
        assertEquals(MealStage.REVIEW, again.stage)
        assertEquals("eggs on toast", again.note)
        assertEquals(350.0, again.draft.totalKcal, 0.0)
    }

    @Test fun manualEntryEarlierDateThenEditAndDelete() {
        val vm = vm()
        vm.changeNote("banana")
        vm.enterByHand()
        assertEquals("banana", vm.draft.items.single().name)
        vm.save()
        assertEquals(setOf(0), vm.badItems)  // no kcal yet
        vm.updateItem(0) { it.withKcal("105") }
        vm.pickDate(today.minusDays(1))
        vm.save()
        waitForMain { vm.done }
        val saved = runBlocking { db.mealDao().allMeals() }.single()
        assertEquals(MealSource.MANUAL, saved.source)
        assertEquals(today.minusDays(1).toEpochDay(), saved.epochDay)
        assertNull(saved.photoFile)

        val edit = vm(mealId = saved.id)
        waitForMain { edit.existing != null }
        assertEquals(MealStage.REVIEW, edit.stage)
        assertEquals("banana", edit.draft.name)
        edit.addItem()
        edit.updateItem(1) { it.copy(name = "yoghurt").withKcal("120") }
        edit.save()
        waitForMain { edit.done }
        val updated = runBlocking { db.mealDao().get(saved.id) }!!
        assertEquals(225.0, updated.meal.totalKcal, 0.0)
        assertEquals(2, updated.items.size)
        assertEquals(saved.timestamp, updated.meal.timestamp)

        val del = vm(mealId = saved.id)
        waitForMain { del.existing != null }
        del.delete()
        waitForMain { del.done }
        assertTrue(runBlocking { db.mealDao().allMeals() }.isEmpty())
    }

    @Test fun ownPromptIsNeverSaved() {
        val vm = vm()
        vm.changeNote("soup")
        vm.onSent()
        vm.onPaste(PromptBuilder.build("soup", hasPhoto = false))
        assertEquals(MealStage.WAITING, vm.stage)
        assertNotNull(vm.message)
    }

    @Test fun aMealNotStartedMovesToTheNewDayButOneInProgressDoesNot() {
        val next = today.plusDays(1)
        val empty = vm()
        empty.onToday(next)
        assertEquals(next, empty.date)

        val handle = SavedStateHandle()
        val started = vm(handle)
        started.changeNote("late supper")
        started.onToday(next)
        assertEquals(today, started.date)
        // Also after Android stopped the app and it is reopened the next day.
        val reopened = AddMealViewModel(handle, settings, db.mealDao(), photoDir, today = { next })
        reopened.onToday(next)
        assertEquals(today, reopened.date)
    }
}
