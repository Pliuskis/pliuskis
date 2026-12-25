package lt.setkus.pliuskis.debug

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

private const val MAX_PHOTO_BYTES = 1_048_576
private const val JPEG_QUALITY = 85
private const val PNG_QUALITY = 100
private const val SCALE_STEP = 0.75f
private const val SAMPLE_SIZE = 64
private const val SAMPLE_COLOR = 0xFF5B8C5A

internal fun debugSamplePhoto(): ByteArray {
    val bitmap = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(SAMPLE_COLOR.toInt())
    return bitmap.encoded(Bitmap.CompressFormat.PNG, PNG_QUALITY)
}

internal fun readScanPhoto(
    resolver: ContentResolver,
    uri: Uri,
): ByteArray? = resolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)?.let(::jpegWithinLimit)

private tailrec fun jpegWithinLimit(bitmap: Bitmap): ByteArray {
    val jpeg = bitmap.encoded(Bitmap.CompressFormat.JPEG, JPEG_QUALITY)
    return if (jpeg.size <= MAX_PHOTO_BYTES) {
        jpeg
    } else {
        jpegWithinLimit(
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * SCALE_STEP).toInt(),
                (bitmap.height * SCALE_STEP).toInt(),
                true,
            ),
        )
    }
}

private fun Bitmap.encoded(
    format: Bitmap.CompressFormat,
    quality: Int,
): ByteArray =
    ByteArrayOutputStream().use { output ->
        compress(format, quality, output)
        output.toByteArray()
    }
