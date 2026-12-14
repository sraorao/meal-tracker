package app.mealtracker.ai

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs

data class ParsedItem(
    val name: String,
    val grams: Double?,
    val kcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val confidence: String?,
)

data class ParsedMeal(
    val mealName: String?,
    val scaleReadingG: Double?,
    val items: List<ParsedItem>,
    /** The AI's total, or the sum of the items if it gave none. */
    val totalKcal: Double,
    val notes: String?,
    /** False when only a "Total: N kcal" line was found. */
    val fromJson: Boolean,
    /** The JSON stopped part-way (e.g. copied before the AI finished); what was there was used. */
    val truncated: Boolean = false,
) {
    val itemsKcal: Double get() = items.sumOf { it.kcal ?: 0.0 }

    /** The AI's total and its items disagree by more than 5 %. */
    val totalMismatch: Boolean
        get() = items.any { it.kcal != null } && totalKcal > 0 && abs(itemsKcal - totalKcal) / totalKcal > 0.05
}

sealed interface ParseResult {
    data class Ok(val meal: ParsedMeal) : ParseResult
    data class Failed(val reason: String) : ParseResult
}

/**
 * Reads the calorie estimate out of an AI reply pasted or shared back into the app.
 *
 * Looks for the JSON block asked for by [PromptBuilder], tolerating the things chat apps and
 * copying do to it (fences, smart quotes, trailing commas, numbers written as "450 kcal").
 * If there is no usable JSON, falls back to a "Total: N kcal" style line.
 */
