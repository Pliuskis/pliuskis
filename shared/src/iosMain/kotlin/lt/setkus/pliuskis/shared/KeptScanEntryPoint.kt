package lt.setkus.pliuskis.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.scan.KeptScanRound
import lt.setkus.pliuskis.core.scan.KeptScanSender
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ReadyScanAnnouncements
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer
import lt.setkus.pliuskis.core.scan.deleteExpired
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.mp.KoinPlatform

internal val sharedKeptScanModule =
    module {
        single<ScanReadyAnnouncer> { ReadyScanAnnouncements() }
        single {
            KeptScanSender(
                store = get(),
                repository = get(),
                connectivity = get(),
                announcer = get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                clock = get(),
            )
        } onClose { it?.stop() }
    }

enum class KeptScanSendOutcome {
    SENT,

    UNAVAILABLE,

    OFFLINE,
}

class KeptScanSendRound(
    val outcome: KeptScanSendOutcome,
    val readyScanIds: List<String>,
)

class ReadyScans internal constructor(
    private val store: KeptScanStore,
    private val clock: ScanClock,
    private val newViewModel: () -> ScanViewModel,
) {
    @Throws(CancellationException::class)
    suspend fun open(scanId: String?): ScanViewModel? {
        store.deleteExpired(clock.nowMillis())
        return store
            .all()
            .firstOrNull { it.state is KeptScanState.Ready && (scanId == null || it.id == scanId) }
            ?.let { ready -> newViewModel().also { it.openReady(ready.id) } }
    }
}

fun createReadyScanViewModel(scanId: String): ScanViewModel = createScanViewModel().also { it.openReady(scanId) }

fun createOldestReadyScanViewModel(): ScanViewModel = createScanViewModel().also { it.openOldestReady() }

fun readyScans(): ReadyScans {
    val koin = KoinPlatform.getKoin()
    return ReadyScans(koin.get(), koin.get(), ::createScanViewModel)
}

fun startKeptScanSending() {
    KoinPlatform.getKoin().get<KeptScanSender>().start()
}

@Throws(CancellationException::class)
suspend fun sendWaitingKeptScans(): KeptScanSendRound =
    when (val round = KoinPlatform.getKoin().get<KeptScanSender>().sendWaitingNow()) {
        is KeptScanRound.Sent -> KeptScanSendRound(KeptScanSendOutcome.SENT, round.readyScanIds)
        KeptScanRound.Unavailable -> KeptScanSendRound(KeptScanSendOutcome.UNAVAILABLE, emptyList())
        KeptScanRound.Offline -> KeptScanSendRound(KeptScanSendOutcome.OFFLINE, emptyList())
    }

fun readyKeptScanIds(): Flow<String> =
    (KoinPlatform.getKoin().get<ScanReadyAnnouncer>() as? ReadyScanAnnouncements)?.ready ?: emptyFlow()

fun useOfflineScanConnectivity() {
    loadKoinModules(
        module {
            single<ScanConnectivity> {
                object : ScanConnectivity {
                    override val isOnline: Flow<Boolean> = flowOf(false)
                }
            }
        },
    )
}
