@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase

internal class InMemoryKeptScanStore : KeptScanStore {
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

internal class SwitchableConnectivity(
    online: Boolean,
) : ScanConnectivity {
    private val state = MutableStateFlow(online)

    override val isOnline: Flow<Boolean> = state

    fun set(online: Boolean) {
        state.value = online
    }
}

internal const val KEPT_AT_MILLIS = 4_200L

@OptIn(ExperimentalCoroutinesApi::class)
internal class KeptHarness(
    val repository: ProgressScanRepository,
    val store: InMemoryKeptScanStore,
    val connectivity: SwitchableConnectivity,
    val scanAttempts: ScanAttempts,
    private val scope: TestScope,
) {
    private val viewModels = ViewModelStore()

    private var created = 0

    var nowMillis = KEPT_AT_MILLIS

    val analytics = RecordingSink()

    fun newViewModel(): ScanViewModel {
        created += 1
        return ViewModelProvider.create(
            viewModels,
            viewModelFactory {
                addInitializer(ScanViewModel::class) {
                    ScanViewModel(
                        identifyPlant = IdentifyPlantUseCase(repository),
                        scanAttempts = scanAttempts,
                        keptScans = store,
                        connectivity = connectivity,
                        clock = ScanClock { nowMillis },
                        analytics = analytics,
                        sendWrongPlantReport = SendWrongPlantReportUseCase(NoopReportSender),
                    )
                }
            },
        )["keptHarness$created", ScanViewModel::class]
    }

    suspend fun keepReady(
        photos: List<ByteArray>,
        keptAt: Long,
        outcome: KeptScanOutcome,
    ): KeptScan {
        val scan = store.add(photos, keptAt)
        store.markReady(scan.id, outcome)
        return scan
    }

    fun settle() = scope.testScheduler.runCurrent()

    fun elapse(milliseconds: Long) {
        scope.testScheduler.advanceTimeBy(milliseconds)
        scope.testScheduler.runCurrent()
    }

    fun clear() = viewModels.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runKeptTest(
    online: Boolean = true,
    block: suspend TestScope.(KeptHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness =
                KeptHarness(
                    repository = ProgressScanRepository(),
                    store = InMemoryKeptScanStore(),
                    connectivity = SwitchableConnectivity(online),
                    scanAttempts = ScanAttempts(),
                    scope = this,
                )
            try {
                block(harness)
            } finally {
                harness.clear()
            }
        }
    } finally {
        Dispatchers.resetMain()
    }
}

internal fun ScanResult.asAnswer(): KeptScanOutcome = KeptScanOutcome.Answer(this)
