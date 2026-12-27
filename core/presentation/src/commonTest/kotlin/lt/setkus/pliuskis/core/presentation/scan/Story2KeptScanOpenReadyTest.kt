package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptsState
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

private const val CARE_PAUSE_MILLIS = 1_000L

class Story2KeptScanOpenReadyTest :
    FunSpec({
        test("testStory2_openingAReadyIdentifiedResultMatchesALiveScanAndDeletesTheKeptScan") {
            runKeptTest { harness ->
                val s1 = harness.keepReady(PHOTOS, 1_000, confidentFixture().asAnswer())
                val live = harness.newViewModel()
                live.scan(PHOTOS)
                harness.settle()
                harness.repository.requests
                    .last()
                    .sent()
                harness.repository.requests
                    .last()
                    .answer(confidentFixture())
                harness.settle()
                harness.elapse(CARE_PAUSE_MILLIS)
                val liveIdentified = live.state.value.shouldBeInstanceOf<ScanState.Identified>()

                val opened = harness.newViewModel()
                opened.openReady(s1.id)
                harness.settle()

                val identified = opened.state.value.shouldBeInstanceOf<ScanState.Identified>()
                identified.candidate shouldBe liveIdentified.candidate
                identified.candidate shouldBe MONSTERA
                identified.band shouldBe ConfidenceBand.VERY_LIKELY
                identified.userPhoto.toList() shouldBe liveIdentified.userPhoto.toList()
                identified.photos.contents() shouldBe PHOTOS.contents()
                harness.store.all().shouldBeEmpty()

                val again = harness.newViewModel()
                again.openReady(s1.id)
                harness.settle()

                again.state.value shouldBe ScanState.Capturing
            }
        }

        test("testStory2_theOldestUnopenedReadyResultOpensFirstThenTheNextThenNone") {
            runKeptTest { harness ->
                harness.keepReady(PHOTOS, 1_000, confidentFixture().asAnswer())
                harness.keepReady(listOf(PHOTO_3), 2_000, noPlantFixture().asAnswer())

                val first = harness.newViewModel()
                first.openOldestReady()
                harness.settle()
                first.state.value.shouldBeInstanceOf<ScanState.Identified>()

                val second = harness.newViewModel()
                second.openOldestReady()
                harness.settle()
                second.state.value
                    .shouldBeInstanceOf<ScanState.NoPlantFound>()
                    .userPhoto
                    .toList() shouldBe
                    PHOTO_3.toList()

                val third = harness.newViewModel()
                third.openOldestReady()
                harness.settle()
                third.state.value shouldBe ScanState.Capturing
                harness.store.all().shouldBeEmpty()
            }
        }

        test("testStory2_aReadyErrorOpensTheErrorScreenWithItsReason") {
            runKeptTest { harness ->
                harness.keepReady(PHOTOS, 1_000, KeptScanOutcome.Failure(KeptScanFailure.PHOTO_TOO_LARGE))

                val viewModel = harness.newViewModel()
                viewModel.openOldestReady()
                harness.settle()

                val error = viewModel.state.value.shouldBeInstanceOf<ScanState.Error>()
                error.reason shouldBe ScanError.PHOTO_TOO_LARGE
                error.photos.contents() shouldBe PHOTOS.contents()
            }
        }

        test("testStory2_openingKeptResultsRecordsNoOutcomeInScanAttempts") {
            runKeptTest { harness ->
                harness.keepReady(PHOTOS, 1_000, confidentFixture().asAnswer())
                harness.keepReady(PHOTOS, 2_000, noPlantFixture().asAnswer())
                harness.keepReady(PHOTOS, 3_000, KeptScanOutcome.Failure(KeptScanFailure.FAILED))

                repeat(3) {
                    harness.newViewModel().openOldestReady()
                    harness.settle()
                }

                harness.scanAttempts.state.value shouldBe ScanAttemptsState()
            }
        }
    })
