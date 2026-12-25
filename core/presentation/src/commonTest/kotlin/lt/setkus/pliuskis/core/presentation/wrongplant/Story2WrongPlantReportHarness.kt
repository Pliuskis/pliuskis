@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.wrongplant

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.FakeScanRepository
import lt.setkus.pliuskis.core.presentation.scan.InMemoryKeptScanStore
import lt.setkus.pliuskis.core.presentation.scan.KEPT_AT_MILLIS
import lt.setkus.pliuskis.core.presentation.scan.MINI_MONSTERA
import lt.setkus.pliuskis.core.presentation.scan.MONSTERA
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.SPLIT_LEAF
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.SwitchableConnectivity
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender

internal val POTHOS =
    CareCardTarget(
        speciesId = "epipremnum-aureum",
        commonName = "Pothos",
        latinName = "Epipremnum aureum",
        basicCareOnly = false,
    )

internal fun confidentReportFixture(): ScanResult =
    ScanResult.Identified(
        scanId = "scan-confident",
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates = listOf(MONSTERA, MINI_MONSTERA, SPLIT_LEAF),
    )

internal fun lowConfidenceReportFixture(): ScanResult =
    ScanResult.Identified(
        scanId = "scan-low",
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates =
            listOf(
                MONSTERA.copy(score = 0.55),
                MINI_MONSTERA.copy(score = 0.30),
                SPLIT_LEAF.copy(score = 0.10),
            ),
    )

internal fun noPlantReportFixture(): ScanResult =
    ScanResult.NoPlant(scanId = "scan-none", provider = IdentificationProvider.PLANT_ID)

internal class RecordingSender : WrongPlantReportSender {
    val reports = mutableListOf<WrongPlantReport>()

    val events = mutableListOf<String>()

    var onSend: suspend (WrongPlantReport) -> Unit = {}

    override suspend fun send(report: WrongPlantReport) {
        reports += report
        val index = reports.size
        events += "start:$index"
        try {
            onSend(report)
        } finally {
            events += "end:$index"
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class ReportHarness(
    val repository: FakeScanRepository,
    val sender: RecordingSender,
    val keptScans: InMemoryKeptScanStore,
    online: Boolean,
    private val scope: TestScope,
) {
    private val connectivity = SwitchableConnectivity(online)

    private val store = ViewModelStore()

    private var created = 0

    fun viewModel(): ScanViewModel {
        created += 1
        return ViewModelProvider.create(
            store,
            viewModelFactory {
                addInitializer(ScanViewModel::class) {
                    ScanViewModel(
                        identifyPlant = IdentifyPlantUseCase(repository),
                        scanAttempts = ScanAttempts(),
                        keptScans = keptScans,
                        connectivity = connectivity,
                        clock = ScanClock { KEPT_AT_MILLIS },
                        sendWrongPlantReport = SendWrongPlantReportUseCase(sender),
                    )
                }
            },
        )["reportHarness$created", ScanViewModel::class]
    }

    fun scanned(
        result: ScanResult,
        photos: List<ByteArray> = listOf(PHOTO_1, PHOTO_2),
    ): ScanViewModel {
        repository.onIdentify = { photosSent ->
            photosSent()
            result
        }
        val viewModel = viewModel()
        viewModel.scan(photos)
        settle()
        return viewModel
    }

    fun settle() = scope.testScheduler.advanceUntilIdle()

    fun runCurrent() = scope.testScheduler.runCurrent()

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runReportTest(
    online: Boolean = true,
    block: suspend TestScope.(ReportHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness =
                ReportHarness(
                    repository = FakeScanRepository(),
                    sender = RecordingSender(),
                    keptScans = InMemoryKeptScanStore(),
                    online = online,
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

internal fun ScanViewModel.shouldShowReport(
    keepPhotos: Boolean,
    report: String,
    correction: String,
) {
    val state = wrongPlantReport.value
    state.keepPhotos shouldBe keepPhotos
    state.report.name shouldBe report
    state.correction.name shouldBe correction
}
