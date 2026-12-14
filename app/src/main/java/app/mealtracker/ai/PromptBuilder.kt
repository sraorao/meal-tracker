package app.mealtracker.ai

/**
 * Writes the request sent to Claude or ChatGPT with a meal photo and/or description.
 *
 * The reply must end with one JSON block in the shape [ReplyParser] reads:
 * {"meal_name","scale_reading_g","items":[{name,grams,kcal,protein_g,carbs_g,fat_g,confidence}],"total_kcal","notes"}
 */
object PromptBuilder {

    /** First line of every prompt; also used to recognise our own prompt on the clipboard. */
    const val HEADER = "Meal Tracker calorie estimate"

    const val JSON_EXAMPLE =
        """{"meal_name": "Chicken curry with rice", "scale_reading_g": 412, "items": [{"name": "chicken curry", "grams": 250, "kcal": 320, "protein_g": 28, "carbs_g": 12, "fat_g": 18, "confidence": "med"}], "total_kcal": 320, "notes": "Bowl weight of 160 g subtracted from the scale reading."}"""

    fun build(note: String?, hasPhoto: Boolean): String {
        val description = note?.trim()?.takeIf { it.isNotEmpty() }
        require(hasPhoto || description != null) { "Need a photo or a description" }

        return buildString {
            appendLine("$HEADER.")
            appendLine()
            if (hasPhoto) {
                appendLine("Please estimate the calories in the meal in this photo.")
            } else {
                appendLine("Please estimate the calories in this meal.")
            }
            if (description != null) appendLine("My description: \"$description\"")
            appendLine()
            appendLine("- Identify each food and estimate its portion in grams.")
            if (hasPhoto) {
                appendLine(
                    "- If a kitchen scale display is visible, read the number on it and use that weight " +
                        "instead of a visual estimate. If I mention a bowl or plate weight, subtract it. " +
                        "Put the number shown on the display in scale_reading_g (null if there is no scale).",
                )
            } else {
                appendLine("- If I give weights, use them instead of estimates.")
            }
            appendLine("- Use typical nutrition values for home-cooked or shop-bought food, as appropriate.")
            appendLine("- Keep any explanation short.")
            appendLine()
            appendLine(
                "End your reply with exactly one JSON code block in this format. Numbers only, no units; " +
                    "confidence is low, med or high:",
            )
            appendLine("```json")
            appendLine(JSON_EXAMPLE)
            append("```")
        }
    }

    /** True if [text] is (most of) a prompt we wrote rather than an AI reply. */
    fun isOwnPrompt(text: String): Boolean = text.trimStart().startsWith(HEADER)
}
