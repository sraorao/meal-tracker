package app.mealtracker.ui.profile

import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.Sex
import app.mealtracker.data.settings.Units
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProfileFormTest {
    private val today = LocalDate.of(2026, 12, 14)

    private val filled = ProfileForm(
        isOnboarding = true,
        sex = Sex.MALE,
        birthDate = LocalDate.of(1980, 5, 1),
        height = HeightInput("178"),
        currentWeight = WeightInput("85.5"),
        targetWeight = WeightInput("78"),
        aiApp = AiApp.CHATGPT,
    )

    @Test fun emptyFormListsEveryMissingField() {
        val r = ProfileForm(isOnboarding = true).validate(Settings(), today) as ProfileForm.Result.Invalid
        assertEquals(
            setOf(Field.SEX, Field.BIRTH_DATE, Field.HEIGHT, Field.CURRENT_WEIGHT, Field.TARGET_WEIGHT),
            r.errors.keys,
        )
    }

    @Test fun onboardingProducesSettingsAndFirstWeight() {
        val r = filled.validate(Settings(), today) as ProfileForm.Result.Valid
        assertEquals(85.5, r.firstWeightKg!!, 1e-9)
        with(r.settings) {
            assertTrue(onboardingComplete)
            assertEquals(Profile(Sex.MALE, LocalDate.of(1980, 5, 1), 178.0), profile)
            assertEquals(Goal(85.5, today, 78.0, 0.5, 1200), goal)
            assertEquals(AiApp.CHATGPT, aiApp)
        }
    }

    @Test fun stoneAndFeetInputsAreStoredMetric() {
        val form = filled.copy(
            units = Units(WeightUnit.STONE, HeightUnit.FEET_INCHES),
            height = HeightInput("5", "10"),
            currentWeight = WeightInput("13", "7"),
            targetWeight = WeightInput("12"),
        )
        val r = form.validate(Settings(), today) as ProfileForm.Result.Valid
        assertEquals(177.8, r.settings.profile.heightCm!!, 1e-9)
        assertEquals(UnitConversions.lbToKg(189.0), r.firstWeightKg!!, 1e-9)
        assertEquals(UnitConversions.lbToKg(168.0), r.settings.goal.targetWeightKg!!, 1e-9)
    }

    @Test fun commaDecimalsAreAccepted() {
        val r = filled.copy(currentWeight = WeightInput("85,5")).validate(Settings(), today)
        assertEquals(85.5, (r as ProfileForm.Result.Valid).firstWeightKg!!, 1e-9)
    }

    @Test fun outOfRangeValuesAreRejected() {
        val r = filled.copy(
            birthDate = today.minusYears(5),
            height = HeightInput("17.8"),          // metres typed into a cm field
            targetWeight = WeightInput("7"),
            kcalFloor = "200",
        ).validate(Settings(), today) as ProfileForm.Result.Invalid
        assertEquals(setOf(Field.BIRTH_DATE, Field.HEIGHT, Field.TARGET_WEIGHT, Field.KCAL_FLOOR), r.errors.keys)
    }

    @Test fun switchingUnitsConvertsTypedValues() {
        val st = filled.withWeightUnit(WeightUnit.STONE)
        assertEquals(WeightInput("13", "6.5"), st.currentWeight)   // 85.5 kg = 188.5 lb
        val back = st.withWeightUnit(WeightUnit.KG)
        assertEquals(WeightInput("85.5"), back.currentWeight)
        val ft = filled.withHeightUnit(HeightUnit.FEET_INCHES)
        assertEquals(HeightInput("5", "10"), ft.height)
    }

    @Test fun editingKeepsStartDateAndDoesNotAddWeight() {
        val existing = filled.validate(Settings(), LocalDate.of(2026, 1, 1)) as ProfileForm.Result.Valid
        val edit = ProfileForm.from(existing.settings, isOnboarding = false).copy(targetWeight = WeightInput("75"))
        val r = edit.validate(existing.settings, today) as ProfileForm.Result.Valid
        assertEquals(null, r.firstWeightKg)
        assertEquals(LocalDate.of(2026, 1, 1), r.settings.goal.startDate)
        assertEquals(75.0, r.settings.goal.targetWeightKg!!, 1e-9)
        assertEquals(85.5, r.settings.goal.startWeightKg!!, 1e-9)
    }
}
