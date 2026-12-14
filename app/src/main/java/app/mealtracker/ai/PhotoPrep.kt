package app.mealtracker.ai

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class PreparedPhoto(val file: File, val width: Int, val height: Int, val bytes: Long)

/**
 * Makes the copy of a meal photo that is sent to the AI app: upright, at most [maxEdge]
 * pixels on the long side (enough to read a scale display), re-encoded as JPEG.
 * Re-encoding drops all metadata, including any GPS location, from the copy.
 */
object PhotoPrep {
    const val DEFAULT_MAX_EDGE = 2048

    fun prepare(resolver: ContentResolver, source: Uri, out: File, maxEdge: Int = DEFAULT_MAX_EDGE): PreparedPhoto {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not an image" }

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val decoded = resolver.openInputStream(source).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Could not read the image")

        val rotation = runCatching {
            resolver.openInputStream(source).use { ExifInterface(it!!).rotationDegrees() }
        }.getOrDefault(0)

        val longEdge = max(decoded.width, decoded.height)
        val scale = if (longEdge > maxEdge) maxEdge.toFloat() / longEdge else 1f
        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val result = if (matrix.isIdentity) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        out.parentFile?.mkdirs()
        out.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val prepared = PreparedPhoto(out, result.width, result.height, out.length())
        if (result !== decoded) result.recycle()
        decoded.recycle()
        return prepared
    }

    private fun ExifInterface.rotationDegrees(): Int =
        when (getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }

    fun describe(p: PreparedPhoto): String =
        "${p.width}×${p.height}, ${((p.bytes / 1024.0) * 10).roundToInt() / 10.0} KB"
}
