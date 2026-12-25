package lt.setkus.pliuskis.data.photo

private const val BYTE_MASK = 0xFF
private const val MARKER_PREFIX = 0xFF
private const val MARKER_START_OF_IMAGE = 0xD8
private const val MARKER_START_OF_SCAN = 0xDA
private const val MARKER_APP0 = 0xE0
private const val MARKER_APP2 = 0xE2
private const val MARKER_APP14 = 0xEE
private const val MARKER_APP15 = 0xEF
private const val MARKER_COMMENT = 0xFE
private const val MARKER_SIZE = 2
private const val LENGTH_SIZE = 2
private const val BITS_PER_BYTE = 8
private val APP_MARKERS = MARKER_APP0..MARKER_APP15
private val KEPT_APP_MARKERS = setOf(MARKER_APP0, MARKER_APP2, MARKER_APP14)

internal object JpegSegments {
    fun withoutMetadata(jpeg: ByteArray): ByteArray? {
        val kept = mutableListOf(0 until MARKER_SIZE)
        var offset = MARKER_SIZE
        var scanStart: Int? = null
        var valid = jpeg.startsWithStartOfImage()
        while (valid && scanStart == null) {
            val marker = jpeg.markerAt(offset)
            when {
                marker == null -> valid = false
                marker == MARKER_PREFIX -> offset += 1
                marker == MARKER_START_OF_SCAN -> scanStart = offset
                else -> {
                    val end = jpeg.segmentEnd(offset)
                    if (end != null && keeps(marker)) kept += offset until end
                    valid = end != null
                    offset = end ?: offset
                }
            }
        }
        return scanStart?.takeIf { valid }?.let { start -> jpeg.joined(kept + listOf(start until jpeg.size)) }
    }

    private fun keeps(marker: Int): Boolean =
        marker != MARKER_COMMENT && (marker !in APP_MARKERS || marker in KEPT_APP_MARKERS)

    private fun ByteArray.startsWithStartOfImage(): Boolean =
        size >= MARKER_SIZE && unsigned(0) == MARKER_PREFIX && unsigned(1) == MARKER_START_OF_IMAGE

    private fun ByteArray.markerAt(offset: Int): Int? =
        if (offset + MARKER_SIZE <= size && unsigned(offset) == MARKER_PREFIX) unsigned(offset + 1) else null

    private fun ByteArray.segmentEnd(offset: Int): Int? {
        val lengthAt = offset + MARKER_SIZE
        val length =
            if (lengthAt + LENGTH_SIZE <= size) {
                (unsigned(lengthAt) shl BITS_PER_BYTE) or unsigned(lengthAt + 1)
            } else {
                0
            }
        val end = lengthAt + length
        return end.takeIf { length >= LENGTH_SIZE && it <= size }
    }

    private fun ByteArray.unsigned(index: Int): Int = this[index].toInt() and BYTE_MASK

    private fun ByteArray.joined(ranges: List<IntRange>): ByteArray {
        val output = ByteArray(ranges.sumOf { it.last - it.first + 1 })
        var position = 0
        ranges.forEach { range ->
            copyInto(output, position, range.first, range.last + 1)
            position += range.last - range.first + 1
        }
        return output
    }
}
