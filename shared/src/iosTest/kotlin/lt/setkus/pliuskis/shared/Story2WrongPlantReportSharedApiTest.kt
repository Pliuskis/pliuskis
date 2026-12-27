package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import platform.Foundation.NSData
import kotlin.time.Duration.Companion.seconds

private val reportSettings =
    MqttSettings(
        clientId = "story2wrongplantreport",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private val REPORT_PHOTO_ONE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1)
private val REPORT_PHOTO_TWO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2)

private val REPORT_MONSTERA =
    ScanCandidate(
        speciesId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        commonName = "Monstera",
        otherCommonNames = emptyList(),
        score = 0.90,
        gardenPlant = false,
        referencePhotos = listOf("https://example.invalid/m1.jpg"),
    )

private class ReportNoBrokerTransport : MqttTransport {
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

private class OnlineConnectivity : ScanConnectivity {
    override val isOnline: Flow<Boolean> = MutableStateFlow(true)
}

private class ConfidentRepository : ScanRepository {
    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        onPhotosSent()
        return ScanResult.Identified(
            scanId = "scan-confident",
            provider = IdentificationProvider.PLANT_ID,
            reranked = false,
            candidates = listOf(REPORT_MONSTERA),
        )
    }
}

private class RecordingReportSender : WrongPlantReportSender {
    val reports = mutableListOf<WrongPlantReport>()

    override suspend fun send(report: WrongPlantReport) {
        reports += report
    }
}

private class ReportSharedHarness {
    private val store = ViewModelStore()

    fun scanViewModel(): ScanViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory { addInitializer(ScanViewModel::class) { createScanViewModel() } },
        )[ScanViewModel::class]

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithSharedReport(
    sender: WrongPlantReportSender,
    block: suspend TestScope.(ReportSharedHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(reportSettings, ReportNoBrokerTransport())
        loadKoinModules(
            module {
                single<ScanConnectivity> { OnlineConnectivity() }
                single<ScanRepository> { ConfidentRepository() }
                single<WrongPlantReportSender> { sender }
            },
        )
        runTest(dispatcher, timeout = 60.seconds) {
            val harness = ReportSharedHarness()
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
class Story2WrongPlantReportSharedApiTest :
    FunSpec({
        test("testStory2_swiftApiExposesTheReportStateAndSetKeepPhotosAndSendReachTheSender") {
            val sender = RecordingReportSender()
            runWithSharedReport(sender) { harness ->
                val viewModel = harness.scanViewModel()
                viewModel.scan(listOf(REPORT_PHOTO_ONE, REPORT_PHOTO_TWO))
                testScheduler.advanceUntilIdle()
                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.Identified>()
                    .scanId shouldBe "scan-confident"
                viewModel.wrongPlantReport.value.keepPhotos shouldBe false
                viewModel.wrongPlantReport.value.report.name shouldBe "IDLE"

                viewModel.setKeepPhotos(true)
                viewModel.sendWrongPlantReport()
                testScheduler.advanceUntilIdle()

                viewModel.wrongPlantReport.value.report.name shouldBe "SENT"
                viewModel.wrongPlantReport.value.keepPhotos shouldBe true
                sender.reports.size shouldBe 1
                val report = sender.reports.single()
                report.scanId shouldBe "scan-confident"
                report.keepPhotos shouldBe true
                report.photos.map { it.toList() } shouldBe listOf(REPORT_PHOTO_ONE.toList(), REPORT_PHOTO_TWO.toList())
            }
        }
    })
