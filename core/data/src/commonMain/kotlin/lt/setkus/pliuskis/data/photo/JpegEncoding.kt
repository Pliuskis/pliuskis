package lt.setkus.pliuskis.data.photo

internal fun encodeWithinByteCap(encode: (quality: Int) -> ByteArray?): ByteArray? =
    PhotoProcessingLimits.jpegQualities
        .asSequence()
        .mapNotNull { quality -> encode(quality)?.let(JpegSegments::withoutMetadata) }
        .firstOrNull { it.size <= PhotoProcessingLimits.MAX_BYTES }
