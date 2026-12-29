package lt.setkus.pliuskis.core.presentation.scan.integrity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.contents
import lt.setkus.pliuskis.core.presentation.scan.runKeptTest
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome

private val PHOTOS = listOf(PHOTO_1)

class Story2UnavailableOnDeviceKeptScanTest :
    FunSpec({
        test("testStory2_openingAReadyUnavailableOnDeviceScanShowsTheErrorDeletesItAndRecordsNoOutcome") {
            runKeptTest { harness ->
                val kept =
                    harness.keepReady(
                        PHOTOS,
                        1_000,
                        KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE),
                    )
                val viewModel = harness.newViewModel()

                viewModel.openReady(kept.id)
                harness.settle()

                val error = viewModel.state.value.shouldBeInstanceOf<ScanState.Error>()
                error.reason shouldBe ScanError.UNAVAILABLE_ON_DEVICE
                error.photos.contents() shouldBe PHOTOS.contents()
                harness.store.all().shouldBeEmpty()
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }

        test("testStory2_theOldestReadyUnavailableOnDeviceScanOpensTheSameError") {
            runKeptTest { harness ->
                harness.keepReady(
                    listOf(PHOTO_1, PHOTO_2),
                    1_000,
                    KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE),
                )
                val viewModel = harness.newViewModel()

                viewModel.openOldestReady()
                harness.settle()

                val error = viewModel.state.value.shouldBeInstanceOf<ScanState.Error>()
                error.reason shouldBe ScanError.UNAVAILABLE_ON_DEVICE
                error.photos.contents() shouldBe listOf(PHOTO_1, PHOTO_2).contents()
            }
        }
    })