object ReplyParser {

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        isLenient = true
        allowTrailingComma = true
        allowComments = true
    }

    private val example: JsonElement = json.parseToJsonElement(PromptBuilder.JSON_EXAMPLE)

    fun parse(reply: String): ParseResult {
        if (reply.isBlank()) return ParseResult.Failed("The reply is empty.")
        val text = normalise(reply)

        candidates(text).forEach { (element, cutOff) ->
            if (element == example) return@forEach  // the example in our own prompt
            fromJson(element)?.let { return ParseResult.Ok(it.copy(truncated = cutOff)) }
        }
        totalLine(text)?.let { return ParseResult.Ok(it) }

        return if (PromptBuilder.isOwnPrompt(text)) {
            ParseResult.Failed("This is the prompt Meal Tracker sent, not the AI's reply.")
        } else {
            ParseResult.Failed("No calorie figures found in the reply.")
        }
    }

    private fun normalise(s: String) = s
        .replace('“', '"').replace('”', '"').replace('„', '"')
        .replace('‘', '\'').replace('’', '\'')
        .replace(' ', ' ').replace(' ', ' ')
        .replace("\r\n", "\n")

    /**
     * JSON objects in the reply, in order, each with whether it was cut off. A `{` that is
     * never closed (the reply was copied before the AI finished, or got truncated) is closed
     * off and offered *before* the complete objects inside it, so a cut-off meal wins over its
     * first item.
     */
    internal fun candidates(text: String): List<Pair<JsonObject, Boolean>> {
        val out = mutableListOf<Pair<JsonObject, Boolean>>()
        var i = 0
        while (i < text.length) {
            if (text[i] != '{') { i++; continue }
            val end = matchingBrace(text, i)
            if (end >= 0) {
                (runCatching { json.parseToJsonElement(text.substring(i, end + 1)) }.getOrNull() as? JsonObject)
                    ?.let { out += it to false }
                i = end + 1
            } else {
                repair(text.substring(i))?.let { out += it to true }
                i++
            }
        }
        return out
    }

    /**
     * Closes off a fragment that starts with `{` and runs to the end of the reply: an open
     * string is ended, then open arrays and objects are closed. If that doesn't parse (e.g. it
     * stopped inside a key), it's cut back to each earlier comma in turn and closed again.
     */
    private fun repair(fragment: String): JsonObject? {
        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        // Commas outside strings, with the closers needed at that point.
        val cuts = mutableListOf<Pair<Int, String>>()
        for ((j, c) in fragment.withIndex()) {
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> stack.addLast('}')
                '[' -> stack.addLast(']')
                '}', ']' -> if (stack.isNotEmpty()) stack.removeLast()
                ',' -> cuts += j to stack.reversed().joinToString("")
            }
        }
        val closers = stack.reversed().joinToString("")
        val whole = fragment.trimEnd().let { if (escaped) it.dropLast(1) else it } + (if (inString) "\"" else "") + closers
        val attempts = sequenceOf(whole) + cuts.asReversed().asSequence().map { (j, close) -> fragment.substring(0, j) + close }
        return attempts.firstNotNullOfOrNull { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
    }

    private fun matchingBrace(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (j in start until text.length) {
            val c = text[j]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return j }
            }
        }
        return -1
    }

    private fun fromJson(o: JsonObject): ParsedMeal? {
        val items = (o.field("items", "foods") as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .map { item ->
                ParsedItem(
                    name = item.text("name", "food", "item") ?: "Item",
                    grams = item.number("grams", "weight_g", "g", "portion_g"),
                    kcal = item.number("kcal", "calories", "energy_kcal"),
                    proteinG = item.number("protein_g", "protein"),
                    carbsG = item.number("carbs_g", "carbohydrate_g", "carbs"),
                    fatG = item.number("fat_g", "fat"),
                    confidence = item.text("confidence"),
                )
            }
        val stated = o.number("total_kcal", "total_calories", "kcal", "calories")
        val sum = items.sumOf { it.kcal ?: 0.0 }
        val total = stated ?: sum.takeIf { items.any { it.kcal != null } } ?: return null
        if (total < 0) return null
        return ParsedMeal(
            mealName = o.text("meal_name", "name", "meal"),
            scaleReadingG = o.number("scale_reading_g", "scale_reading"),
            items = items,
            totalKcal = total,
            notes = o.text("notes", "note"),
            fromJson = true,
        )
    }

    private fun JsonObject.field(vararg keys: String): JsonElement? {
        for (k in keys) {
            val v = this[k] ?: entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value
            if (v != null && v != JsonNull) return v
        }
        return null
    }

    private fun JsonObject.text(vararg keys: String): String? =
        (field(*keys) as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun JsonObject.number(vararg keys: String): Double? =
        (field(*keys) as? JsonPrimitive)?.let { numberIn(it.content) }

    private val NUMBER = Regex("""-?\d[\d,]*(?:\.\d+)?""")
    private val RANGE = Regex("""(\d[\d,]*(?:\.\d+)?)\s*(?:-|–|—|to)\s*(\d[\d,]*(?:\.\d+)?)""")

    /** "450", "450 kcal", "~1,200", "400-500" (midpoint). */
    internal fun numberIn(s: String): Double? {
        RANGE.find(s)?.let { m ->
            val a = m.groupValues[1].toNum() ?: return@let
            val b = m.groupValues[2].toNum() ?: return@let
            return (a + b) / 2
        }
        return NUMBER.find(s)?.value?.toNum()
    }

    private fun String.toNum(): Double? {
        // "1,200" is a thousands separator; "12,5" a decimal comma.
        val cleaned = if (Regex("""\d{1,3}(,\d{3})+(\.\d+)?""").matches(this)) replace(",", "") else replace(',', '.')
        return cleaned.toDoubleOrNull()
    }

    private val TOTAL_LINE = Regex(
        """total[^\n\d]{0,40}?(\d[\d,]*(?:\.\d+)?(?:\s*(?:-|–|—|to)\s*\d[\d,]*(?:\.\d+)?)?)\s*(?:k?cal|calories)""",
        RegexOption.IGNORE_CASE,
    )

    private fun totalLine(text: String): ParsedMeal? {
        val m = TOTAL_LINE.findAll(text).lastOrNull() ?: return null
        val kcal = numberIn(m.groupValues[1]) ?: return null
        return ParsedMeal(null, null, emptyList(), kcal, null, fromJson = false)
    }
}
