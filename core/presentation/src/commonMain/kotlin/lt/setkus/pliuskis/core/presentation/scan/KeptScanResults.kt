package lt.setkus.pliuskis.core.presentation.scan

import arrow.core.Either
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.deleteExpired

internal fun Throwable.keptVariant(): KeptVariant? =
    when (this) {
        is ScanNetworkException -> KeptVariant.OFFLINE
        is IdentificationUnavailableException -> KeptVariant.UNAVAILABLE
        else -> null
    }

internal suspend fun KeptScanStore.keep(
    photos: List<ByteArray>,
    variant: KeptVariant,
    clock: ScanClock,
): ScanState =
    Either.catch { add(photos, clock.nowMillis()) }.fold(
        ifLeft = { ScanState.Error(photos, ScanError.FAILED) },
        ifRight = { ScanState.Kept(variant, photos.size, photos.first()) },
    )

internal suspend fun KeptScanStore.takeReady(
    clock: ScanClock,
    pick: (KeptScan) -> Boolean,
): ScanState? {
    val now = clock.nowMillis()
    deleteExpired(now)
    val ready = all().firstOrNull { it.state is KeptScanState.Ready && pick(it) }
    ready?.let { delete(it.id) }
    return ready?.let { scan -> (scan.state as? KeptScanState.Ready)?.outcome?.let { keptResult(scan.photos, it) } }
}

private fun keptResult(
    photos: List<ByteArray>,
    outcome: KeptScanOutcome,
): ScanState =
    when (outcome) {
        is KeptScanOutcome.Answer -> resultState(photos, outcome.result)
        is KeptScanOutcome.Failure ->
            ScanState.Error(
                photos,
                when (outcome.reason) {
                    KeptScanFailure.PHOTO_TOO_LARGE -> ScanError.PHOTO_TOO_LARGE
                    KeptScanFailure.UNSUPPORTED_PHOTO -> ScanError.UNSUPPORTED_PHOTO
                    KeptScanFailure.UNAVAILABLE_ON_DEVICE -> ScanError.UNAVAILABLE_ON_DEVICE
                    KeptScanFailure.FAILED -> ScanError.FAILED
                },
            )
    }
