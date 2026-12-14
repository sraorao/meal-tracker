package app.mealtracker.ui.common

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mealtracker.ai.AiSharer
import app.mealtracker.ai.PhotoPrep
import app.mealtracker.ai.PreparedPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Starts the camera app or the system photo picker. */
class PhotoPicker(val take: () -> Unit, val choose: () -> Unit)

/**
 * Camera (no CAMERA permission needed: the camera app does the capture) and Photo Picker
 * (no storage permission needed). The chosen photo is prepared with [PhotoPrep] into the
 * shared cache folder, replacing any earlier one; [onReady] gets it and "camera" or "gallery".
 */
@Composable
fun rememberPhotoPicker(
    sharer: AiSharer,
    onReady: (PreparedPhoto, String) -> Unit,
    onError: (String) -> Unit,
): PhotoPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun use(source: Uri, label: String) {
        scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) {
                    sharer.sharedDir.listFiles()?.forEach { it.delete() }
                    PhotoPrep.prepare(
                        context.contentResolver, source,
                        File(sharer.sharedDir, "meal-${System.currentTimeMillis()}.jpg"),
                    )
                }
                onReady(prepared, label)
            } catch (e: Exception) {
                onError(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { use(it, "gallery") }
    }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        // Our own file: read it directly rather than through the provider.
        if (ok) use(Uri.fromFile(sharer.captureFile), "camera")
    }
    return remember(pick, take) {
        PhotoPicker(
            take = { take.launch(sharer.uriFor(sharer.captureFile)) },
            choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}

/** A small square preview of a photo file, decoded off the main thread. */
@Composable
fun Thumbnail(path: String, modifier: Modifier = Modifier, size: Dp = 96.dp) {
    if (LocalInspectionMode.current) return
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 400) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    bitmap?.let { Image(it, contentDescription = "Meal photo", modifier.size(size), contentScale = ContentScale.Crop) }
}
