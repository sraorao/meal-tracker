package app.mealtracker.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Text shared into Meal Tracker from another app (e.g. an AI reply sent with Share). */
data class IncomingText(val text: String, val fromPackage: String?, val receivedAt: Long)

/** Holds the latest shared-in text until a screen takes it. One per process (in AppContainer). */
class ReplyInbox {
    private val _latest = MutableStateFlow<IncomingText?>(null)
    val latest: StateFlow<IncomingText?> = _latest.asStateFlow()

    fun put(text: IncomingText) { _latest.value = text }

    /** Returns the waiting text, if any, and empties the inbox. */
    fun take(): IncomingText? = _latest.getAndSetCompat(null)

    private fun MutableStateFlow<IncomingText?>.getAndSetCompat(v: IncomingText?): IncomingText? {
        while (true) {
            val cur = value
            if (compareAndSet(cur, v)) return cur
        }
    }
}
