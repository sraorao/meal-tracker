package app.mealtracker.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import app.mealtracker.data.settings.AiApp
import java.io.File

/** Where a meal is sent: one of the AI apps directly, or the system share sheet. */
enum class ShareTarget(val label: String, val packageName: String?) {
    CLAUDE(AiApp.CLAUDE.label, AiApp.CLAUDE.packageName),
    CHATGPT(AiApp.CHATGPT.label, AiApp.CHATGPT.packageName),
    CHOOSER("Share sheet", null),
}

/** What an installed AI app says it can receive, from its manifest. */
data class AppSupport(
    val versionName: String?,
    val imageActivities: List<String>,
    val textActivities: List<String>,
) {
    val installed get() = versionName != null
}

/**
 * Sends a meal (photo and/or prompt) to an AI app and handles the clipboard.
 *
 * Photos are shared through our FileProvider with a one-off read grant; nothing else in
 * the app's storage is reachable by the other app.
 */
class AiSharer(context: Context) {
    private val ctx = context.applicationContext
    private val clipboard = ctx.getSystemService(ClipboardManager::class.java)

    val authority = "${ctx.packageName}.files"

    /** Folder for the downscaled copy of the photo that is handed to the AI app. */
    val sharedDir: File get() = File(ctx.cacheDir, "shared").apply { mkdirs() }

    /** Where the camera app writes a new photo. */
    val captureFile: File get() = File(File(ctx.cacheDir, "capture").apply { mkdirs() }, "capture.jpg")

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(ctx, authority, file)

    fun support(packageName: String): AppSupport {
        val pm = ctx.packageManager
        val version = try {
            pm.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (_: PackageManager.NameNotFoundException) {
            return AppSupport(null, emptyList(), emptyList())
        }
        fun handlers(type: String) = Intent(Intent.ACTION_SEND).setType(type).setPackage(packageName)
            .let { pm.queryIntentActivities(it, 0) }
            .map { it.activityInfo.name.substringAfterLast('.') }
        return AppSupport(version, handlers("image/jpeg"), handlers("text/plain"))
    }

    /**
     * ACTION_SEND for [target]. With a photo the type is image/jpeg and the prompt rides along
     * as EXTRA_TEXT (if [includeText]); without one it is a plain text share.
     */
    fun buildIntent(target: ShareTarget, photo: Uri?, prompt: String, includeText: Boolean): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            if (photo != null) {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, photo)
                clipData = ClipData.newRawUri("Meal photo", photo)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (includeText) putExtra(Intent.EXTRA_TEXT, prompt)
            } else {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, prompt)
            }
            target.packageName?.let { setPackage(it) }
        }
        return if (target == ShareTarget.CHOOSER) Intent.createChooser(send, "Send meal to") else send
    }

    fun copyToClipboard(label: String, text: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    /**
     * The clipboard text, or null if it is empty or Android won't let us read it
     * (Android 10+ only allows this while our window has focus).
     */
    fun readClipboard(): String? {
        val clip = try { clipboard.primaryClip } catch (_: SecurityException) { null } ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(ctx)?.toString()?.takeIf { it.isNotBlank() }
    }
}
