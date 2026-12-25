package lt.setkus.pliuskis.core.presentation.scan

import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanCandidate

private const val VERY_LIKELY_SCORE = 0.70

private const val PROBABLY_SCORE = 0.40

enum class ConfidenceBand {
    VERY_LIKELY,

    PROBABLY,

    NOT_SURE,
    ;

    companion object {
        fun of(score: Double): ConfidenceBand =
            when {
                score >= VERY_LIKELY_SCORE -> VERY_LIKELY
                score >= PROBABLY_SCORE -> PROBABLY
                else -> NOT_SURE
            }
    }
}

enum class ScanError {
    PHOTO_TOO_LARGE,

    UNSUPPORTED_PHOTO,

    UNAVAILABLE_ON_DEVICE,

    FAILED,
}

enum class KeptVariant {
    OFFLINE,

    UNAVAILABLE,
}

enum class StepStatus {
    WAITING,

    ACTIVE,

    DONE,
}

data class ScanSteps(
    val upload: StepStatus,
    val matches: StepStatus,
    val care: StepStatus,
) {
    internal companion object {
        val UPLOADING = ScanSteps(StepStatus.ACTIVE, StepStatus.WAITING, StepStatus.WAITING)

        val FINDING_MATCHES = ScanSteps(StepStatus.DONE, StepStatus.ACTIVE, StepStatus.WAITING)

        val CHECKING_CARE = ScanSteps(StepStatus.DONE, StepStatus.DONE, StepStatus.ACTIVE)
    }
}

data class ScanOption(
    val candidate: ScanCandidate,
    val band: ConfidenceBand,
)

data class CareCardTarget(
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val basicCareOnly: Boolean,
)

enum class ReportStatus {
    IDLE,

    SENDING,

    SENT,

    FAILED,
}

data class WrongPlantReportState(
    val keepPhotos: Boolean = false,
    val report: ReportStatus = ReportStatus.IDLE,
    val correction: ReportStatus = ReportStatus.IDLE,
)

sealed interface ScanState {
    data object Capturing : ScanState

    class Analysing(
        val photos: List<ByteArray>,
        val steps: ScanSteps,
        val slow: Boolean,
    ) : ScanState

    @Suppress("LongParameterList")
    class Identified(
        val photos: List<ByteArray>,
        val userPhoto: ByteArray,
        val candidate: ScanCandidate,
        val band: ConfidenceBand,
        val gardenPlant: Boolean,
        val scanId: String,
        val provider: IdentificationProvider,
    ) : ScanState

    class LowConfidence(
        val photos: List<ByteArray>,
        val userPhoto: ByteArray,
        val options: List<ScanOption>,
        val scanId: String,
        val provider: IdentificationProvider,
    ) : ScanState

    class NoPlantFound(
        val photos: List<ByteArray>,
        val userPhoto: ByteArray,
    ) : ScanState

    class Kept(
        val variant: KeptVariant,
        val photoCount: Int,
        val firstPhoto: ByteArray,
    ) : ScanState

    class Error(
        val photos: List<ByteArray>,
        val reason: ScanError,
    ) : ScanState
}
