package lt.setkus.pliuskis.core.scan

data class KeptScan(
    val id: String,
    val photos: List<ByteArray>,
    val keptAtMillis: Long,
    val state: KeptScanState,
)

sealed interface KeptScanState {
    data object Waiting : KeptScanState

    data class Ready(
        val outcome: KeptScanOutcome,
    ) : KeptScanState
}

sealed interface KeptScanOutcome {
    data class Answer(
        val result: ScanResult,
    ) : KeptScanOutcome

    data class Failure(
        val reason: KeptScanFailure,
    ) : KeptScanOutcome
}

enum class KeptScanFailure {
    PHOTO_TOO_LARGE,

    UNSUPPORTED_PHOTO,

    UNAVAILABLE_ON_DEVICE,

    FAILED,
}
