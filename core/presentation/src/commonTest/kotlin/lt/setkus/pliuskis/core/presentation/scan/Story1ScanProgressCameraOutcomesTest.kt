package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptOutcome
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

private fun ProgressHarness.finishWith(result: ScanResult) {
    scan(PHOTOS)
    repository.requests.last().sent()
    repository.requests.last().answer(result)
    settle()
    elapse(CARE_PAUSE_MS)
}

private fun ProgressHarness.finishWithFailure(failure: Throwable) {
    scan(PHOTOS)
    repository.requests.last().sent()
    repository.requests.last().fail(failure)
    settle()
}

class Story1ScanProgressCameraOutcomesTest :
    FunSpec({
        test("testStory1_identifiedRecordsOneIdentifiedOutcomeAndClearsTheCamera") {
            runProgressTest { harness ->
                harness.scanAttempts.record(ScanAttemptOutcome.FAILED)
                val camera = harness.openCamera(PHOTO_1, PHOTO_2)
                val before = harness.scanAttempts.state.value

                harness.finishWith(confidentFixture())

                harness.state.shouldBeInstanceOf<ScanState.Identified>()
                harness.scanAttempts.state.value shouldBe
                    ScanAttemptsState(failedInARow = 0, tipsWaiting = false, photoClears = before.photoClears + 1)
                camera.photos.shouldBeEmpty()
            }
        }

        test("testStory1_lowConfidenceRecordsOneIdentifiedOutcome") {
            runProgressTest { harness ->
                harness.scanAttempts.record(ScanAttemptOutcome.FAILED)
                val before = harness.scanAttempts.state.value

                harness.finishWith(lowConfidenceFixture())

                harness.state.shouldBeInstanceOf<ScanState.LowConfidence>()
                harness.scanAttempts.state.value shouldBe
                    ScanAttemptsState(failedInARow = 0, tipsWaiting = false, photoClears = before.photoClears + 1)
            }
        }

        test("testStory1_noPlantFoundRecordsOneNoPlantFoundOutcome") {
            runProgressTest { harness ->
                harness.finishWith(noPlantFixture())

                harness.state.shouldBeInstanceOf<ScanState.NoPlantFound>()
                harness.scanAttempts.state.value shouldBe ScanAttemptsState(failedInARow = 1, photoClears = 1)
            }
        }

        test("testStory1_everyErrorReasonRecordsOneFailedOutcome") {
            val failures =
                mapOf(
                    ScanError.PHOTO_TOO_LARGE to PhotoTooLargeException(),
                    ScanError.UNSUPPORTED_PHOTO to UnsupportedPhotoException(),
                    ScanError.FAILED to IllegalStateException("boom"),
                )
            failures.forEach { (reason, failure) ->
                runProgressTest { harness ->
                    harness.finishWithFailure(failure)

                    harness.state.shouldBeInstanceOf<ScanState.Error>().reason shouldBe reason
                    harness.scanAttempts.state.value shouldBe ScanAttemptsState(failedInARow = 1, photoClears = 1)
                }
            }
        }

        test("testStory1_queuedOfflineRecordsOfflineSoTheCameraKeepsItsPhotosAndTheFailedCountIsUntouched") {
            runProgressTest { harness ->
                val camera = harness.openCamera(PHOTO_1, PHOTO_2)

                harness.finishWithFailure(ScanNetworkException())

                harness.state.shouldBeInstanceOf<ScanState.Kept>()
                camera.photos shouldBe PHOTOS.contents()
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }

        test("testStory1_twoScansEndingInNoPlantFoundShowTheCameraTips") {
            runProgressTest { harness ->
                val camera = harness.openCamera(PHOTO_1, PHOTO_2)

                harness.finishWith(noPlantFixture())

                camera.state.tipsVisible shouldBe false

                harness.finishWith(noPlantFixture())

                camera.state.tipsVisible shouldBe true
            }
        }

        test("testStory1_retryFromFailedErrorThatEndsInNoPlantFoundRecordsOneMoreOutcome") {
            runProgressTest { harness ->
                val camera = harness.openCamera(PHOTO_1, PHOTO_2)
                harness.finishWithFailure(IllegalStateException("boom"))
                harness.state.shouldBeInstanceOf<ScanState.Error>().reason shouldBe ScanError.FAILED
                harness.scanAttempts.state.value shouldBe ScanAttemptsState(failedInARow = 1, photoClears = 1)

                harness.retry()
                harness.repository.requests.size shouldBe 2
                harness.repository.requests
                    .last()
                    .sent()
                harness.repository.requests
                    .last()
                    .answer(noPlantFixture())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.NoPlantFound>()
                harness.scanAttempts.state.value shouldBe
                    ScanAttemptsState(failedInARow = 2, tipsWaiting = true, photoClears = 2)
                camera.state.tipsVisible shouldBe true
            }
        }
    })
