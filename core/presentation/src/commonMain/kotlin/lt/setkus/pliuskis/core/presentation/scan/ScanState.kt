package lt.setkus.pliuskis.core.presentation.scan

import lt.setkus.pliuskis.core.scan.ScanCandidate

private const val VERY_LIKELY_SCORE = 0.70

private const val PROBABLY_SCORE = 0.40

enum class ConfidenceBand {
    VERY_LIKELY,

    PROBABLY,

    NOT_SURE,
    ;

    companion object {
        fun of(score: Double): ConfidenceBand = when {
            score >= VERY_LIKELY_SCORE -> VERY_LIKELY
            score >= PROBABLY_SCORE -> PROBABLY
            else -> NOT_SURE
        }
    }
}

enum class ScanError {
    PHOTO_TOO_LARGE,

    UNSUPPORTED_PHOTO,

    FAILED,
}

data class ScanOption(val candidate: ScanCandidate, val band: ConfidenceBand)

data class CareCardTarget(
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val basicCareOnly: Boolean,
)

sealed interface ScanState {
    data object Capturing : ScanState

    class Uploading(val photos: List<ByteArray>) : ScanState

    class Analysing(val photos: List<ByteArray>) : ScanState

    class Identified(
        val photos: List<ByteArray>,
        val userPhoto: ByteArray,
        val candidate: ScanCandidate,
        val band: ConfidenceBand,
        val gardenPlant: Boolean,
    ) : ScanState

    class LowConfidence(
        val photos: List<ByteArray>,
        val userPhoto: ByteArray,
        val options: List<ScanOption>,
    ) : ScanState

    class NoPlantFound(val photos: List<ByteArray>, val userPhoto: ByteArray) : ScanState

    class QueuedOffline(val photos: List<ByteArray>) : ScanState

    class Error(val photos: List<ByteArray>, val reason: ScanError) : ScanState
}
