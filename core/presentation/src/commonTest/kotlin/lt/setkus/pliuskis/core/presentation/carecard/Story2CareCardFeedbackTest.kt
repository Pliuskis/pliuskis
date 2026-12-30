package lt.setkus.pliuskis.core.presentation.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareReasonCode.DOESNT_FIT_MY_HOME
import lt.setkus.pliuskis.core.carecard.CareReasonCode.SEEMS_WRONG
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.carecard.CareSection.EASE
import lt.setkus.pliuskis.core.carecard.CareSection.PLACEMENT
import lt.setkus.pliuskis.core.carecard.CareSection.WATER
import lt.setkus.pliuskis.core.carecard.CareSection.WHAT_IT_IS
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep.ASKING
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep.REASON
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep.THANKED

private val SEVEN = card("7")
private val EIGHT = card("8")

private val ALL_ASKING = mapOf(WHAT_IT_IS to ASKING, WATER to ASKING, PLACEMENT to ASKING, EASE to ASKING)

private fun asking(except: Map<CareSection, CareFeedbackStep>): Map<CareSection, CareFeedbackStep> = ALL_ASKING + except

private data class Shape(
    val section: CareSection,
    val helped: Boolean,
    val reasonCode: CareReasonCode?,
    val reason: String?,
)

private fun CareCardAnswer.shape() = Shape(section, helped, reasonCode, reason)

private fun answerFor(
    section: CareSection,
    version: String,
) = CareCardAnswer("marked-$section", TARGET.speciesId, version, section, true, null, 1L, null)

