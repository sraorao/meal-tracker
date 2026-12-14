package app.mealtracker.ui.profile

import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.Goal
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.Profile
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.Sex
import app.mealtracker.data.settings.Units
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions as U
import java.time.LocalDate

/**
 * A weight as typed: [major] is kg, lb or stones; [minor] is the extra pounds when the unit is stone.
 * Kept as text so the form never fights the user's typing.
 */
data class WeightInput(val major: String = "", val minor: String = "") {
    fun toKg(unit: WeightUnit): Double? {
        val a = major.toNumber() ?: return null
        return when (unit) {
            WeightUnit.KG -> a
            WeightUnit.LB -> U.lbToKg(a)
            WeightUnit.STONE -> U.stoneToKg(a, if (minor.isBlank()) 0.0 else minor.toNumber() ?: return null)
        }
    }

    companion object {
        fun fromKg(kg: Double?, unit: WeightUnit): WeightInput = when {
            kg == null -> WeightInput()
            unit == WeightUnit.KG -> WeightInput(U.num(kg))
            unit == WeightUnit.LB -> WeightInput(U.num(U.kgToLb(kg)))
            else -> U.kgToStoneLb(kg).let { (st, lb) -> WeightInput(st.toString(), U.num(lb)) }
        }
    }
}

/** A height as typed: [major] is cm or feet; [minor] is inches when the unit is feet/inches. */
data class HeightInput(val major: String = "", val minor: String = "") {
    fun toCm(unit: HeightUnit): Double? {
        val a = major.toNumber() ?: return null
        return when (unit) {
            HeightUnit.CM -> a
            HeightUnit.FEET_INCHES -> U.ftInToCm(a, if (minor.isBlank()) 0.0 else minor.toNumber() ?: return null)
        }
    }

    companion object {
        fun fromCm(cm: Double?, unit: HeightUnit): HeightInput = when {
            cm == null -> HeightInput()
            unit == HeightUnit.CM -> HeightInput(U.num(cm))
            else -> U.cmToFtIn(cm).let { (ft, inch) -> HeightInput(ft.toString(), U.num(inch)) }
        }
    }
}

/** Accepts "72.4" and "72,4". */
private fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()

enum class Field { SEX, BIRTH_DATE, HEIGHT, CURRENT_WEIGHT, START_WEIGHT, TARGET_WEIGHT, KCAL_FLOOR }

/**
 * The profile/onboarding form. In onboarding the user enters their current weight, which becomes
 * both the goal's start weight and the first weight entry. When editing, the start weight is shown instead.
 */
data class ProfileForm(
    val isOnboarding: Boolean,
    val sex: Sex? = null,
    val birthDate: LocalDate? = null,
    val units: Units = Units(),
    val height: HeightInput = HeightInput(),
    val currentWeight: WeightInput = WeightInput(),
    val startWeight: WeightInput = WeightInput(),
    val startDate: LocalDate? = null,
    val targetWeight: WeightInput = WeightInput(),
    val rateKgPerWeek: Double = 0.5,
    val kcalFloor: String = "1200",
    val aiApp: AiApp = AiApp.CLAUDE,
) {
    /** Switches weight units, converting anything already typed. */
    fun withWeightUnit(unit: WeightUnit): ProfileForm {
        val old = units.weight
        fun conv(w: WeightInput) = w.toKg(old)?.let { WeightInput.fromKg(it, unit) } ?: WeightInput()
        return copy(
            units = units.copy(weight = unit),
            currentWeight = conv(currentWeight), startWeight = conv(startWeight), targetWeight = conv(targetWeight),
        )
    }

    fun withHeightUnit(unit: HeightUnit): ProfileForm = copy(
        units = units.copy(height = unit),
        height = height.toCm(units.height)?.let { HeightInput.fromCm(it, unit) } ?: HeightInput(),
    )

    sealed interface Result {
        data class Invalid(val errors: Map<Field, String>) : Result
        /** [firstWeightKg] is set in onboarding: save it as the first weight entry. */
        data class Valid(val settings: Settings, val firstWeightKg: Double?) : Result
    }

    /** Checks the form and, if valid, applies it on top of [base] settings. */
    fun validate(base: Settings, today: LocalDate): Result {
        val errors = mutableMapOf<Field, String>()
        if (sex == null) errors[Field.SEX] = "Choose one (used for the calorie formula)"

        val age = birthDate?.let { java.time.Period.between(it, today).years }
        when {
            birthDate == null -> errors[Field.BIRTH_DATE] = "Enter your date of birth"
            age!! < 13 || age > 110 -> errors[Field.BIRTH_DATE] = "Age must be between 13 and 110"
        }

        val heightCm = height.toCm(units.height)
        if (heightCm == null || heightCm !in 100.0..250.0) errors[Field.HEIGHT] = "Enter a height between 100 and 250 cm (3 ft 4 in – 8 ft 2 in)"

        fun weight(input: WeightInput, field: Field): Double? {
            val kg = input.toKg(units.weight)
            if (kg == null || kg !in 30.0..300.0) {
                errors[field] = "Enter a weight between 30 and 300 kg (66–661 lb)"
                return null
            }
            return kg
        }
        val startKg = if (isOnboarding) weight(currentWeight, Field.CURRENT_WEIGHT) else weight(startWeight, Field.START_WEIGHT)
        val targetKg = weight(targetWeight, Field.TARGET_WEIGHT)

        val floor = kcalFloor.trim().toIntOrNull()
        if (floor == null || floor !in 800..3000) errors[Field.KCAL_FLOOR] = "Enter a number between 800 and 3000"

        if (errors.isNotEmpty()) return Result.Invalid(errors)

        val settings = base.copy(
            profile = Profile(sex = sex, birthDate = birthDate, heightCm = heightCm),
            goal = Goal(
                startWeightKg = startKg,
                startDate = if (isOnboarding) today else startDate ?: today,
                targetWeightKg = targetKg,
                rateKgPerWeek = rateKgPerWeek,
                kcalFloor = floor!!,
            ),
            units = units,
            aiApp = aiApp,
            onboardingComplete = true,
        )
        return Result.Valid(settings, if (isOnboarding) startKg else null)
    }

    companion object {
        val RATE_OPTIONS = listOf(0.25, 0.5, 0.75)

        fun from(settings: Settings, isOnboarding: Boolean): ProfileForm = ProfileForm(
            isOnboarding = isOnboarding,
            sex = settings.profile.sex,
            birthDate = settings.profile.birthDate,
            units = settings.units,
            height = HeightInput.fromCm(settings.profile.heightCm, settings.units.height),
            startWeight = WeightInput.fromKg(settings.goal.startWeightKg, settings.units.weight),
            startDate = settings.goal.startDate,
            targetWeight = WeightInput.fromKg(settings.goal.targetWeightKg, settings.units.weight),
            rateKgPerWeek = settings.goal.rateKgPerWeek,
            kcalFloor = settings.goal.kcalFloor.toString(),
            aiApp = settings.aiApp,
        )
    }
}
