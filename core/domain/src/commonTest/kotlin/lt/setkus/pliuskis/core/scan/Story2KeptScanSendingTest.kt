package lt.setkus.pliuskis.core.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private const val MINUTE = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
private class SendingRig(
    scope: TestScope,
    online: Boolean,
) {
    val store = FakeKeptScanStore()
    val repository = ScriptedScanRepository()
    val connectivity = FakeScanConnectivity(online)
    val announcer = RecordingReadyAnnouncer()
    private val testScope = scope
    private val sender =
        KeptScanSender(store, repository, connectivity, announcer, scope.backgroundScope, ScanClock { 3_000L })

    suspend fun keep(
        vararg photos: ByteArray,
        at: Long,
    ): KeptScan = store.add(photos.toList(), at)

    fun start() {
        sender.start()
        settle()
    }

    fun settle() = testScope.testScheduler.runCurrent()

    fun elapse(milliseconds: Long) {
        testScope.testScheduler.advanceTimeBy(milliseconds)
        testScope.testScheduler.runCurrent()
    }

    fun goOnline() {
        connectivity.set(true)
        settle()
    }

    fun goOffline() {
        connectivity.set(false)
        settle()
    }

    suspend fun stateOf(scan: KeptScan): KeptScanState? = store.all().firstOrNull { it.id == scan.id }?.state
}

