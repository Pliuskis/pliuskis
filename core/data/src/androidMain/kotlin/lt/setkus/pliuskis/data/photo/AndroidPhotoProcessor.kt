package lt.setkus.pliuskis.data.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

private const val HALF_TURN = 180f
private const val QUARTER_TURN = 90f

class AndroidPhotoProcessor : PhotoProcessor {
    override fun process(source: ByteArray): ByteArray? {
        val orientation = exifOrientation(source)
        val upright = storedSize(source)?.let { stored -> decodeUpright(source, stored, orientation) }
        val jpeg =
            upright?.let { bitmap ->
                val encoded = encodeWithinByteCap { quality -> bitmap.toJpeg(quality) }
                bitmap.recycle()
                encoded
            }
        return jpeg
    }

    private fun storedSize(source: ByteArray): PixelSize? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, options)
        return PixelSize(options.outWidth, options.outHeight).takeIf { it.width > 0 && it.height > 0 }
    }

    private fun exifOrientation(source: ByteArray): Int =
        runCatching {
            ExifInterface(ByteArrayInputStream(source))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun decodeUpright(
        source: ByteArray,
        stored: PixelSize,
        orientation: Int,
    ): Bitmap? {
        val uprightTarget = stored.orientedBy(orientation).fittedToPixelLimit()
        val storedTarget = uprightTarget.orientedBy(orientation)
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize(stored, storedTarget)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val decoded = BitmapFactory.decodeByteArray(source, 0, source.size, options)
        return decoded?.let { scaledOntoWhite(it, storedTarget) }?.let { rotated(it, orientation) }
    }

    private fun sampleSize(
        stored: PixelSize,
        target: PixelSize,
    ): Int {
        var sample = 1
        while (stored.width / (sample * 2) >= target.width && stored.height / (sample * 2) >= target.height) {
            sample *= 2
        }
        return sample
    }

    private fun scaledOntoWhite(
        decoded: Bitmap,
        target: PixelSize,
    ): Bitmap {
        val scaled = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        Canvas(scaled).apply {
            drawColor(Color.WHITE)
            drawBitmap(
                decoded,
                Rect(0, 0, decoded.width, decoded.height),
                Rect(0, 0, target.width, target.height),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
            )
        }
        decoded.recycle()
        return scaled
    }

    private fun rotated(
        bitmap: Bitmap,
        orientation: Int,
    ): Bitmap {
        val matrix = orientationMatrix(orientation)
        val upright =
            if (matrix.isIdentity) {
                bitmap
            } else {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also { bitmap.recycle() }
            }
        return upright
    }

    private fun orientationMatrix(orientation: Int): Matrix =
        Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(HALF_TURN)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    setRotate(QUARTER_TURN)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(QUARTER_TURN)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    setRotate(-QUARTER_TURN)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-QUARTER_TURN)
                else -> reset()
            }
        }

    private fun Bitmap.toJpeg(quality: Int): ByteArray? {
        val stream = ByteArrayOutputStream()
        val written = compress(Bitmap.CompressFormat.JPEG, quality, stream)
        return if (written) stream.toByteArray() else null
    }
}
