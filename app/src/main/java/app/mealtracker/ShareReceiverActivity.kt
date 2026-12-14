package app.mealtracker

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import app.mealtracker.ai.IncomingText

/**
 * Receives text shared to Meal Tracker (an AI reply sent with the Share button), puts it in the
 * [app.mealtracker.ai.ReplyInbox] and brings the app's own task to the front. Has no UI.
 */
class ShareReceiverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = sharedText(intent)
        if (text != null) {
            (application as MealTrackerApp).container.replyInbox.put(
                IncomingText(text, referrer?.host, System.currentTimeMillis()),
            )
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            )
        }
        finish()
    }

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val extra = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val clip = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        return (extra ?: clip)?.takeIf { it.isNotBlank() }
    }
}
