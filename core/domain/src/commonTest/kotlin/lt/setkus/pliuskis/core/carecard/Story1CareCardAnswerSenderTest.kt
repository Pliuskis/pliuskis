package lt.setkus.pliuskis.core.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.FakeScanConnectivity

private const val MONSTERA = "monstera-deliciosa"

private class AnswerSendingRig(
    private val testScope: TestScope,
    online: Boolean,
) {
    val store = FakeCareCardAnswerStore()
    val api = ScriptedCareCardAnswerApi()
    val connectivity = FakeScanConnectivity(online)
    val clock = SettableClock(1_000L)
    private var counter = 0
    private val sender =
        CareCardAnswerSender(
            store = store,
            api = api,
            connectivity = connectivity,
            clock = clock,
            scope = testScope.backgroundScope,
            newId = { "answer-${++counter}" },
        )

    @Suppress("LongParameterList")
    suspend fun record(
        section: CareSection,
        at: Long,
        cardVersion: String = "7",
        speciesId: String = MONSTERA,
        helped: Boolean = true,
        reasonCode: CareReasonCode? = null,
        reason: String? = null,
    ): Boolean {
        clock.now = at
        return sender.record(speciesId, cardVersion, section, helped, reasonCode, reason).also { settle() }
    }

    fun start() {
        sender.start()
        settle()
    }

    fun stop() {
        sender.stop()
        settle()
    }

    fun settle() = testScope.testScheduler.runCurrent()

    fun goOnline() {
        connectivity.set(true)
        settle()
    }

    fun goOffline() {
        connectivity.set(false)
        settle()
    }
}

