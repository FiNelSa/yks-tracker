package com.example.yks.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class QuestionPhotoTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun writeJpeg(name: String, width: Int, height: Int): File {
        val file = File(context.cacheDir, name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        return file
    }

    @Test
    fun importsImageAsBoundedAppPrivateJpeg() = runBlocking {
        val source = writeJpeg("large.jpg", 2400, 1200)

        val path = QuestionPhotos.import(context, Uri.fromFile(source))

        assertNotNull(path)
        val file = File(path!!)
        assertTrue(file.exists())
        assertTrue(file.canonicalPath.startsWith(QuestionPhotos.dir(context).canonicalPath))
        val bytes = file.readBytes()
        assertTrue(bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte())
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        assertEquals(1600, maxOf(options.outWidth, options.outHeight))
        assertEquals(800, minOf(options.outWidth, options.outHeight))
        assertTrue(file.length() < source.length())
    }

    @Test
    fun reorientsImageUsingExifBeforeSaving() = runBlocking {
        val source = writeJpeg("rotated.jpg", 120, 60)
        ExifInterface(source.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }

        val path = QuestionPhotos.import(context, Uri.fromFile(source))

        assertNotNull(path)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        assertEquals(60, options.outWidth)
        assertEquals(120, options.outHeight)
    }

    @Test
    fun rejectsNonImageAndLeavesNoPartialFile() = runBlocking {
        val source = File(context.cacheDir, "not-an-image.jpg").apply { writeText("not an image") }

        assertNull(QuestionPhotos.import(context, Uri.fromFile(source)))
        assertTrue(QuestionPhotos.dir(context).listFiles().orEmpty().isEmpty())
    }

    @Test
    fun deleteRemovesPhotoInsideAppDirButNeverExternalFiles() = runBlocking {
        val path = QuestionPhotos.import(context, Uri.fromFile(writeJpeg("delete-me.jpg", 40, 40)))!!
        val file = File(path)

        QuestionPhotos.delete(context, path)
        assertFalse(file.exists())

        val outside = File(context.cacheDir, "keep.txt").apply { writeText("keep") }
        QuestionPhotos.delete(context, outside.absolutePath)
        assertTrue(outside.exists())
    }
}
