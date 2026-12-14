package app.mealtracker.data.settings

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate

class SettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val sample = Settings(
        profile = Profile(sex = Sex.FEMALE, birthDate = LocalDate.of(1985, 3, 2), heightCm = 168.0),
        goal = Goal(startWeightKg = 82.0, startDate = LocalDate.of(2026, 12, 1), targetWeightKg = 72.0, rateKgPerWeek = 0.5),
        units = Units(weight = WeightUnit.STONE, height = HeightUnit.FEET_INCHES),
        aiApp = AiApp.CHATGPT,
        onboardingComplete = true,
    )

    private suspend fun roundTrip(s: Settings): Settings {
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(s, out)
        return SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
    }

    @Test fun roundTripKeepsEverything() = runTest {
        assertEquals(sample, roundTrip(sample))
    }

    @Test fun datesAreWrittenAsIsoStrings() {
        val json = SettingsJson.encodeToString(Settings.serializer(), sample)
        assertTrue(json.contains("\"birthDate\": \"1985-03-02\""))
    }

    @Test fun missingFieldsTakeDefaults() = runTest {
        val s = SettingsSerializer.readFrom(ByteArrayInputStream("""{"aiApp":"CHATGPT"}""".toByteArray()))
        assertEquals(AiApp.CHATGPT, s.aiApp)
        assertEquals(Goal(), s.goal)
    }

    @Test fun unknownFieldsAreIgnored() = runTest {
        val s = SettingsSerializer.readFrom(ByteArrayInputStream("""{"futureField":1,"onboardingComplete":true}""".toByteArray()))
        assertTrue(s.onboardingComplete)
    }

    @Test(expected = CorruptionException::class)
    fun corruptFileIsReported() = runTest {
        SettingsSerializer.readFrom(ByteArrayInputStream("not json".toByteArray()))
    }

    @Test fun repositoryPersistsUpdates() = runTest {
        val file = tmp.root.resolve("settings.json")
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val repo = SettingsRepository.fromFile(file, scope)
        assertEquals(Settings(), repo.current())
        repo.update { it.copy(aiApp = AiApp.CHATGPT) }
        assertEquals(AiApp.CHATGPT, repo.settings.first().aiApp)
        assertTrue(file.readText().contains("CHATGPT"))
    }

    @Test fun ageIsWholeYears() {
        val p = Profile(birthDate = LocalDate.of(1985, 3, 2))
        assertEquals(41, p.ageOn(LocalDate.of(2026, 12, 14)))
        assertEquals(40, p.ageOn(LocalDate.of(2026, 3, 1)))
    }
}
