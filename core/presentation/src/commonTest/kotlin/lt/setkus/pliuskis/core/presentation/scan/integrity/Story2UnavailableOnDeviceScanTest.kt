package lt.setkus.pliuskis.core.presentation.scan.integrity

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState
import lt.setkus.pliuskis.core.presentation.scan.KeptVariant
import lt.setkus.pliuskis.core.presentation.scan.MONSTERA
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_1
import lt.setkus.pliuskis.core.presentation.scan.PHOTO_2
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.contents
import lt.setkus.pliuskis.core.presentation.scan.failedViewModel
import lt.setkus.pliuskis.core.presentation.scan.identified
import lt.setkus.pliuskis.core.presentation.scan.runKeptTest
import lt.setkus.pliuskis.core.presentation.scan.runScanTest
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

@OptIn(ExperimentalCoroutinesApi::class)
class Story2UnavailableOnDeviceScanTest :
    FunSpec({
        test("testStory2_aNotGenuineAnswerEndsInTheUnavailableOnDeviceErrorWithThePhotosAndNothingKept") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()

                viewModel.scan(PHOTOS)
                harness.settle()
                harness.repository.requests
                    .last()
                    .fail(AppNotGenuineException())
                harness.settle()

                val error = viewModel.state.value.shouldBeInstanceOf<ScanState.Error>()
                error.reason shouldBe ScanError.UNAVAILABLE_ON_DEVICE
                error.photos.contents() shouldBe PHOTOS.contents()
                harness.store.all().shouldBeEmpty()
                harness.scanAttempts.state.value shouldBe ScanAttemptsState(failedInARow = 1, photoClears = 1)
            }
        }

        test("testStory2_retryFromTheUnavailableOnDeviceErrorSendsTheSamePhotosAgainThroughAnalysingToIdentified") {
            runScanTest { harness ->
                val viewModel = failedViewModel(harness, AppNotGenuineException(), PHOTOS)
                viewModel.state.value
                    .shouldBeInstanceOf<ScanState.Error>()
                    .reason shouldBe
                    ScanError.UNAVAILABLE_ON_DEVICE
                val answer = CompletableDeferred<ScanResult>()
                harness.repository.onIdentify = { photosSent ->
                    photosSent()
                    answer.await()
                }

                viewModel.state.test {
                    awaitItem().shouldBeInstanceOf<ScanState.Error>()
                    viewModel.retry()
                    awaitItem().shouldBeInstanceOf<ScanState.Analysing>()
                    testScheduler.runCurrent()
                    answer.complete(identified(MONSTERA.copy(score = 0.9)))
                    testScheduler.advanceUntilIdle()
                    cancelAndIgnoreRemainingEvents()
                }

                harness.repository.requests.size shouldBe 2
                harness.repository.requests[1].contents() shouldBe PHOTOS.contents()
                viewModel.state.value.shouldBeInstanceOf<ScanState.Identified>()
            }
        }

        test("testStory2_retryStillDoesNothingFromThePhotoTooLargeAndUnsupportedPhotoErrors") {
            runScanTest { harness ->
                val tooLarge = failedViewModel(harness, PhotoTooLargeException(), PHOTOS)
                val unsupported = failedViewModel(harness, UnsupportedPhotoException(), PHOTOS)
                val before = harness.repository.requests.size

                tooLarge.retry()
                unsupported.retry()
                testScheduler.advanceUntilIdle()

                harness.repository.requests.size shouldBe before
                tooLarge.state.value
                    .shouldBeInstanceOf<ScanState.Error>()
                    .reason shouldBe ScanError.PHOTO_TOO_LARGE
                unsupported.state.value
                    .shouldBeInstanceOf<ScanState.Error>()
                    .reason shouldBe
                    ScanError.UNSUPPORTED_PHOTO
            }
        }

        test("testStory2_aNetworkFailureDuringTheCheckKeepsTheScanOfflineNeverTheUnavailableOnDeviceError") {
            runKeptTest { harness ->
                val viewModel = harness.newViewModel()

                viewModel.scan(listOf(PHOTO_1))
                harness.settle()
                harness.repository.requests
                    .last()
                    .fail(ScanNetworkException())
                harness.settle()

                val kept = viewModel.state.value.shouldBeInstanceOf<ScanState.Kept>()
                kept.variant shouldBe KeptVariant.OFFLINE
                kept.photoCount shouldBe 1
                kept.firstPhoto.toList() shouldBe PHOTO_1.toList()
                harness.store.all().size shouldBe 1
            }
        }
    })
