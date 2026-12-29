package lt.setkus.pliuskis.core.presentation.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Content
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Error
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Loading

private val OLD = card("1-a")
private val NEW = card("2-b")

class Story3CareCardCheckAgainTest :
    FunSpec({
        test("testStory3_retryFromAnErrorLoadsAgain") {
            runCareCardTest { harness ->
                val viewModel = harness.open()
                harness.fail(backendFailure())

                viewModel.retry()
                harness.settle()
                harness.states.last() shouldBe Loading
                harness.cards.requests.size shouldBe 2
                harness.answer(NEW)

                harness.states.last() shouldBe Content(NEW, CardFreshness.CURRENT, CHECK_TIME)
            }
        }

        listOf(noConnection(), backendFailure()).forEachIndexed { index, failure ->
            test("testStory3_retryFromAnUncheckedCopyKeepsTheCardOnTheScreen$index") {
                runCareCardTest(copy = OLD) { harness ->
                    val viewModel = harness.open()
                    harness.fail(failure)
                    harness.states.clear()

                    viewModel.retry()
                    harness.settle()
                    harness.states shouldBe listOf(Content(OLD, CardFreshness.CHECKING, COPY_TIME))
                    harness.cards.requests.size shouldBe 2
                    harness.answer(NEW)

                    harness.states.last() shouldBe Content(NEW, CardFreshness.CURRENT, CHECK_TIME)
                }
            }
        }

        test("testStory3_retryDoesNothingWhileLoadingCheckingOrCurrent") {
            listOf(null, OLD).forEach { copy ->
                runCareCardTest(copy = copy) { harness ->
                    val viewModel = harness.open()
                    viewModel.retry()
                    harness.settle()
                    harness.cards.requests.size shouldBe 1
                    harness.answer(NEW)

                    viewModel.retry()
                    harness.settle()
                    harness.cards.requests.size shouldBe 1
                }
            }
        }

        test("testStory3_theConnectionComingBackChecksAnOfflineCopy") {
            runCareCardTest(copy = OLD, online = false) { harness ->
                harness.open()

                harness.setOnline(true)
                harness.cards.requests.size shouldBe 1
                harness.answer(NEW)

                harness.states.last() shouldBe Content(NEW, CardFreshness.CURRENT, CHECK_TIME)
            }
        }

        test("testStory3_theConnectionComingBackChecksAfterEveryKindOfFailure") {
            listOf(
                null to noConnection(),
                null to backendFailure(),
                OLD to backendFailure(),
            ).forEach { (copy, failure) ->
                runCareCardTest(copy = copy) { harness ->
                    harness.open()
                    harness.fail(failure)

                    harness.setOnline(false)
                    harness.cards.requests.size shouldBe 1
                    harness.setOnline(true)

                    harness.cards.requests.size shouldBe 2
                }
            }
        }

        test("testStory3_aCurrentCardIsNotCheckedWhenTheConnectionChanges") {
            runCareCardTest { harness ->
                harness.open()
                harness.answer(NEW)

                harness.setOnline(false)
                harness.setOnline(true)

                harness.cards.requests.size shouldBe 1
                harness.states.last() shouldBe Content(NEW, CardFreshness.CURRENT, CHECK_TIME)
            }
        }

        test("testStory3_quickConnectionChangesAndRetriesNeverRunTwoRequestsAtOnce") {
            runCareCardTest(online = false) { harness ->
                val viewModel = harness.open()
                repeat(3) {
                    harness.setOnline(true)
                    viewModel.retry()
                    harness.setOnline(false)
                }
                harness.setOnline(true)

                harness.cards.requests.size shouldBe 1
                harness.cards.mostAtOnce shouldBe 1
                harness.states.last() shouldBe Loading
            }
        }

        test("testStory3_aRequestThatFailsAfterTheConnectionCameBackIsRepeatedOnce") {
            runCareCardTest { harness ->
                harness.open()
                harness.setOnline(false)
                harness.setOnline(true)
                harness.fail(noConnection())

                harness.cards.requests.size shouldBe 2
                harness.states.last() shouldBe Loading
                harness.fail(noConnection())

                harness.cards.requests.size shouldBe 2
                harness.cards.mostAtOnce shouldBe 1
                harness.states.last() shouldBe Error(CareCardError.OFFLINE)
            }
        }

        test("testStory3_closingTheScreenCancelsTheRequest") {
            runCareCardTest { harness ->
                harness.open()
                harness.cards.running shouldBe 1

                harness.clear()
                harness.settle()

                harness.cards.running shouldBe 0
            }
        }
    })
