package lt.setkus.pliuskis.shared

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase

private const val SCRIPTED_SCAN_ID = "scripted"
private const val SCRIPTED_CHECKING_CARE_MILLIS = 4_000L

class ScriptedScan(
    online: Boolean,
    private val onRequest: (Int) -> Unit,
) {
    private val connectivity = ScriptedConnectivity(online)
    private val keptScans = InMemoryKeptScans()
    private var latest: ScriptedRequest? = null
    private val reportSender = ScriptedReportSender()

    private val repository =
        object : ScanRepository {
            override suspend fun identify(
                photos: List<ByteArray>,
                onPhotosSent: () -> Unit,
            ): ScanResult {
                val request = ScriptedRequest(onPhotosSent)
                latest = request
                onRequest(photos.size)
                return request.answer.await()
            }
        }

    fun createViewModel(): ScanViewModel =
        newScanViewModel(
            identifyPlant = IdentifyPlantUseCase(repository),
            scanAttempts = scanAttempts(),
            keptScans = keptScans,
            connectivity = connectivity,
            clock = { 0L },
            sendWrongPlantReport = SendWrongPlantReportUseCase(reportSender),
            checkingCareMillis = SCRIPTED_CHECKING_CARE_MILLIS,
        )

    fun photosSent() {
        latest?.onPhotosSent?.invoke()
    }

    fun answerIdentified(candidates: List<ScanCandidate>) {
        answer(ScanResult.Identified(SCRIPTED_SCAN_ID, IdentificationProvider.PLANT_ID, false, candidates))
    }

    fun answerNoPlant() {
        answer(ScanResult.NoPlant(SCRIPTED_SCAN_ID, IdentificationProvider.PLANT_ID))
    }

    fun answerUnavailable() {
        latest?.answer?.completeExceptionally(IdentificationUnavailableException())
    }

    private fun answer(result: ScanResult) {
        photosSent()
        latest?.answer?.complete(result)
    }
}

private class ScriptedRequest(
    val onPhotosSent: () -> Unit,
) {
    val answer = CompletableDeferred<ScanResult>()
}

private class ScriptedConnectivity(
    online: Boolean,
) : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(online)
}

internal class InMemoryKeptScans : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan =
        KeptScan("kept-${entries.size + 1}", photos, keptAtMillis, KeptScanState.Waiting).also { entries += it }

    override suspend fun all(): List<KeptScan> = entries.toList()

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) {
        val index = entries.indexOfFirst { it.id == id }
        if (index >= 0) entries[index] = entries[index].copy(state = KeptScanState.Ready(outcome))
    }

    override suspend fun delete(id: String) {
        entries.removeAll { it.id == id }
    }
}
