package app.mealtracker.ai

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AiSharerTest {
    private val sharer = AiSharer(ApplicationProvider.getApplicationContext())

    @Suppress("DEPRECATION")
    private fun Intent.stream(): Uri? = getParcelableExtra(Intent.EXTRA_STREAM)

    @Test fun photoShareTargetsAppWithGrantAndText() {
        val file = File(sharer.sharedDir, "meal-1.jpg").apply { writeBytes(byteArrayOf(1)) }
        val uri = sharer.uriFor(file)
        assertEquals("content", uri.scheme)
        assertEquals(sharer.authority, uri.authority)

        val i = sharer.buildIntent(ShareTarget.CLAUDE, uri, "prompt", includeText = true)
        assertEquals(Intent.ACTION_SEND, i.action)
        assertEquals("com.anthropic.claude", i.`package`)
        assertEquals("image/jpeg", i.type)
        assertEquals(uri, i.stream())
        assertEquals(uri, i.clipData!!.getItemAt(0).uri)
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("prompt", i.getStringExtra(Intent.EXTRA_TEXT))

        val noText = sharer.buildIntent(ShareTarget.CHATGPT, uri, "prompt", includeText = false)
        assertEquals("com.openai.chatgpt", noText.`package`)
        assertNull(noText.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test fun textOnlyShareAndChooser() {
        val i = sharer.buildIntent(ShareTarget.CLAUDE, null, "prompt", includeText = false)
        assertEquals("text/plain", i.type)
        assertEquals("prompt", i.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(i.stream())

        val chooser = sharer.buildIntent(ShareTarget.CHOOSER, null, "prompt", includeText = true)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertNull(inner.`package`)
    }

    @Test fun clipboardRoundTripAndMissingApps() {
        sharer.copyToClipboard("t", "hello")
        assertEquals("hello", sharer.readClipboard())
        assertFalse(sharer.support("com.anthropic.claude").installed)
    }
}
