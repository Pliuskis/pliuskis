package lt.setkus.pliuskis.data.photo

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

private const val FIRST_TRANSPOSING_ORIENTATION = 5
private const val LAST_TRANSPOSING_ORIENTATION = 8
private val TRANSPOSING_ORIENTATIONS = FIRST_TRANSPOSING_ORIENTATION..LAST_TRANSPOSING_ORIENTATION

data class PixelSize(
    val width: Int,
    val height: Int,
) {
    val pixels: Long get() = width.toLong() * height

    fun transposed(): PixelSize = PixelSize(height, width)

    fun orientedBy(exifOrientation: Int): PixelSize = if (transposesAxes(exifOrientation)) transposed() else this

    fun fittedToPixelLimit(): PixelSize =
        if (pixels <= PhotoProcessingLimits.MAX_PIXELS) this else scaledDownTo(PhotoProcessingLimits.MAX_PIXELS)

    private fun scaledDownTo(maxPixels: Int): PixelSize {
        val scale = sqrt(maxPixels.toDouble() / pixels)
        var fitted = PixelSize(max(1, floor(width * scale).toInt()), max(1, floor(height * scale).toInt()))
        while (fitted.pixels > maxPixels) {
            fitted =
                if (fitted.width >= fitted.height) {
                    fitted.copy(width = fitted.width - 1)
                } else {
                    fitted.copy(height = fitted.height - 1)
                }
        }
        return fitted
    }

    companion object {
        fun transposesAxes(exifOrientation: Int): Boolean = exifOrientation in TRANSPOSING_ORIENTATIONS
    }
}
