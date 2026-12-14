package app.mealtracker.data.settings

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

/**
 * Everything the user configures, stored as one JSON document (DataStore file
 * `settings.json`). The same JSON is written to the backup folder.
 * New fields must have defaults so older files and backups still load.
 */
@Serializable
data class Settings(
    val profile: Profile = Profile(),
    val goal: Goal = Goal(),
    val units: Units = Units(),
    val aiApp: AiApp = AiApp.CLAUDE,
    val onboardingComplete: Boolean = false,
    /** Last day whose automatic default activities have been added (each day is done once). */
    @Serializable(with = LocalDateIsoSerializer::class) val autoLogCheckedThrough: LocalDate? = null,
    val steps: StepSettings = StepSettings(),
)

/** Counting band steps (from Health Connect) as activity. */
@Serializable
data class StepSettings(
    val count: Boolean = true,
    /** Steps a day already covered by the baseline allowance; only steps above this count. */
    val dailyLevel: Int = 5000,
)

enum class Sex { FEMALE, MALE }

@Serializable
data class Profile(
    val sex: Sex? = null,
    @Serializable(with = LocalDateIsoSerializer::class) val birthDate: LocalDate? = null,
    val heightCm: Double? = null,
) {
    fun ageOn(date: LocalDate): Int? =
        birthDate?.let { java.time.Period.between(it, date).years }

    val isComplete: Boolean get() = sex != null && birthDate != null && heightCm != null
}

@Serializable
data class Goal(
    /** Weight when the goal was set; the progress bar runs from here to the target. */
    val startWeightKg: Double? = null,
    @Serializable(with = LocalDateIsoSerializer::class) val startDate: LocalDate? = null,
    val targetWeightKg: Double? = null,
    /** Planned change per week in kg (positive number; direction comes from start vs target). */
    val rateKgPerWeek: Double = 0.5,
    /** The intake target never goes below this, whatever the deficit. */
    val kcalFloor: Int = 1200,
)

enum class WeightUnit { KG, LB, STONE }
enum class HeightUnit { CM, FEET_INCHES }

@Serializable
data class Units(
    val weight: WeightUnit = WeightUnit.KG,
    val height: HeightUnit = HeightUnit.CM,
)

/** The installed AI app that meal photos are sent to. */
enum class AiApp(val packageName: String, val label: String) {
    CLAUDE("com.anthropic.claude", "Claude"),
    CHATGPT("com.openai.chatgpt", "ChatGPT"),
}

/** Writes dates as ISO "yyyy-MM-dd" so settings.json stays readable. */
object LocalDateIsoSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
