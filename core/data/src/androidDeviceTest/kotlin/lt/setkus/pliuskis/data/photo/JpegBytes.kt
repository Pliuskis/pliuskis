package lt.setkus.pliuskis.data.photo

private const val MARKER_PREFIX = 0xFF
private const val BYTE_MASK = 0xFF
private const val FIRST_SEGMENT_OFFSET = 2
private const val SEGMENT_HEADER_SIZE = 4
private const val LENGTH_FIELD_SIZE = 2
private const val BITS_PER_BYTE = 8

const val MARKER_APP1 = 0xE1
const val MARKER_APP13 = 0xED
const val MARKER_COMMENT = 0xFE
const val MARKER_START_OF_SCAN = 0xDA
private const val MARKER_END_OF_IMAGE = 0xD9
private const val MARKER_APP0 = 0xE0
private const val MARKER_APP15 = 0xEF

private const val XMP_NAMESPACE = "http://ns.adobe.com/xap/1.0/"
private const val EXIF_HEADER = "Exif\u0000\u0000"

fun ByteArray.startsWithJpegSignature(): Boolean =
    size >= 3 &&
        (this[0].toInt() and BYTE_MASK) == 0xFF &&
        (this[1].toInt() and BYTE_MASK) == 0xD8 &&
        (this[2].toInt() and BYTE_MASK) == 0xFF

fun ByteArray.containsSequence(sequence: ByteArray): Boolean {
    val lastStart = size - sequence.size
    return (0..lastStart).any { start -> sequence.indices.all { this[start + it] == sequence[it] } }
}

fun ByteArray.containsExifHeader(): Boolean = containsSequence(EXIF_HEADER.encodeToByteArray())

fun ByteArray.containsXmpNamespace(): Boolean = containsSequence(XMP_NAMESPACE.encodeToByteArray())

fun ByteArray.headerMarkers(): List<Int> = headerSegments().map { it.marker }

fun ByteArray.withSegmentsAfterAppSegments(vararg segments: ByteArray): ByteArray {
    val firstNonAppSegment = headerSegments().firstOrNull { it.marker !in MARKER_APP0..MARKER_APP15 }
    val insertAt = firstNonAppSegment?.offset ?: FIRST_SEGMENT_OFFSET
    return copyOfRange(0, insertAt) + segments.fold(ByteArray(0)) { all, segment -> all + segment } +
        copyOfRange(insertAt, size)
}

fun segment(
    marker: Int,
    payload: ByteArray,
): ByteArray {
    val length = payload.size + LENGTH_FIELD_SIZE
    return byteArrayOf(
        MARKER_PREFIX.toByte(),
        marker.toByte(),
        (length shr BITS_PER_BYTE).toByte(),
        (length and BYTE_MASK).toByte(),
    ) + payload
}

fun xmpSegment(): ByteArray =
    segment(
        MARKER_APP1,
        (
            "$XMP_NAMESPACE\u0000<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF " +
                "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"><rdf:Description " +
                "xmlns:exif=\"http://ns.adobe.com/exif/1.0/\" exif:GPSLatitude=\"54,41.232N\" " +
                "exif:GPSLongitude=\"25,16.782E\"/></rdf:RDF></x:xmpmeta>"
        ).encodeToByteArray(),
    )

fun iptcSegment(): ByteArray =
    segment(
        MARKER_APP13,
        "Photoshop 3.0\u00008BIM\u0004\u0004\u0000\u0000\u0000\u0000\u0000\u0000".encodeToByteArray(),
    )

fun commentSegment(): ByteArray = segment(MARKER_COMMENT, "TestMake TestModel".encodeToByteArray())

private data class TestJpegSegment(
    val marker: Int,
    val offset: Int,
)

private fun ByteArray.headerSegments(): List<TestJpegSegment> {
    val segments = mutableListOf<TestJpegSegment>()
    var offset = FIRST_SEGMENT_OFFSET
    var walking = true
    while (walking && offset + SEGMENT_HEADER_SIZE <= size) {
        val prefix = this[offset].toInt() and BYTE_MASK
        val marker = this[offset + 1].toInt() and BYTE_MASK
        when {
            prefix != MARKER_PREFIX -> walking = false
            marker == MARKER_PREFIX -> offset += 1
            else -> {
                segments += TestJpegSegment(marker, offset)
                walking = marker != MARKER_START_OF_SCAN && marker != MARKER_END_OF_IMAGE
                val length =
                    ((this[offset + 2].toInt() and BYTE_MASK) shl BITS_PER_BYTE) or
                        (this[offset + 3].toInt() and BYTE_MASK)
                offset += LENGTH_FIELD_SIZE + length
            }
        }
    }
    return segments
}
