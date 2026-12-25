package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story1ScanProgressStepsTest :
    FunSpec({
        test("testStory1_stepsFollowUploadAnswerAndCarePauseUntilTheResultOpensAfterOneSecond") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)

                harness.state.steps() shouldBe UPLOADING
                harness.state
                    .analysing()
                    .photos
                    .contents() shouldBe PHOTOS.contents()

                harness.repository.requests
                    .single()
                    .sent()
                harness.settle()

                harness.state.steps() shouldBe WAITING_FOR_ANSWER
                harness.state
                    .analysing()
                    .photos
                    .contents() shouldBe PHOTOS.contents()

                harness.repository.requests
                    .single()
                    .answer(identified(MONSTERA.copy(score = 0.90)))
                harness.settle()

                harness.state.steps() shouldBe CHECKING_CARE
                harness.state
                    .analysing()
                    .photos
                    .contents() shouldBe PHOTOS.contents()

                harness.elapse(CARE_PAUSE_MS - 1)

                harness.state.steps() shouldBe CHECKING_CARE
                harness.state
                    .analysing()
                    .photos
                    .contents() shouldBe PHOTOS.contents()

                harness.elapse(1)

                val identified = harness.state.shouldBeInstanceOf<ScanState.Identified>()
                identified.candidate.speciesId shouldBe MONSTERA.speciesId
                identified.candidate.score shouldBe 0.90
                identified.photos.contents() shouldBe PHOTOS.contents()
            }
        }

        test("testStory1_noPlantAnswerOpensNoPlantFoundAtOnceWithoutCheckingCare") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.repository.requests
                    .single()
                    .sent()
                harness.repository.requests
                    .single()
                    .answer(noPlantFixture())
                harness.settle()

                harness.state
                    .shouldBeInstanceOf<ScanState.NoPlantFound>()
                    .photos
                    .contents() shouldBe PHOTOS.contents()
                harness.states.filterIsInstance<ScanState.Analysing>().none {
                    it.steps.care == StepStatus.ACTIVE
                } shouldBe
                    true
            }
        }

        test("testStory1_photoTooLargeAnswerOpensTheErrorAtOnceWithoutCheckingCare") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.repository.requests
                    .single()
                    .sent()
                harness.repository.requests
                    .single()
                    .fail(PhotoTooLargeException())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.Error>().reason shouldBe ScanError.PHOTO_TOO_LARGE
                harness.states.filterIsInstance<ScanState.Analysing>().none {
                    it.steps.care == StepStatus.ACTIVE
                } shouldBe
                    true
            }
        }

        test("testStory1_lowConfidenceAnswerChecksCareForOneSecondThenShowsLowConfidence") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.repository.requests
                    .single()
                    .sent()
                harness.repository.requests.single().answer(
                    identified(
                        MONSTERA.copy(score = 0.55),
                        MINI_MONSTERA.copy(score = 0.30),
                        SPLIT_LEAF.copy(score = 0.10),
                    ),
                )
                harness.settle()

                harness.state.steps() shouldBe CHECKING_CARE

                harness.elapse(CARE_PAUSE_MS - 1)

                harness.state.steps() shouldBe CHECKING_CARE

                harness.elapse(1)

                harness.state
                    .shouldBeInstanceOf<ScanState.LowConfidence>()
                    .photos
                    .contents() shouldBe PHOTOS.contents()
            }
        }
    })