class Story2KeptScanSendingTest :
    FunSpec({
        test("testStory2_waitingScansAreSentOldestFirstOneAtATimeWhenTheConnectionReturns") {
            runTest {
                val rig = SendingRig(this, online = false)
                val s1 = rig.keep(KEPT_PHOTO_A, KEPT_PHOTO_B, at = 1_000)
                val s2 = rig.keep(KEPT_PHOTO_C, at = 2_000)
                rig.start()

                rig.repository.calls.shouldBeEmpty()

                rig.goOnline()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_A, KEPT_PHOTO_B).byteLists()

                val firstAnswer = keptAnswer("scan-one")
                rig.repository.calls[0].answer(firstAnswer)
                rig.settle()

                rig.repository.calls.size shouldBe 2
                rig.repository.calls[1]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_C).byteLists()
                rig.announcer.announced shouldBe listOf(s1.id)

                val secondAnswer = keptAnswer("scan-two")
                rig.repository.calls[1].answer(secondAnswer)
                rig.settle()

                rig.announcer.announced shouldBe listOf(s1.id, s2.id)
                rig.stateOf(s1) shouldBe KeptScanState.Ready(KeptScanOutcome.Answer(firstAnswer))
                rig.stateOf(s2) shouldBe KeptScanState.Ready(KeptScanOutcome.Answer(secondAnswer))
                rig.repository.calls.size shouldBe 2
            }
        }

        test("testStory2_aSendCutOffByNoConnectionStaysWaitingAndGoesOutAgainOnlyOnTheNextConnection") {
            runTest {
                val rig = SendingRig(this, online = true)
                val s1 = rig.keep(KEPT_PHOTO_A, at = 1_000)
                rig.start()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0].fail(ScanNetworkException())
                rig.settle()

                rig.stateOf(s1) shouldBe KeptScanState.Waiting
                rig.announcer.announced.shouldBeEmpty()

                rig.elapse(3 * 60 * MINUTE)

                rig.repository.calls.size shouldBe 1

                rig.goOffline()
                rig.goOnline()

                rig.repository.calls.size shouldBe 2
                rig.repository.calls[1]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_A).byteLists()
            }
        }

        test("testStory2_theConnectionFlappingWhileARequestRunsDoesNotStartASecondRequestForTheSameScan") {
            runTest {
                val rig = SendingRig(this, online = true)
                val s1 = rig.keep(KEPT_PHOTO_A, at = 1_000)
                rig.start()

                rig.repository.calls.size shouldBe 1

                rig.goOffline()
                rig.goOnline()
                rig.goOffline()
                rig.goOnline()

                rig.repository.calls.size shouldBe 1

                rig.repository.calls[0].answer(keptAnswer("scan-one"))
                rig.settle()

                rig.announcer.announced shouldBe listOf(s1.id)
                rig.repository.calls.size shouldBe 1
            }
        }

        test("testStory2_unavailableAnswersAreSentAgainAfterOneTwoFourEightSixteenThirtyTwoThenSixtyMinutes") {
            runTest {
                val rig = SendingRig(this, online = true)
                val s1 = rig.keep(KEPT_PHOTO_A, at = 1_000)
                val s2 = rig.keep(KEPT_PHOTO_B, at = 2_000)
                rig.start()

                listOf(1L, 2L, 4L, 8L, 16L, 32L, 60L, 60L, 60L).forEach { minutes ->
                    rig.repository.calls
                        .last()
                        .fail(IdentificationUnavailableException())
                    rig.settle()
                    val before = rig.repository.calls.size

                    rig.elapse(minutes * MINUTE - 1)

                    rig.repository.calls.size shouldBe before

                    rig.elapse(1)

                    rig.repository.calls.size shouldBe before + 1
                    rig.repository.calls
                        .last()
                        .photos
                        .byteLists() shouldBe listOf(KEPT_PHOTO_A).byteLists()
                }
                rig.stateOf(s1) shouldBe KeptScanState.Waiting
                rig.stateOf(s2) shouldBe KeptScanState.Waiting
            }
        }

        test("testStory2_goingOfflineAndOnlineSendsAnUnavailableScanAtOnceAndTheNextScanFollowsItsAnswer") {
            runTest {
                val rig = SendingRig(this, online = true)
                val s1 = rig.keep(KEPT_PHOTO_A, at = 1_000)
                val s2 = rig.keep(KEPT_PHOTO_B, at = 2_000)
                rig.start()
                rig.repository.calls
                    .last()
                    .fail(IdentificationUnavailableException())
                rig.settle()
                rig.elapse(MINUTE)
                rig.repository.calls
                    .last()
                    .fail(IdentificationUnavailableException())
                rig.settle()
                val before = rig.repository.calls.size

                rig.goOffline()
                rig.goOnline()

                rig.repository.calls.size shouldBe before + 1
                rig.repository.calls
                    .last()
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_A).byteLists()

                rig.repository.calls
                    .last()
                    .answer(keptAnswer("scan-one"))
                rig.settle()

                rig.repository.calls.size shouldBe before + 2
                rig.repository.calls
                    .last()
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_B).byteLists()
                rig.announcer.announced shouldBe listOf(s1.id)

                rig.repository.calls
                    .last()
                    .answer(keptAnswer("scan-two"))
                rig.settle()

                rig.announcer.announced shouldBe listOf(s1.id, s2.id)
            }
        }

        test("testStory2_finalErrorsMakeScansReadyWithTheirErrorAnnouncedOnceAndTheNextScanIsSent") {
            runTest {
                val rig = SendingRig(this, online = true)
                val tooLarge = rig.keep(KEPT_PHOTO_A, at = 1_000)
                val unsupported = rig.keep(KEPT_PHOTO_B, at = 2_000)
                val failed = rig.keep(KEPT_PHOTO_C, at = 3_000)
                rig.start()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0].fail(PhotoTooLargeException())
                rig.settle()

                rig.repository.calls.size shouldBe 2
                rig.announcer.announced shouldBe listOf(tooLarge.id)

                rig.repository.calls[1].fail(UnsupportedPhotoException())
                rig.settle()

                rig.repository.calls.size shouldBe 3
                rig.announcer.announced shouldBe listOf(tooLarge.id, unsupported.id)

                rig.repository.calls[2].fail(IllegalStateException("The scan API answered HTTP 500"))
                rig.settle()

                rig.announcer.announced shouldBe listOf(tooLarge.id, unsupported.id, failed.id)
                rig.stateOf(tooLarge) shouldBe
                    KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.PHOTO_TOO_LARGE))
                rig.stateOf(unsupported) shouldBe
                    KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNSUPPORTED_PHOTO))
                rig.stateOf(failed) shouldBe KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.FAILED))
                rig.repository.calls.size shouldBe 3
            }
        }

        test("testStory2_aSenderOverAStoreWithAWaitingScanSendsItAtOnceWhenOnline") {
            runTest {
                val rig = SendingRig(this, online = true)
                rig.keep(KEPT_PHOTO_A, KEPT_PHOTO_B, at = 1_000)

                rig.start()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_A, KEPT_PHOTO_B).byteLists()
            }
        }

        test("testStory2_aSenderOverAStoreWithAWaitingScanSendsNothingWhileOffline") {
            runTest {
                val rig = SendingRig(this, online = false)
                val s1 = rig.keep(KEPT_PHOTO_A, at = 1_000)

                rig.start()
                rig.elapse(2 * 60 * MINUTE)

                rig.repository.calls.shouldBeEmpty()
                rig.stateOf(s1) shouldBe KeptScanState.Waiting
            }
        }
    })