class Story1CareCardAnswerSenderTest :
    FunSpec({
        test("testStory1_answersKeptOfflineAreSentOldestFirstOneAtATimeWhenTheConnectionReturns") {
            runTest {
                val rig = AnswerSendingRig(this, online = false)
                rig.record(CareSection.EASE, at = 2_000)
                rig.record(CareSection.WATER, at = 1_000)
                rig.start()

                rig.api.calls.shouldBeEmpty()

                rig.goOnline()

                rig.api.calls.size shouldBe 1
                rig.api.calls[0]
                    .answer.section shouldBe CareSection.WATER
                rig.api.calls[0]
                    .answer.recordedAtMillis shouldBe 1_000L

                rig.api.calls[0].settle()
                rig.settle()

                rig.api.calls.size shouldBe 2
                rig.api.calls[1]
                    .answer.section shouldBe CareSection.EASE
                rig.api.calls[1].settle()
                rig.settle()

                rig.api.calls.size shouldBe 2
                rig.store.pending().shouldBeEmpty()
            }
        }

        test("testStory1_theConnectionFlappingWhileAnAnswerIsInFlightDoesNotSendItTwice") {
            runTest {
                val rig = AnswerSendingRig(this, online = false)
                rig.record(CareSection.WATER, at = 1_000)
                rig.start()
                rig.goOnline()

                rig.api.calls.size shouldBe 1

                rig.goOffline()
                rig.goOnline()
                rig.goOffline()
                rig.goOnline()

                rig.api.calls.size shouldBe 1

                rig.api.calls[0].settle()
                rig.settle()

                rig.api.calls.size shouldBe 1
            }
        }

        test("testStory1_aSenderStartedOnlineSendsTheKeptAnswersAtOnce") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.record(CareSection.WATER, at = 1_000)
                rig.record(CareSection.PLACEMENT, at = 2_000)

                rig.api.calls.shouldBeEmpty()

                rig.start()

                rig.api.calls.size shouldBe 1
                rig.api.calls[0]
                    .answer.section shouldBe CareSection.WATER
                rig.api.calls[0].settle()
                rig.settle()

                rig.api.calls.size shouldBe 2
                rig.api.calls[1]
                    .answer.section shouldBe CareSection.PLACEMENT
            }
        }

        test("testStory1_anAnswerRecordedWhileOnlineIsSentWithoutAConnectivityChange") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()

                val recorded = rig.record(CareSection.WHAT_IT_IS, at = 1_000, helped = false, reason = "Too vague")

                recorded shouldBe true
                rig.api.calls.size shouldBe 1
                rig.api.calls[0]
                    .answer.section shouldBe CareSection.WHAT_IT_IS
                rig.api.calls[0]
                    .answer.helped shouldBe false
                rig.api.calls[0]
                    .answer.reason shouldBe "Too vague"
                rig.api.calls[0]
                    .answer.speciesId shouldBe MONSTERA
                rig.api.calls[0]
                    .answer.cardVersion shouldBe "7"
                rig.api.calls[0]
                    .answer.id shouldBe "answer-1"
            }
        }

        test("testStory1_theReasonCodeOfARecordedAnswerReachesTheStoreAndTheApi") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()

                rig.record(
                    CareSection.WATER,
                    at = 1_000,
                    helped = false,
                    reasonCode = CareReasonCode.DOESNT_FIT_MY_HOME,
                    reason = "Cold flat",
                )

                rig.api.calls[0]
                    .answer.reasonCode shouldBe CareReasonCode.DOESNT_FIT_MY_HOME
                rig.store
                    .pending()
                    .single()
                    .reasonCode shouldBe CareReasonCode.DOESNT_FIT_MY_HOME
            }
        }

        test("testStory1_aReasonTextIsTrimmedThenCutToTwoHundredAndTheReasonCodeStaysUnchanged") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()
                val long = "  " + "a".repeat(250) + "  "

                rig.record(
                    CareSection.WATER,
                    at = 1_000,
                    helped = false,
                    reasonCode = CareReasonCode.TOO_LONG,
                    reason = long,
                )

                rig.api.calls[0]
                    .answer.reason shouldBe "a".repeat(200)
                rig.api.calls[0]
                    .answer.reasonCode shouldBe CareReasonCode.TOO_LONG
            }
        }

        test("testStory1_aReasonTextOfOnlySpacesIsKeptAsNullAndTheReasonCodeStaysUnchanged") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()

                rig.record(
                    CareSection.WATER,
                    at = 1_000,
                    helped = false,
                    reasonCode = CareReasonCode.SEEMS_WRONG,
                    reason = "     ",
                )

                rig.api.calls[0]
                    .answer.reason shouldBe null
                rig.api.calls[0]
                    .answer.reasonCode shouldBe CareReasonCode.SEEMS_WRONG
            }
        }

        test("testStory1_recordingReturnsWhileTheDeliveryIsStillRunning") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()

                val recorded = rig.record(CareSection.WATER, at = 1_000)

                recorded shouldBe true
                rig.api.calls.size shouldBe 1
                rig.store.pending().size shouldBe 1
            }
        }

        test("testStory1_aSenderStartedAgainAfterStopSendsAnAnswerRecordedWhileOnline") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()
                rig.stop()
                rig.start()

                val recorded = rig.record(CareSection.WATER, at = 1_000)

                recorded shouldBe true
                rig.api.calls.size shouldBe 1
                rig.api.calls[0]
                    .answer.section shouldBe CareSection.WATER
            }
        }

        test("testStory1_anAnswerRecordedOfflineIsKeptAndNotSent") {
            runTest {
                val rig = AnswerSendingRig(this, online = false)
                rig.start()

                rig.record(CareSection.WATER, at = 1_000)

                rig.api.calls.shouldBeEmpty()
                rig.store.pending().size shouldBe 1
            }
        }

        test("testStory1_aSettledAnswerIsRemovedAndARetryLaterAnswerStaysKeptUntilTheNextConnection") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.record(CareSection.WATER, at = 1_000)
                rig.record(CareSection.EASE, at = 2_000)
                rig.start()

                rig.api.calls[0].retryLater()
                rig.settle()

                rig.api.calls.size shouldBe 1
                rig.store.pending().map { it.section } shouldBe listOf(CareSection.WATER, CareSection.EASE)

                rig.goOffline()
                rig.goOnline()

                rig.api.calls.size shouldBe 2
                rig.api.calls[1]
                    .answer.section shouldBe CareSection.WATER
                rig.api.calls[1].settle()
                rig.settle()

                rig.api.calls.size shouldBe 3
                rig.api.calls[2]
                    .answer.section shouldBe CareSection.EASE
                rig.api.calls[2].settle()
                rig.settle()

                rig.store.pending().shouldBeEmpty()
            }
        }

        test("testStory1_aSecondAnswerForTheSameSectionIsNotKeptOrSent") {
            runTest {
                val rig = AnswerSendingRig(this, online = true)
                rig.start()

                val first = rig.record(CareSection.WATER, at = 1_000)
                rig.api.calls[0].settle()
                rig.settle()
                val second = rig.record(CareSection.WATER, at = 2_000, helped = false, reason = "No")

                first shouldBe true
                second shouldBe false
                rig.api.calls.size shouldBe 1
                rig.store.pending().shouldBeEmpty()
            }
        }

        test("testStory1_theSameSectionOfAnotherVersionOrPlantIsAnotherAnswer") {
            runTest {
                val rig = AnswerSendingRig(this, online = false)

                rig.record(CareSection.WATER, at = 1_000, cardVersion = "7") shouldBe true
                rig.record(CareSection.WATER, at = 2_000, cardVersion = "8") shouldBe true
                rig.record(CareSection.WATER, at = 3_000, speciesId = "ficus-lyrata") shouldBe true

                rig.store.pending().size shouldBe 3
            }
        }
    })
