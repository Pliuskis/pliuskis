package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.presentation.scan.KeptVariant
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import platform.Foundation.NSData
import kotlin.time.Duration.Companion.seconds

private const val MAX_POLLS = 500

private const val POLL_MILLIS = 20L

private val keptSettings =
    MqttSettings(
        clientId = "story2keptscan",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private val KEPT_PHOTO_ONE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1)
private val KEPT_PHOTO_TWO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2)

private val KEPT_MONSTERA =
    ScanCandidate(
        speciesId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        commonName = "Monstera",
        otherCommonNames = emptyList(),
        score = 0.90,
        gardenPlant = false,
        referencePhotos = listOf("https://example.invalid/m1.jpg"),
    )

private fun answer(scanId: String): ScanResult =
    ScanResult.Identified(
        scanId = scanId,
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates = listOf(KEPT_MONSTERA),
    )

private class KeptNoBrokerTransport : MqttTransport {
    override var listener: MqttTransportListener? = null

    override fun connect(
        host: String,
        port: Int,
        clientId: String,
    ) {
        listener?.onDisconnected()
    }

    override fun disconnect() = Unit

    override fun subscribe(topicFilter: String) = Unit

    override fun unsubscribe(topicFilter: String) = Unit

    override fun publish(
        topic: String,
        payload: NSData,
    ): Int = -1
}

private class MemoryKeptScanStore : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    private var counter = 0

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan {
        counter += 1
        return KeptScan("kept-$counter", photos, keptAtMillis, KeptScanState.Waiting).also { entries += it }
    }

    override suspend fun all(): List<KeptScan> = entries.sortedBy { it.keptAtMillis }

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

private class SwitchConnectivity(
    online: Boolean,
) : ScanConnectivity {
    override val isOnline: Flow<Boolean> = MutableStateFlow(online)
}

private class AnnouncedScans : ScanReadyAnnouncer {
    val ids = mutableListOf<String>()

    override fun announce(scanId: String) {
        ids += scanId
    }
}

private class AnsweringRepository(
    private val result: ScanResult,
) : ScanRepository {
    val requests = CompletableDeferred<List<ByteArray>>()

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        requests.complete(photos)
        onPhotosSent()
        return result
    }
}

private class KeptSharedHarness {
    private val viewModels = ViewModelStore()

    fun scanViewModel(): ScanViewModel =
        ViewModelProvider.create(
            viewModels,
            viewModelFactory { addInitializer(ScanViewModel::class) { createScanViewModel() } },
        )[ScanViewModel::class]

    fun clear() = viewModels.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithSharedKept(
    store: KeptScanStore,
    online: Boolean,
    announcer: ScanReadyAnnouncer = AnnouncedScans(),
    repository: ScanRepository = AnsweringRepository(answer("shared-scan")),
    block: suspend TestScope.(KeptSharedHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(keptSettings, KeptNoBrokerTransport())
        loadKoinModules(
            module {
                single<KeptScanStore> { store }
                single<ScanClock> { ScanClock { 3_000L } }
                single<ScanConnectivity> { SwitchConnectivity(online) }
                single<ScanReadyAnnouncer> { announcer }
                single<ScanRepository> { repository }
            },
        )
        runTest(dispatcher, timeout = 60.seconds) {
            val harness = KeptSharedHarness()
            try {
                block(harness)
            } finally {
                harness.clear()
            }
        }
    } finally {
        stopKoin()
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class Story2KeptScanSharedApiTest :
    FunSpec({
        test("testStory2_swiftReadsTheKeptScanStateWithVariantPhotoCountAndFirstPhoto") {
            runWithSharedKept(MemoryKeptScanStore(), online = false) { harness ->
                val viewModel = harness.scanViewModel()

                viewModel.scan(listOf(KEPT_PHOTO_ONE, KEPT_PHOTO_TWO))
                testScheduler.advanceUntilIdle()

                val kept = viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
                kept.variant shouldBe KeptVariant.OFFLINE
                kept.photoCount shouldBe 2
                kept.firstPhoto.toList() shouldBe KEPT_PHOTO_ONE.toList()
            }
        }

        test("testStory2_swiftGetsTheOldestUnopenedReadyResultAsAScanViewModelInItsResultState") {
            val store = MemoryKeptScanStore()
            runWithSharedKept(store, online = false) {
                val older = store.add(listOf(KEPT_PHOTO_ONE), 1_000)
                store.markReady(older.id, KeptScanOutcome.Answer(answer("older")))
                val newer = store.add(listOf(KEPT_PHOTO_TWO), 2_000)
                store.markReady(newer.id, KeptScanOutcome.Answer(answer("newer")))

                val first = createOldestReadyScanViewModel()
                testScheduler.advanceUntilIdle()
                val byId = createReadyScanViewModel(newer.id)
                testScheduler.advanceUntilIdle()

                first.state.value
                    .shouldBeInstanceOf<ScanState.Identified>()
                    .userPhoto
                    .toList() shouldBe
                    KEPT_PHOTO_ONE.toList()
                byId.state.value
                    .shouldBeInstanceOf<ScanState.Identified>()
                    .userPhoto
                    .toList() shouldBe
                    KEPT_PHOTO_TWO.toList()
            }
        }

        test("testStory2_swiftStartsTheSendingAndAWaitingScanBecomesReadyAndIsAnnouncedOnce") {
            val store = MemoryKeptScanStore()
            val announcer = AnnouncedScans()
            runWithSharedKept(store, online = true, announcer = announcer) {
                val waiting = store.add(listOf(KEPT_PHOTO_ONE, KEPT_PHOTO_TWO), 1_000)

                startKeptScanSending()
                var attempts = 0
                while (announcer.ids.isEmpty() && attempts < MAX_POLLS) {
                    testScheduler.advanceUntilIdle()
                    withContext(Dispatchers.Default) { delay(POLL_MILLIS) }
                    attempts += 1
                }
                testScheduler.advanceUntilIdle()

                announcer.ids shouldBe listOf(waiting.id)
                store
                    .all()
                    .single()
                    .state
                    .shouldBeInstanceOf<KeptScanState.Ready>()
            }
        }
    })
