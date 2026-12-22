package com.example.yks.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * App-private copies of question photos. Originals stay untouched; imported images are downscaled to
 * at most [MAX_DIMENSION] px, EXIF-rotated, and saved as JPEG so lists stay light.
 */
object QuestionPhotos {
    const val MAX_DIMENSION = 1600
    const val JPEG_QUALITY = 80
    private const val DIR = "question_photos"
    private const val CAMERA_DIR = "question_camera"

    fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** FileProvider-backed temp destination for the system camera. */
    fun newCameraFile(context: Context): File {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        return File(dir, "camera_${UUID.randomUUID()}.jpg")
    }

    suspend fun import(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        var raw: File? = null
        var target: File? = null
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        try {
            raw = File.createTempFile("import_", ".jpg", app.cacheDir)
            val input = app.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { stream -> raw.outputStream().use { out -> stream.copyTo(out) } }
            if (raw.length() == 0L || !looksLikeImage(raw)) return@withContext null

            val exif = ExifInterface(raw.absolutePath)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(raw.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_DIMENSION * 2) sample *= 2
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeFile(raw.absolutePath, decodeOptions) ?: return@withContext null

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            }
            val swapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientation == ExifInterface.ORIENTATION_TRANSVERSE
            val rotatedWidth = if (swapped) decoded.height else decoded.width
            val rotatedHeight = if (swapped) decoded.width else decoded.height
            val scale = (MAX_DIMENSION.toFloat() / max(rotatedWidth, rotatedHeight)).coerceAtMost(1f)
            if (scale < 1f) matrix.postScale(scale, scale)

            oriented = if (orientation == ExifInterface.ORIENTATION_NORMAL && scale == 1f) decoded
            else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

            val newFile = File(dir(app), "q_${UUID.randomUUID()}.jpg")
            target = newFile
            val ok = FileOutputStream(newFile).use { out ->
                oriented.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (!ok) {
                newFile.delete()
                target = null
                return@withContext null
            }
            target = null
            newFile.absolutePath
        } catch (_: Exception) {
            target?.delete()
            null
        } finally {
            if (oriented != null && oriented !== decoded) oriented.recycle()
            decoded?.recycle()
            raw?.delete()
        }
    }

    /** Rejects corrupt/mislabeled picks before they reach the decoder. */
    private fun looksLikeImage(file: File): Boolean {
        val head = ByteArray(16)
        val read = file.inputStream().use { it.read(head) }
        if (read < 4) return false
        val jpeg = read >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte()
        val png = read >= 8 && head[0] == 0x89.toByte() && head[1] == 0x50.toByte() &&
            head[2] == 0x4E.toByte() && head[3] == 0x47.toByte()
        val gif = head[0] == 0x47.toByte() && head[1] == 0x49.toByte() && head[2] == 0x46.toByte()
        val webp = read >= 12 && String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(head, 8, 4, Charsets.US_ASCII) == "WEBP"
        val heif = read >= 12 && String(head, 4, 4, Charsets.US_ASCII) == "ftyp"
        return jpeg || png || gif || webp || heif
    }

    /** Removes only files inside the app-private question photo directory. */
    suspend fun delete(context: Context, path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        try {
            val root = dir(context).canonicalFile
            val file = File(path).canonicalFile
            if (file.parentFile == root && file.name != root.name) file.delete()
        } catch (_: Exception) {
            // best effort; a stale file must never crash cleanup
        }
    }
}
