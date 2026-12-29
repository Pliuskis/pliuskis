package lt.setkus.pliuskis.core.presentation.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private val PHOTOS = listOf(PHOTO_1, PHOTO_2)

class Story1ScanProgressSlowTest :
    FunSpec({
        test("testStory1_scanIsNotSlowAt9999MillisecondsAndSlowAt10000KeepingStepsAndPhotos") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)

                harness.elapse(SLOW_AFTER_MS - 1)

                harness.state.analysing().slow shouldBe false

                harness.elapse(1)

                val slow = harness.state.analysing()
                slow.slow shouldBe true
                harness.state.steps() shouldBe UPLOADING
                slow.photos.contents() shouldBe PHOTOS.contents()
            }
        }

        test("testStory1_slowScanKeepsTheStepsOfTheMomentItBecameSlow") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)
                harness.repository.requests
                    .single()
                    .sent()
                harness.settle()

                harness.elapse(SLOW_AFTER_MS)

                harness.state.analysing().slow shouldBe true
                harness.state.steps() shouldBe WAITING_FOR_ANSWER
            }
        }

        test("testStory1_noPlantAnswerAt15000MillisecondsOnASlowScanOpensNoPlantFound") {
            runProgressTest { harness ->
                harness.scan(PHOTOS)

                harness.elapse(SLOW_AFTER_MS)
                harness.state.analysing().slow shouldBe true

                harness.elapse(5_000)
                harness.repository.requests
                    .single()
                    .answer(noPlantFixture())
                harness.settle()

                harness.state
                    .shouldBeInstanceOf<ScanState.NoPlantFound>()
                    .photos
                    .contents() shouldBe PHOTOS.contents()
            }
        }
    })
