package lt.setkus.pliuskis.core.presentation.camera

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

internal val PHOTO_A = byteArrayOf(0x0A, 0x01)
internal val PHOTO_B = byteArrayOf(0x0B, 0x02, 0x02)
internal val PHOTO_C = byteArrayOf(0x0C, 0x03, 0x03, 0x03)
internal val PHOTO_D = byteArrayOf(0x0D, 0x04, 0x04, 0x04, 0x04)
internal val PHOTO_S = byteArrayOf(0x53, 0x05)

internal fun contentsOf(vararg photos: ByteArray): List<List<Byte>> = photos.map { it.toList() }

internal fun List<ByteArray>.contents(): List<List<Byte>> = map { it.toList() }

internal class RecordingIdentifyHandoff {
    val handedOver = mutableListOf<List<List<Byte>>>()

    val onIdentify: (List<ByteArray>) -> Unit = { photos -> handedOver += photos.contents() }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class OpenCamera(
    private val viewModel: CameraViewModel,
    private val store: ViewModelStore,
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

    val photos: List<List<Byte>>
        get() = state.photos.contents()

    fun selectGuide(mode: GuideMode) = act { viewModel.selectGuide(mode) }

    fun addPhoto(photo: ByteArray) = act { viewModel.addPhoto(photo) }

    fun removePhoto(position: Int) = act { viewModel.removePhoto(position) }

    fun toggleFlash() = act { viewModel.toggleFlash() }

    fun identify(handoff: RecordingIdentifyHandoff) = act { viewModel.identify(handoff.onIdentify) }

    fun dismissTips() = act { viewModel.dismissTips() }

    fun close() {
        store.clear()
        scope.testScheduler.advanceUntilIdle()
    }

    private fun act(action: () -> Unit) {
        action()
        scope.testScheduler.advanceUntilIdle()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class CameraTestHarness(
    val scanAttempts: ScanAttempts,
    private val scope: TestScope,
) {
    private val stores = mutableListOf<ViewModelStore>()

    fun open(startingPhoto: ByteArray? = null): OpenCamera {
        val store = ViewModelStore()
        stores += store
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(CameraViewModel::class) {
                        CameraViewModel(scanAttempts = scanAttempts, startingPhoto = startingPhoto)
                    }
                },
            )[CameraViewModel::class]
        return OpenCamera(viewModel, store, scope)
    }

    fun record(outcome: ScanAttemptOutcome) {
        scanAttempts.record(outcome)
        scope.testScheduler.advanceUntilIdle()
    }

    fun clear() = stores.forEach { it.clear() }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runCameraTest(
    scanAttempts: ScanAttempts = ScanAttempts(),
    block: suspend TestScope.(CameraTestHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness = CameraTestHarness(scanAttempts, this)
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
