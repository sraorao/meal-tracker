package app.mealtracker.domain

/**
 * Replaces spoken English numbers with digits, so speech like
 * "seventy two point four" becomes "72.4" and "eleven stone six" becomes "11 stone 6".
 * Handles 0–999, "point" decimals, "and a half", and leaves other words alone.
 */
object NumberWords {
    private val units = mapOf(
        "zero" to 0, "oh" to 0, "nought" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
        "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
    )
    private val tens = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
    )

    private fun isNumberWord(w: String) = w in units || w in tens || w == "hundred" || w == "a"

    fun toDigits(text: String): String {
        val words = text.lowercase()
            .replace(Regex("(?<=[a-z])-(?=[a-z])"), " ")   // seventy-two
            .replace(Regex("(\\d),(\\d)"), "$1.$2")         // 72,4 → 72.4
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            val (value, next) = readNumber(words, i)
            if (next > i) {
                out += format(value)
                i = next
            } else {
                out += words[i]; i++
            }
        }
        return out.joinToString(" ")
    }

    /** Reads one number starting at [start]; returns (value, index after it), or next == start if none. */
    private fun readNumber(w: List<String>, start: Int): Pair<Double, Int> {
        var i = start
        var total = 0
        var current = 0
        var any = false
        // "a hundred" / "a half" only count when followed by those words.
        while (i < w.size) {
            val t = w[i]
            when {
                t in units -> { current += units.getValue(t); any = true; i++ }
                t in tens -> { current += tens.getValue(t); any = true; i++ }
                t == "hundred" && any -> { current = (if (current == 0) 1 else current) * 100; i++ }
                t == "a" && w.getOrNull(i + 1) == "hundred" -> { current = 1; any = true; i++ }
                // "one hundred and sixty": "and" joins only when another number word follows.
                t == "and" && any && current >= 100 && w.getOrNull(i + 1)?.let { it in units || it in tens } == true -> i++
                else -> break
            }
        }
        if (!any) return 0.0 to start
        total += current
        var value = total.toDouble()

        // "point four", "point two five"
        if (w.getOrNull(i) == "point") {
            var j = i + 1
            val digits = StringBuilder()
            while (j < w.size && w[j] in units && units.getValue(w[j]) < 10) { digits.append(units.getValue(w[j])); j++ }
            if (digits.isNotEmpty()) { value += "0.$digits".toDouble(); i = j }
        }
        // "and a half"
        if (w.getOrNull(i) == "and" && w.getOrNull(i + 1) == "a" && w.getOrNull(i + 2) == "half") {
            value += 0.5; i += 3
        }
        return value to i
    }

    private fun format(v: Double): String =
        if (v == Math.floor(v)) v.toLong().toString() else v.toString()
}
