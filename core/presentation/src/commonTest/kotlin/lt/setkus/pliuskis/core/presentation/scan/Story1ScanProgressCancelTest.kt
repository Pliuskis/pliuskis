package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story1ScanProgressCancelTest :
    FunSpec({
        test("testStory1_cancelWhileUploadingReturnsToCapturingAndRecordsNothing") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.state.steps() shouldBe UPLOADING

                harness.cancel()

                harness.state shouldBe ScanState.Capturing
                harness.repository.requests
                    .single()
                    .cancelled shouldBe true
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()

                harness.repository.requests
                    .single()
                    .answer(noPlantFixture())
                harness.elapse(SLOW_AFTER_MS)

                harness.state shouldBe ScanState.Capturing
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }

        test("testStory1_cancelWhileSlowAndFindingMatchesReturnsToCapturingAndRecordsNothing") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.repository.requests
                    .single()
                    .sent()
                harness.elapse(SLOW_AFTER_MS)
                harness.state.steps() shouldBe WAITING_FOR_ANSWER
                harness.state.analysing().slow shouldBe true

                harness.cancel()

                harness.state shouldBe ScanState.Capturing
                harness.repository.requests
                    .single()
                    .cancelled shouldBe true
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()

                harness.repository.requests
                    .single()
                    .answer(noPlantFixture())
                harness.elapse(CARE_PAUSE_MS)

                harness.state shouldBe ScanState.Capturing
                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }

        test("testStory1_scanAfterCancelStartsANewScanWithANewRequest") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.cancel()

                harness.scan(PHOTOS)

                harness.repository.requests.size shouldBe 2
                harness.repository.requests[1]
                    .photos
                    .contents() shouldBe PHOTOS.contents()
                harness.repository.requests[1].cancelled shouldBe false
                harness.state.steps() shouldBe UPLOADING
            }
        }
    })
