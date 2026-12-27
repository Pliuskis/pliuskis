@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.CameraTestHarness
import lt.setkus.pliuskis.core.presentation.camera.OpenCamera
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase

internal class ProgressRequest(
    val photos: List<ByteArray>,
    private val photosSent: () -> Unit,
) {
    private val answer = CompletableDeferred<ScanResult>()

    var cancelled = false
        private set

    fun sent() = photosSent()

    fun answer(result: ScanResult) {
        answer.complete(result)
    }

    fun fail(failure: Throwable) {
        answer.completeExceptionally(failure)
    }

    suspend fun await(): ScanResult =
        try {
            answer.await()
        } catch (cancellation: CancellationException) {
            cancelled = true
            throw cancellation
        }
}

internal class ProgressScanRepository : ScanRepository {
    val requests = mutableListOf<ProgressRequest>()

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        val request = ProgressRequest(photos, onPhotosSent)
        requests += request
        return request.await()
    }
}

internal fun ScanState.analysing(): ScanState.Analysing = shouldBeInstanceOf<ScanState.Analysing>()

internal fun ScanState.steps(): List<StepStatus> = analysing().steps.let { listOf(it.upload, it.matches, it.care) }

internal val UPLOADING = listOf(StepStatus.ACTIVE, StepStatus.WAITING, StepStatus.WAITING)

internal val WAITING_FOR_ANSWER = listOf(StepStatus.DONE, StepStatus.ACTIVE, StepStatus.WAITING)

internal val CHECKING_CARE = listOf(StepStatus.DONE, StepStatus.DONE, StepStatus.ACTIVE)

internal const val SLOW_AFTER_MS = 10_000L

internal const val CARE_PAUSE_MS = 1_000L

@OptIn(ExperimentalCoroutinesApi::class)
internal class ProgressHarness(
    val repository: ProgressScanRepository,
    val scanAttempts: ScanAttempts,
    private val scope: TestScope,
) {
    private val store = ViewModelStore()

    private val cameras = CameraTestHarness(scanAttempts, scope)

    val states = mutableListOf<ScanState>()

    val viewModel: ScanViewModel =
        ViewModelProvider.create(
            store,
            viewModelFactory {
                addInitializer(ScanViewModel::class) {
                    ScanViewModel(
                        identifyPlant = IdentifyPlantUseCase(repository),
                        scanAttempts = scanAttempts,
                        keptScans = InMemoryKeptScanStore(),
                        connectivity = SwitchableConnectivity(online = true),
                        clock = ScanClock { KEPT_AT_MILLIS },
                        sendWrongPlantReport = SendWrongPlantReportUseCase(NoopReportSender),
                    )
                }
            },
        )[ScanViewModel::class]

    init {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) {
            viewModel.state.collect { states += it }
        }
        scope.testScheduler.runCurrent()
    }

    val state: ScanState
        get() = viewModel.state.value

    fun scan(photos: List<ByteArray>) {
        viewModel.scan(photos)
        settle()
    }

    fun tryAgain() {
        viewModel.tryAgain()
        settle()
    }

    fun cancel() {
        viewModel.cancel()
        settle()
    }

    fun retry() {
        viewModel.retry()
        settle()
    }

    fun settle() = scope.testScheduler.runCurrent()

    fun elapse(milliseconds: Long) {
        scope.testScheduler.advanceTimeBy(milliseconds)
        scope.testScheduler.runCurrent()
    }

    fun openCamera(vararg photos: ByteArray): OpenCamera {
        val camera = cameras.open()
        photos.forEach(camera::addPhoto)
        return camera
    }

    fun clear() {
        cameras.clear()
        store.clear()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runProgressTest(
    scanAttempts: ScanAttempts = ScanAttempts(),
    block: suspend TestScope.(ProgressHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness = ProgressHarness(ProgressScanRepository(), scanAttempts, this)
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
