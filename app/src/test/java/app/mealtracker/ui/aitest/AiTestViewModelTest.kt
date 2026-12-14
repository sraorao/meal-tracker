package app.mealtracker.ui.aitest

import app.mealtracker.ai.IncomingText
import app.mealtracker.ai.ParseResult
import app.mealtracker.ai.ShareTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class AiTestViewModelTest {
    private val reply = """Here you go: {"meal_name":"Soup","items":[{"name":"soup","grams":300,"kcal":180}],"total_kcal":180}"""

    private fun vm() = AiTestViewModel { LocalTime.of(9, 30, 0) }

    private fun AiTestViewModel.send() {
        note = "lentil soup"
        onSent(SentRecord(ShareTarget.CHATGPT, withPhoto = false, textInIntent = true, promptCopied = true))
    }

    @Test fun clipboardIgnoredUntilSomethingIsSent() {
        val vm = vm()
        vm.onClipboard(reply, ReplyRoute.CLIPBOARD_FOCUS)
        assertNull(vm.reply)
        assertTrue(vm.log.isEmpty())
    }

    @Test fun clipboardStillHoldingPromptKeepsWaiting() {
        val vm = vm()
        vm.send()
        vm.onClipboard(vm.prompt(), ReplyRoute.CLIPBOARD_RESUME)
        vm.onClipboard(null, ReplyRoute.CLIPBOARD_FOCUS)
        assertTrue(vm.awaitingReply)
        assertNull(vm.reply)
        assertTrue(vm.log[1].contains("still holds our prompt"))
        assertTrue(vm.log[2].contains("not readable"))
    }

    @Test fun clipboardReplyIsParsedAndStopsWaiting() {
        val vm = vm()
        vm.send()
        vm.onClipboard(reply, ReplyRoute.CLIPBOARD_FOCUS)
        val r = vm.reply!!
        assertEquals(ReplyRoute.CLIPBOARD_FOCUS, r.route)
        assertEquals(180.0, (r.result as ParseResult.Ok).meal.totalKcal, 0.0)
        assertFalse(vm.awaitingReply)
        assertTrue(vm.log.last().contains("JSON: 180 kcal, 1 item"))
        // A later focus change doesn't parse it again.
        vm.onClipboard(reply, ReplyRoute.CLIPBOARD_FOCUS)
        assertEquals(2, vm.log.size)
    }

    @Test fun shareInWorksWithoutASendInThisSession() {
        val vm = vm()
        vm.onShared(IncomingText(reply, "com.openai.chatgpt", 0))
        assertEquals(ReplyRoute.SHARE_IN, vm.reply!!.route)
        assertTrue(vm.log[0].contains("app may have restarted"))
    }

    @Test fun reportListsLogAndObservations() {
        val vm = vm()
        vm.send()
        vm.toggle(Observation.PROMPT_PREFILLED)
        vm.pasteBox = reply
        vm.onPasteBox()
        val report = vm.report(listOf("Meal Tracker 0.1.4 · Android 15 (SDK 35)"))
        assertTrue(report.startsWith(AiTestViewModel.REPORT_TITLE))
        assertTrue(report.contains("09:30:00  Sent to ChatGPT: photo no"))
        assertTrue(report.contains("paste box: ${reply.length} chars → JSON: 180 kcal"))
        assertTrue(report.contains("[x] The prompt was already in the message box"))
        assertTrue(report.contains("[ ] The photo arrived"))
        // The report itself on the clipboard isn't mistaken for a reply.
        vm.send()
        vm.onClipboard(report, ReplyRoute.CLIPBOARD_FOCUS)
        assertTrue(vm.awaitingReply)
    }
}