class Story2CareCardFeedbackTest :
    FunSpec({
        test("testStory2_contentAsksEachOfTheFourAdviceSections") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.state.value.shouldBeInstanceOf<CareCardState.Content>()
                viewModel.feedback.value shouldBe ALL_ASKING
                harness.answers.pending() shouldBe emptyList()
            }
        }

        test("testStory2_loadingAndErrorHoldNoSection") {
            runCareCardTest { harness ->
                val viewModel = harness.open()
                viewModel.state.value shouldBe CareCardState.Loading
                viewModel.feedback.value shouldBe emptyMap()

                harness.fail(noConnection())

                viewModel.state.value.shouldBeInstanceOf<CareCardState.Error>()
                viewModel.feedback.value shouldBe emptyMap()
            }
        }

        test("testStory2_yesThanksTheSectionAndRecordsOneAnswer") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerYes(WATER)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                val kept = harness.answers.pending()
                kept.map { it.shape() } shouldBe listOf(Shape(WATER, true, null, null))
                kept.single().speciesId shouldBe TARGET.speciesId
                kept.single().cardVersion shouldBe "7"
            }
        }

        test("testStory2_aSecondYesRecordsNothingMore") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerYes(WATER)
                viewModel.answerYes(WATER)
                harness.settle()
                viewModel.answerYes(WATER)
                harness.settle()

                harness.answers.pending().size shouldBe 1
                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
            }
        }

        test("testStory2_noOpensTheReasonStepAndRecordsNothingYet") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to REASON))
                harness.answers.pending() shouldBe emptyList()
            }
        }

        test("testStory2_sendRecordsTheReasonCodeAndTextAndThanks") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, DOESNT_FIT_MY_HOME, "My flat is cold in winter")
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe
                    listOf(Shape(WATER, false, DOESNT_FIT_MY_HOME, "My flat is cold in winter"))
            }
        }

        test("testStory2_skipRecordsNoReasonAndThanks") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.skipReason(WATER)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, false, null, null))
            }
        }

        test("testStory2_sendWithOnlyAChipRecordsTheCodeAndNoText") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, SEEMS_WRONG, "")
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, false, SEEMS_WRONG, null))
            }
        }

        test("testStory2_sendWithOnlyTextRecordsTheTextAndNoCode") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, null, "Too wordy")
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, false, null, "Too wordy"))
            }
        }

        test("testStory2_sendWithBlankTextAndNoChipRecordsTheNoWithoutReason") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, null, "   ")
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, false, null, null))
            }
        }

        test("testStory2_aDoubleTapOnSendRecordsOneAnswer") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, DOESNT_FIT_MY_HOME, "My flat is cold in winter")
                viewModel.sendReason(WATER, DOESNT_FIT_MY_HOME, "My flat is cold in winter")
                harness.settle()

                harness.answers.pending().size shouldBe 1
            }
        }

        test("testStory2_aThankedSectionIgnoresEveryAction") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerYes(WATER)
                harness.settle()

                viewModel.answerYes(WATER)
                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, SEEMS_WRONG, "Too late")
                viewModel.skipReason(WATER)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, true, null, null))
            }
        }

        test("testStory2_anActionOnOneSectionLeavesTheOthersAsTheyWere") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerNo(PLACEMENT)
                harness.settle()

                viewModel.answerYes(WATER)
                viewModel.answerYes(EASE)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED, EASE to THANKED, PLACEMENT to REASON))
            }
        }

        test("testStory2_noOnAnotherSectionIsIgnoredWhileOneSectionIsInTheReasonStep") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerNo(WATER)
                harness.settle()

                viewModel.answerNo(PLACEMENT)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to REASON))
                harness.answers.pending() shouldBe emptyList()

                viewModel.skipReason(WATER)
                harness.settle()
                viewModel.answerNo(PLACEMENT)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED, PLACEMENT to REASON))
            }
        }

        test("testStory2_twoSectionsAnsweredQuicklyAreRecordedInOrder") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()

                viewModel.answerYes(EASE)
                viewModel.answerYes(WHAT_IT_IS)
                harness.settle()

                harness.answers.pending().map { it.section } shouldBe listOf(EASE, WHAT_IT_IS)
            }
        }

        test("testStory2_aMarkedSectionIsThankedForThatVersionOnly") {
            runCareCardTest(copy = SEVEN) { harness ->
                harness.answers.add(answerFor(WATER, "7"))
                val viewModel = harness.open()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))

                harness.answer(EIGHT)

                viewModel.state.value.shouldBeInstanceOf<CareCardState.Content>()
                viewModel.feedback.value shouldBe ALL_ASKING
            }
        }

        test("testStory2_aRefreshToTheSameVersionKeepsTheReasonStepOpen") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerNo(WATER)
                harness.settle()
                viewModel.feedback.value shouldBe asking(mapOf(WATER to REASON))

                harness.answer(SEVEN)

                (viewModel.state.value as CareCardState.Content).freshness shouldBe CardFreshness.CURRENT
                viewModel.feedback.value shouldBe asking(mapOf(WATER to REASON))
                harness.answers.pending() shouldBe emptyList()
            }
        }

        test("testStory2_aNewCardVersionClosesTheReasonStepWithoutRecording") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerNo(WATER)
                harness.settle()
                viewModel.feedback.value shouldBe asking(mapOf(WATER to REASON))

                harness.answer(EIGHT)

                viewModel.feedback.value shouldBe ALL_ASKING
                harness.answers.pending() shouldBe emptyList()
            }
        }

        test("testStory2_aSectionAnsweredBeforeTheRefreshStaysThanked") {
            runCareCardTest(copy = SEVEN) { harness ->
                val viewModel = harness.open()
                viewModel.answerYes(WATER)
                harness.settle()

                harness.answer(SEVEN)

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
            }
        }

        test("testStory2_leavingTheCardDuringTheReasonStepRecordsNothing") {
            runCareCardTest(copy = SEVEN) { harness ->
                val first = harness.open()
                first.answerNo(WATER)
                harness.settle()
                first.feedback.value shouldBe asking(mapOf(WATER to REASON))

                harness.clear()
                harness.settle()
                harness.answers.pending() shouldBe emptyList()

                val second = harness.open()

                second.feedback.value shouldBe ALL_ASKING
            }
        }

        test("testStory2_offlineYesThanksAtOnceAndKeepsTheAnswer") {
            runCareCardTest(copy = SEVEN, online = false) { harness ->
                val viewModel = harness.open()

                viewModel.answerYes(WATER)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED))
                viewModel.state.value.shouldBeInstanceOf<CareCardState.Content>()
                harness.answers.pending().map { it.shape() } shouldBe listOf(Shape(WATER, true, null, null))
            }
        }

        test("testStory2_offlineSendAndSkipThankAtOnceAndKeepTheAnswers") {
            runCareCardTest(copy = SEVEN, online = false) { harness ->
                val viewModel = harness.open()

                viewModel.answerNo(WATER)
                viewModel.sendReason(WATER, DOESNT_FIT_MY_HOME, "My flat is cold in winter")
                viewModel.answerNo(EASE)
                viewModel.skipReason(EASE)
                harness.settle()

                viewModel.feedback.value shouldBe asking(mapOf(WATER to THANKED, EASE to THANKED))
                viewModel.state.value.shouldBeInstanceOf<CareCardState.Content>()
                harness.answers.pending().map { it.shape() } shouldBe
                    listOf(
                        Shape(WATER, false, DOESNT_FIT_MY_HOME, "My flat is cold in winter"),
                        Shape(EASE, false, null, null),
                    )
            }
        }
    })
