package app.mealtracker.meal

import app.mealtracker.ai.ParsedMeal
import app.mealtracker.data.db.Meal
import app.mealtracker.data.db.MealItem
import app.mealtracker.data.db.MealSource
import app.mealtracker.data.db.MealWithItems
import kotlin.math.roundToInt

/**
 * One food on the review screen. Text fields are kept as typed. If the AI gave both grams and
 * kcal, [kcalPerGram] lets a change of weight rescale the calories (and macros) automatically.
 */
data class ItemDraft(
    val name: String = "",
    val grams: String = "",
    val kcal: String = "",
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val confidence: String? = null,
    val kcalPerGram: Double? = null,
    val gramsBasis: Double? = null,
) {
    /** New weight; rescales kcal and macros when the energy density is known. */
    fun withGrams(text: String): ItemDraft {
        val g = MealDraft.number(text)
        val density = kcalPerGram
        val basis = gramsBasis
        if (g == null || density == null || basis == null || basis <= 0) return copy(grams = text)
        val f = g / basis
        return copy(
            grams = text,
            kcal = MealDraft.whole(density * g),
            proteinG = proteinG?.let { it * f }, carbsG = carbsG?.let { it * f }, fatG = fatG?.let { it * f },
            gramsBasis = g,
        )
    }

    /** One press of − or +: 5 g steps under 100 g, 10 g under 300 g, then 25 g; never below 0. */
    fun stepGrams(up: Boolean): ItemDraft {
        val g = MealDraft.number(grams) ?: 0.0
        val step = when { g < 100 || (!up && g <= 100) -> 5.0; g < 300 || (!up && g <= 300) -> 10.0; else -> 25.0 }
        val snapped = if (up) kotlin.math.floor(g / step) * step + step else kotlin.math.ceil(g / step) * step - step
        return withGrams(MealDraft.whole(snapped.coerceAtLeast(0.0)))
    }

    /** The AI's confidence in words, for the review screen. */
    val confidenceWords: String?
        get() = when (confidence?.lowercase()) {
            "high" -> "Sure"
            "med", "medium" -> "Fairly sure"
            "low" -> "A guess: check it"
            else -> null
        }

    /** Calories typed by hand: the weight no longer predicts them. */
    fun withKcal(text: String): ItemDraft = copy(kcal = text, kcalPerGram = null, gramsBasis = null)
}

/** A meal being reviewed before saving: from an AI answer, typed by hand, or loaded for editing. */
data class MealDraft(
    val name: String = "",
    val items: List<ItemDraft> = listOf(ItemDraft()),
    val scaleReadingG: Double? = null,
    val notes: String = "",
    /** The AI's own total, shown if it differs from the items. */
    val aiTotalKcal: Double? = null,
) {
    val totalKcal: Double get() = items.sumOf { number(it.kcal) ?: 0.0 }

    sealed interface Check {
        data class Ok(val meal: Meal, val items: List<MealItem>) : Check
        data class Invalid(val message: String, val badItems: Set<Int>) : Check
    }

    /**
     * Turns the draft into rows to save. [base] carries the fields not edited here
     * (id, day, time, photo, description, source, raw reply).
     */
    fun check(base: Meal): Check {
        if (items.isEmpty()) return Check.Invalid("Add at least one food.", emptySet())
        val bad = items.indices.filter { i ->
            val k = number(items[i].kcal)
            val g = items[i].grams.takeIf { it.isNotBlank() }?.let(::number)
            k == null || k < 0 || (items[i].grams.isNotBlank() && (g == null || g < 0))
        }.toSet()
        if (bad.isNotEmpty()) return Check.Invalid("Enter the calories (and grams, if given) as numbers.", bad)
        if (totalKcal <= 0) return Check.Invalid("The total is 0 kcal. Add the calories.", emptySet())

        val rows = items.map {
            MealItem(
                name = it.name.trim().ifEmpty { "Item" },
                grams = it.grams.takeIf { g -> g.isNotBlank() }?.let(::number),
                kcal = number(it.kcal)!!,
                proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG,
                confidence = it.confidence,
            )
        }
        fun sum(f: (MealItem) -> Double?) = rows.mapNotNull(f).takeIf { it.isNotEmpty() }?.sum()
        val meal = base.copy(
            name = name.trim().ifEmpty { rows.singleOrNull()?.name ?: "Meal" },
            totalKcal = rows.sumOf { it.kcal },
            proteinG = sum { it.proteinG }, carbsG = sum { it.carbsG }, fatG = sum { it.fatG },
            scaleReadingG = scaleReadingG,
            notes = notes.trim().ifEmpty { null },
        )
        return Check.Ok(meal, rows)
    }

    companion object {
        fun number(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()
        fun whole(x: Double): String = x.roundToInt().toString()
        private fun grams(x: Double): String =
            if (x >= 10) whole(x) else "%.1f".format(java.util.Locale.UK, x).removeSuffix(".0")

        /** The AI found nothing to eat (e.g. a photo with no food). */
        fun isNoFood(p: ParsedMeal): Boolean = p.totalKcal <= 0 && p.items.none { (it.kcal ?: 0.0) > 0 }

        fun fromParsed(p: ParsedMeal): MealDraft {
            val items = p.items.map {
                val g = it.grams?.takeIf { g -> g > 0 }
                ItemDraft(
                    name = it.name,
                    grams = g?.let(::grams) ?: "",
                    kcal = it.kcal?.let(::whole) ?: "",
                    proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG,
                    confidence = it.confidence,
                    kcalPerGram = if (g != null && it.kcal != null) it.kcal / g else null,
                    gramsBasis = g,
                )
            }.ifEmpty {
                // Only a total was found.
                listOf(ItemDraft(name = p.mealName ?: "Meal", kcal = whole(p.totalKcal)))
            }
            return MealDraft(
                name = p.mealName ?: "",
                items = items,
                scaleReadingG = p.scaleReadingG,
                notes = if (p.truncated) {
                    listOfNotNull(p.notes?.let { "$it…" }, "(The AI's answer was cut off here: check the items.)").joinToString(" ")
                } else p.notes ?: "",
                aiTotalKcal = p.totalKcal.takeIf { p.totalMismatch },
            )
        }

        fun fromSaved(m: MealWithItems): MealDraft = MealDraft(
            name = m.meal.name,
            items = m.items.map {
                ItemDraft(
                    name = it.name,
                    grams = it.grams?.let(::grams) ?: "",
                    kcal = whole(it.kcal),
                    proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG,
                    confidence = it.confidence,
                    kcalPerGram = it.grams?.takeIf { g -> g > 0 }?.let { g -> it.kcal / g },
                    gramsBasis = it.grams?.takeIf { g -> g > 0 },
                )
            },
            scaleReadingG = m.meal.scaleReadingG,
            notes = m.meal.notes ?: "",
        )

        fun sourceFor(packageName: String?): MealSource = when (packageName) {
            app.mealtracker.data.settings.AiApp.CLAUDE.packageName -> MealSource.CLAUDE
            app.mealtracker.data.settings.AiApp.CHATGPT.packageName -> MealSource.CHATGPT
            else -> MealSource.MANUAL
        }
    }
}
