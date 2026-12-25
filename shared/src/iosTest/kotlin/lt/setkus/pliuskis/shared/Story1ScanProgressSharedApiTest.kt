package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.CameraViewModel
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.StepStatus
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

private val progressSettings =
    MqttSettings(
        clientId = "story1scanprogress",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private val PROGRESS_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

private class ProgressNoBrokerTransport : MqttTransport {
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

private class UnansweredScanRepository : ScanRepository {
    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult = awaitCancellation()
}

private class ProgressSharedHarness {
    private val store = ViewModelStore()

    fun scanViewModel(): ScanViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory { addInitializer(ScanViewModel::class) { createScanViewModel() } },
        )[ScanViewModel::class]

    fun cameraViewModel(startingPhoto: ByteArray): CameraViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory { addInitializer(CameraViewModel::class) { createCameraViewModel(startingPhoto) } },
        )[CameraViewModel::class]

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithSharedProgress(
    scanRepository: ScanRepository? = null,
    block: suspend TestScope.(ProgressSharedHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(progressSettings, ProgressNoBrokerTransport())
        scanRepository?.let { repository -> loadKoinModules(module { single<ScanRepository> { repository } }) }
        runTest(dispatcher, timeout = 60.seconds) {
            val harness = ProgressSharedHarness()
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
class Story1ScanProgressSharedApiTest :
    FunSpec({
        test("testStory1_scanFromFactoryExposesStepsAndTheSlowFlagThenCancelReturnsToCapturing") {
            runWithSharedProgress(UnansweredScanRepository()) { harness ->
                val viewModel = harness.scanViewModel()

                viewModel.scan(listOf(PROGRESS_PHOTO))
                testScheduler.runCurrent()

                val analysing = viewModel.state.value.shouldBeInstanceOf<ScanState.Analysing>()
                analysing.steps.upload shouldBe StepStatus.ACTIVE
                analysing.steps.matches shouldBe StepStatus.WAITING
                analysing.steps.care shouldBe StepStatus.WAITING
                analysing.slow shouldBe false

                viewModel.tryAgain()
                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.Analysing>()
                    .slow shouldBe false

                viewModel.cancel()
                testScheduler.runCurrent()

                viewModel.state.value shouldBe ScanState.Capturing
            }
        }

        test("testStory1_cancelledScanFromFactoryLeavesTheSharedCameraWithItsPhotos") {
            runWithSharedProgress(UnansweredScanRepository()) { harness ->
                val camera = harness.cameraViewModel(PROGRESS_PHOTO)
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { camera.state.collect { } }
                val viewModel = harness.scanViewModel()

                viewModel.scan(camera.state.value.photos)
                testScheduler.runCurrent()
                viewModel.cancel()
                testScheduler.runCurrent()

                viewModel.state.value shouldBe ScanState.Capturing
                camera.state.value.photos
                    .map { it.toList() } shouldBe listOf(PROGRESS_PHOTO.toList())
            }
        }

        test("testStory1_scanFromFactoryRecordsItsOutcomeInTheScanAttemptsOfTheSharedCamera") {
            runWithSharedProgress { harness ->
                val camera = harness.cameraViewModel(PROGRESS_PHOTO)
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { camera.state.collect { } }
                val viewModel = harness.scanViewModel()

                viewModel.state.test(timeout = 30.seconds) {
                    awaitItem() shouldBe ScanState.Capturing
                    viewModel.scan(camera.state.value.photos)
                    var state = awaitItem()
                    while (state is ScanState.Analysing) state = awaitItem()
                    cancelAndIgnoreRemainingEvents()

                    val keptOffline = state is ScanState.Kept
                    testScheduler.runCurrent()
                    camera.state.value.photos
                        .isNotEmpty() shouldBe keptOffline
                }
            }
        }
    })
