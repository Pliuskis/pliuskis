package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanRound
import lt.setkus.pliuskis.core.scan.KeptScanSender
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private const val HEADER = "X-Photo-Training"

private class WaitingScans : KeptScanStore {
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

private object Online : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(true)
}

private suspend fun sendKeptScan(
    choice: PhotoTrainingChoice,
    scope: CoroutineScope,
): RecordedScanRequest {
    val backend = FakeScanBackend()
    val repository =
        ScanApiRepository(
            settings = testScanApiSettings(),
            http = HttpClient(backend.engine),
            tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
            now = backend.clock::now,
            photoTraining = choice,
        )
    val store = WaitingScans()
    store.add(listOf(JPEG_PHOTO), keptAtMillis = 1L)
    val sender = KeptScanSender(store, repository, Online, ScanReadyAnnouncer { }, scope, clock = { 1L })

    val round = sender.sendWaitingNow()

    (round is KeptScanRound.Sent) shouldBe true
    return backend.scanRequests.single()
}

class Story2PhotoTrainingKeptScanSenderTest :
    FunSpec({
        test("testStory2_aKeptScanSentWithTheChoiceOnCarriesTheHeader") {
            runTest {
                sendKeptScan(InMemoryPhotoTrainingChoice(true), backgroundScope).header(HEADER) shouldBe "allowed"
            }
        }

        test("testStory2_aKeptScanSentWithTheChoiceOffCarriesNoHeader") {
            runTest {
                sendKeptScan(InMemoryPhotoTrainingChoice(false), backgroundScope).header(HEADER) shouldBe null
            }
        }
    })
