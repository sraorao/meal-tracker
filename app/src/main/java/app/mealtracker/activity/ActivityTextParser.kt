package app.mealtracker.activity

import app.mealtracker.domain.NumberWords
import kotlin.math.min
import kotlin.math.roundToInt

data class ActivityMatch(val activity: MetActivity, val score: Double)

data class ParsedActivity(
    /** Duration found in the text, or null. */
    val minutes: Int?,
    /** Best matches first; empty when nothing matched. */
    val matches: List<ActivityMatch>,
)

/**
 * Understands free text or speech such as "forty minutes brisk walking",
 * "cycled to work for half an hour" or "1.5 hours gardening".
 *
 * The duration is read first and removed; the remaining words are matched against each
 * activity's name and keywords (after light stemming, with one-letter typo tolerance for
 * longer words). Whole keyword phrases count more than single words, so "brisk walk"
 * beats plain "walk". Ties go to a sensible default for each sport.
 */
class ActivityTextParser(private val catalog: ActivityCatalog) {

    private class Indexed(val activity: MetActivity, val phrases: List<List<String>>, val nameStems: Set<String>)

    private val index: List<Indexed> = catalog.activities.map { a ->
        val name = a.name.lowercase().replace(Regex("\\(.*?\\)"), " ")
        // Distinct after stemming, so "bike" and "biking" don't count twice.
        val phrases = (a.keywords + a.category).map { tokens(it) }.filter { it.isNotEmpty() }.distinct()
        Indexed(a, phrases, tokens(name).toSet())
    }

    fun parse(text: String, limit: Int = 5): ParsedActivity {
        var t = " " + normalise(text) + " "
        var minutes: Int? = null
        for ((regex, toMinutes) in DURATIONS) {
            val m = regex.find(t) ?: continue
            minutes = toMinutes(m).roundToInt()
            t = t.removeRange(m.range).let { " $it " }
            break
        }
        val words = tokens(t)
        if (words.isEmpty()) return ParsedActivity(minutes, emptyList())

        val scored = index.mapNotNull { ix ->
            var score = 0.0
            for (p in ix.phrases) {
                if (p.all { pw -> words.any { similar(it, pw) } }) score += p.sumOf { if (it in INTENSITY) 3.0 else 2.0 }
            }
            for (w in words) if (ix.nameStems.any { similar(w, it) }) score += 1.0
            if (score == 0.0) null
            else ActivityMatch(ix.activity, score + if (ix.activity.code in DEFAULTS) 0.5 else 0.0)
        }
        val ranked = scored.sortedWith(
            compareByDescending<ActivityMatch> { it.score }.thenBy { it.activity.name.length }
        )
        return ParsedActivity(minutes, ranked.take(limit))
    }

    companion object {
        /** Preferred entry when a description is general ("walking", "swimming", "tennis"). */
        private val DEFAULTS = setOf(
            "17190", "12145", "01014", "18240", "02054", "15675", "15610", "08245", "05030",
            "19075", "02150", "02000", "15055", "15030", "02060", "03042", "02070", "02048",
        )

        /** Intensity words separate variants of one activity, so they weigh more. */
        private val INTENSITY by lazy { setOf(
            "easy", "gentl", "leisurely", "slow", "light", "moderate", "brisk", "fast", "hard", "vigorou",
            "competitive", "casual", "very", "intense", "heavy", "social",
        ).map { stem(it) }.toSet() }

        private const val NUM = "(\\d+(?:\\.\\d+)?)"
        private const val H = "(?:h|hr|hrs|hour|hours)"
        private const val M = "(?:m|min|mins|minute|minutes)"

        private val DURATIONS: List<Pair<Regex, (MatchResult) -> Double>> = listOf(
            Regex("$NUM\\s*$H\\s*(?:and\\s+)?(\\d+)\\s*$M\\b") to { m -> m.groupValues[1].toDouble() * 60 + m.groupValues[2].toDouble() },
            Regex("$NUM\\s*$H\\s+and\\s+a\\s+half\\b") to { m -> (m.groupValues[1].toDouble() + 0.5) * 60 },
            Regex("\\ban?\\s+hour\\s+and\\s+a\\s+half\\b") to { _ -> 90.0 },
            Regex("\\b3\\s+quarters\\s+of\\s+an\\s+hour\\b") to { _ -> 45.0 },
            Regex("$NUM\\s*$H\\b") to { m -> m.groupValues[1].toDouble() * 60 },
            Regex("$NUM\\s*$M\\b") to { m -> m.groupValues[1].toDouble() },
            Regex("\\bhalf\\s+(?:an?\\s+)?hour\\b") to { _ -> 30.0 },
            Regex("\\b(?:a\\s+)?quarter\\s+(?:of\\s+an\\s+)?hour\\b") to { _ -> 15.0 },
            Regex("\\ban?\\s+hour\\b") to { _ -> 60.0 },
        )

        private val STOPWORDS = setOf(
            "i", "we", "did", "do", "went", "go", "going", "for", "a", "an", "the", "of", "some", "my", "me",
            "then", "today", "this", "morning", "afternoon", "evening", "tonight", "about", "around", "approx",
            "with", "and", "at", "on", "in", "to", "was", "had", "have", "just", "bit", "little", "spent",
            "doing", "session", "lot", "got", "out", "up", "half",
        )

        private val IRREGULAR = mapOf(
            "ran" to "run", "swam" to "swim", "rode" to "cycl", "cycled" to "cycl", "biked" to "cycl",
            "hoovered" to "hoover", "dug" to "dig", "mowed" to "mow", "mown" to "mow",
        )

        internal fun normalise(text: String): String =
            NumberWords.toDigits(text).lowercase().replace(Regex("[^a-z0-9.]+"), " ").trim()

        internal fun tokens(text: String): List<String> =
            normalise(text).split(' ').filter { it.isNotBlank() && it !in STOPWORDS && !it[0].isDigit() }.map(::stem)

        /** Light stemming: walking→walk, swimming→swim, cycling/cycle→cycl, stairs→stair. */
        internal fun stem(word: String): String {
            IRREGULAR[word]?.let { return it }
            var w = word
            when {
                w.length > 5 && w.endsWith("ing") -> w = w.dropLast(3)
                w.length > 4 && w.endsWith("ed") -> w = w.dropLast(2)
                w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w = w.dropLast(1)
            }
            if (w.length > 3 && w[w.length - 1] == w[w.length - 2] && w.last() !in "lsz") w = w.dropLast(1)
            if (w.length > 3 && w.endsWith("e")) w = w.dropLast(1)
            return w
        }

        /** Equal, or one edit apart for words of 5+ letters (speech and typing slips). */
        internal fun similar(a: String, b: String): Boolean {
            if (a == b) return true
            if (min(a.length, b.length) < 5 || kotlin.math.abs(a.length - b.length) > 1) return false
            return editDistance(a, b) <= 1
        }

        private fun editDistance(a: String, b: String): Int {
            val d = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                var prev = d[0]; d[0] = i
                for (j in 1..b.length) {
                    val tmp = d[j]
                    d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                    prev = tmp
                }
            }
            return d[b.length]
        }
    }
}
