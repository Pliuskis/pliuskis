@file:Suppress("MatchingDeclarationName")

package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender

internal val PHOTO_1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1)
internal val PHOTO_2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2)
internal val PHOTO_3 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 3)
internal val PHOTO_4 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 4)

internal val MONSTERA =
    ScanCandidate(
        speciesId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        commonName = "Monstera",
        otherCommonNames = listOf("Swiss cheese plant"),
        score = 0.92,
        gardenPlant = false,
        referencePhotos = listOf("https://example.invalid/m1.jpg"),
    )

internal val MINI_MONSTERA =
    ScanCandidate(
        speciesId = "rhaphidophora-tetrasperma",
        latinName = "Rhaphidophora tetrasperma",
        commonName = "Mini monstera",
        otherCommonNames = emptyList(),
        score = 0.04,
        gardenPlant = false,
        referencePhotos = listOf("https://example.invalid/r1.jpg"),
    )

internal val SPLIT_LEAF =
    ScanCandidate(
        speciesId = "thaumatophyllum-bipinnatifidum",
        latinName = "Thaumatophyllum bipinnatifidum",
        commonName = "Split-leaf philodendron",
        otherCommonNames = emptyList(),
        score = 0.02,
        gardenPlant = false,
        referencePhotos = emptyList(),
    )

internal val HYDRANGEA =
    ScanCandidate(
        speciesId = "hydrangea-macrophylla",
        latinName = "Hydrangea macrophylla",
        commonName = "Hydrangea",
        otherCommonNames = emptyList(),
        score = 0.88,
        gardenPlant = true,
        referencePhotos = listOf("https://example.invalid/h1.jpg"),
    )

internal fun identified(vararg candidates: ScanCandidate): ScanResult =
    ScanResult.Identified(
        scanId = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates = candidates.toList(),
    )

internal fun confidentFixture(): ScanResult = identified(MONSTERA, MINI_MONSTERA, SPLIT_LEAF)

internal fun lowConfidenceFixture(): ScanResult =
    identified(
        MONSTERA.copy(score = 0.55),
        MINI_MONSTERA.copy(score = 0.30),
        SPLIT_LEAF.copy(score = 0.10),
    )

internal fun gardenFixture(): ScanResult = identified(HYDRANGEA)

internal fun noPlantFixture(): ScanResult =
    ScanResult.NoPlant(scanId = "1c1c1c1c-2222-4333-8444-555566667777", provider = IdentificationProvider.PLANT_ID)

internal class FakeScanRepository(
    var onIdentify: suspend (photosSent: () -> Unit) -> ScanResult = { photosSent ->
        photosSent()
        confidentFixture()
    },
) : ScanRepository {
    val requests = mutableListOf<List<ByteArray>>()

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        requests += photos
        return onIdentify(onPhotosSent)
    }
}

internal class ScanHarness(
    val repository: FakeScanRepository,
) {
    val keptScans = InMemoryKeptScanStore()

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
                        connectivity = SwitchableConnectivity(online = true),
                        clock = ScanClock { KEPT_AT_MILLIS },
                        sendWrongPlantReport = SendWrongPlantReportUseCase(NoopReportSender),
                    )
                }
            },
        )["scanHarness$created", ScanViewModel::class]
    }

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runScanTest(
    repository: FakeScanRepository = FakeScanRepository(),
    block: suspend TestScope.(ScanHarness) -> Unit,
) {
    val dispatcher = StandardTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) {
            val harness = ScanHarness(repository)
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

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.scannedViewModel(
    harness: ScanHarness,
    result: ScanResult,
    photos: List<ByteArray> = listOf(PHOTO_1, PHOTO_2),
): ScanViewModel {
    harness.repository.onIdentify = { photosSent ->
        photosSent()
        result
    }
    val viewModel = harness.viewModel()
    viewModel.scan(photos)
    testScheduler.advanceUntilIdle()
    return viewModel
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.failedViewModel(
    harness: ScanHarness,
    failure: Throwable,
    photos: List<ByteArray> = listOf(PHOTO_1, PHOTO_2),
): ScanViewModel {
    harness.repository.onIdentify = { throw failure }
    val viewModel = harness.viewModel()
    viewModel.scan(photos)
    testScheduler.advanceUntilIdle()
    return viewModel
}

internal fun List<ByteArray>.contents(): List<List<Byte>> = map(ByteArray::toList)

internal object NoopReportSender : WrongPlantReportSender {
    override suspend fun send(report: WrongPlantReport) = Unit
}
