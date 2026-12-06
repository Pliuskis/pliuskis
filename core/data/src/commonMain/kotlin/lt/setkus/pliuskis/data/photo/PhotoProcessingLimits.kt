package lt.setkus.pliuskis.data.photo

object PhotoProcessingLimits {
    const val MAX_PIXELS = 1_000_000
    const val MAX_BYTES = 1_048_576
    const val FIRST_JPEG_QUALITY = 85
    const val JPEG_QUALITY_STEP = 10
    const val LAST_JPEG_QUALITY = 25

    val jpegQualities: IntProgression = FIRST_JPEG_QUALITY downTo LAST_JPEG_QUALITY step JPEG_QUALITY_STEP
}
