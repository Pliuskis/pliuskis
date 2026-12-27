package lt.setkus.pliuskis.shared

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.CameraUiState
import lt.setkus.pliuskis.core.presentation.camera.CameraViewModel
import lt.setkus.pliuskis.core.presentation.camera.GuideMode
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptOutcome
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.stopKoin
import platform.Foundation.NSData
import platform.Foundation.create

private val cameraSettings =
    MqttSettings(
        clientId = "story1camera",
        host = "localhost",
        port = 1883,
        tlsMode = TlsMode.NONE,
    )

private class CameraNoBrokerTransport : MqttTransport {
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

@OptIn(ExperimentalForeignApi::class)
private fun swiftStyleData(bytes: ByteArray): NSData =
    bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }

@OptIn(ExperimentalCoroutinesApi::class)
private class SharedCamera(
    private val viewModel: CameraViewModel,
    private val scope: TestScope,
) {
    init {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) {
            viewModel.state.collect { }
        }
        scope.testScheduler.advanceUntilIdle()
    }

    val state: CameraUiState
        get() {
            scope.testScheduler.advanceUntilIdle()
            return viewModel.state.value
        }

    fun addPhoto(photo: ByteArray) {
        viewModel.addPhoto(photo)
        scope.testScheduler.advanceUntilIdle()
    }
}

private class SharedCameraHarness(
    private val scope: TestScope,
) {
    private val store = ViewModelStore()
    private var created = 0

    fun keep(create: () -> CameraViewModel): SharedCamera {
        created += 1
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory { addInitializer(CameraViewModel::class) { create() } },
            )["sharedCamera$created", CameraViewModel::class]
        return SharedCamera(viewModel, scope)
    }

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun runWithSharedCamera(block: suspend TestScope.(SharedCameraHarness) -> Unit) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        initShared(cameraSettings, CameraNoBrokerTransport())
        runTest(dispatcher) {
            val harness = SharedCameraHarness(this)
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
class Story1CameraSharedApiTest :
    FunSpec({

        test("testStory1_cameraViewModelFromFactoryStartsWithWholePlantGuideAndNoPhotos") {
            runWithSharedCamera { harness ->
                val camera = harness.keep { createCameraViewModel() }

                camera.state.guide shouldBe GuideMode.WHOLE_PLANT
                camera.state.photos.shouldBeEmpty()
            }
        }

        test("testStory1_cameraViewModelFromFactoryWithStartingPhotoHoldsThoseBytes") {
            runWithSharedCamera { harness ->
                val startingPhoto = byteArrayOf(0x01, 0x02, 0x03)

                val camera = harness.keep { createCameraViewModel(startingPhoto = startingPhoto) }

                camera.state.photos.map { it.toList() } shouldContainExactly listOf(listOf<Byte>(0x01, 0x02, 0x03))
            }
        }

        test("testStory1_swiftDataPhotoAndTwoFailedOutcomesThroughSharedShowTips") {
            runWithSharedCamera { harness ->
                val camera = harness.keep { createCameraViewModel() }
                val photo = byteArrayOf(0x11, 0x22, 0x33, 0x44)

                camera.addPhoto(toByteArray(data = swiftStyleData(photo)))

                camera.state.photos.map { it.toList() } shouldContainExactly listOf(photo.toList())

                scanAttempts().record(ScanAttemptOutcome.NO_PLANT_FOUND)
                scanAttempts().record(ScanAttemptOutcome.FAILED)

                camera.state.tipsVisible shouldBe true
            }
        }
    })
