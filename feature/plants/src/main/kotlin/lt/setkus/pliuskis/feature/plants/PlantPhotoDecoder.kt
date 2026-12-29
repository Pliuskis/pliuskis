package lt.setkus.pliuskis.feature.plants

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

suspend fun decodePlantPhoto(
    bytes: ByteArray,
    widthPx: Int,
    heightPx: Int,
): Bitmap? =
    withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, widthPx, heightPx)
                }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } else {
            null
        }
    }

private fun sampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    widthPx: Int,
    heightPx: Int,
): Int {
    val coverScale = max(widthPx.toFloat() / sourceWidth, heightPx.toFloat() / sourceHeight)
    var sample = 1
    while (coverScale > 0 && sample * 2 * coverScale <= 1) sample *= 2
    return sample
}
