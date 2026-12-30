package lt.setkus.pliuskis.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import lt.setkus.pliuskis.data.scan.SystemScanClock
import lt.setkus.pliuskis.data.scan.applicationSupportPath
import lt.setkus.pliuskis.data.scan.keptScanDirectory

private const val SCRIPTED_READY_SCAN_ID = "scripted-ready"

class ScriptedReadyScans private constructor(
    private val store: KeptScanStore,
    private val clock: ScanClock = SystemScanClock,
) {
    val readyScans: ReadyScans = ReadyScans(store, clock, ::scriptedViewModel)

    @Throws(CancellationException::class)
    suspend fun seedIdentified(
        photo: ByteArray,
        candidates: List<ScanCandidate>,
    ): String =
        seed(
            photo,
            KeptScanOutcome.Answer(
                ScanResult.Identified(SCRIPTED_READY_SCAN_ID, IdentificationProvider.PLANT_ID, false, candidates),
            ),
        )

    @Throws(CancellationException::class)
    suspend fun seedNoPlant(photo: ByteArray): String =
        seed(
            photo,
            KeptScanOutcome.Answer(ScanResult.NoPlant(SCRIPTED_READY_SCAN_ID, IdentificationProvider.PLANT_ID)),
        )

    @Throws(CancellationException::class)
    suspend fun reset() {
        store.all().forEach { store.delete(it.id) }
    }

    private suspend fun seed(
        photo: ByteArray,
        outcome: KeptScanOutcome,
    ): String {
        val kept = store.add(listOf(photo), clock.nowMillis())
        store.markReady(kept.id, outcome)
        return kept.id
    }

    private fun scriptedViewModel(): ScanViewModel =
        newScanViewModel(
            identifyPlant = IdentifyPlantUseCase(UnansweredScans),
            scanAttempts = scanAttempts(),
            keptScans = store,
            connectivity = OnlineScans,
            clock = clock,
            sendWrongPlantReport = SendWrongPlantReportUseCase(ScriptedReportSender()),
        )

    companion object {
        fun inMemory(): ScriptedReadyScans = ScriptedReadyScans(InMemoryKeptScans())

        fun inFolder(name: String): ScriptedReadyScans =
            ScriptedReadyScans(FileKeptScanStore(keptScanDirectory("${applicationSupportPath()}/$name")))
    }
}

private object UnansweredScans : ScanRepository {
    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult = awaitCancellation()
}

internal object OnlineScans : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(true)
}
