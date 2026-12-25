package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story1ScanProgressTryAgainTest :
    FunSpec({
        test("testStory1_tryAgainWhileSlowSendsTheSamePhotosAgainAndCancelsTheFirstRequest") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.elapse(SLOW_AFTER_MS)
                harness.state.analysing().slow shouldBe true

                harness.tryAgain()

                harness.repository.requests.size shouldBe 2
                harness.repository.requests[0]
                    .photos
                    .contents() shouldBe PHOTOS.contents()
                harness.repository.requests[1]
                    .photos
                    .contents() shouldBe PHOTOS.contents()
                harness.repository.requests[0].cancelled shouldBe true
                harness.repository.requests[1].cancelled shouldBe false
                harness.state.analysing().slow shouldBe false
                harness.state.steps() shouldBe UPLOADING
            }
        }

        test("testStory1_tryAgainRestartsTheTenSecondsSoItIsSlowAgainOnlyAt10000Milliseconds") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.elapse(SLOW_AFTER_MS)
                harness.tryAgain()

                harness.elapse(SLOW_AFTER_MS - 1)

                harness.state.analysing().slow shouldBe false

                harness.elapse(1)

                harness.state.analysing().slow shouldBe true
            }
        }

        test("testStory1_onlyTheAnswerToTheLastRequestChangesTheState") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.elapse(SLOW_AFTER_MS)
                harness.tryAgain()

                harness.repository.requests[0].answer(noPlantFixture())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.Analysing>()

                harness.repository.requests[1].answer(noPlantFixture())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.NoPlantFound>()
            }
        }

        test("testStory1_tryAgainTwiceLeavesThreeRequestsAndOnlyTheLastAnswerCounts") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.elapse(SLOW_AFTER_MS)
                harness.tryAgain()
                harness.elapse(SLOW_AFTER_MS)
                harness.tryAgain()

                harness.repository.requests.size shouldBe 3
                harness.repository.requests[0].cancelled shouldBe true
                harness.repository.requests[1].cancelled shouldBe true

                harness.repository.requests[0].answer(noPlantFixture())
                harness.repository.requests[1].answer(noPlantFixture())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.Analysing>()

                harness.repository.requests[2].answer(noPlantFixture())
                harness.settle()

                harness.state.shouldBeInstanceOf<ScanState.NoPlantFound>()
            }
        }

        test("testStory1_tryAgainWhenNotSlowChangesNothing") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.elapse(SLOW_AFTER_MS - 1)
                val before = harness.state

                harness.tryAgain()

                harness.repository.requests.size shouldBe 1
                harness.repository.requests
                    .single()
                    .cancelled shouldBe false
                harness.state shouldBe before
                harness.state.analysing().slow shouldBe false
            }
        }
    })
