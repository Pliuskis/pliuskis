package lt.setkus.pliuskis.core.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private const val THIRTY_DAYS_MILLIS = 2_592_000_000L

private const val KEPT_AT = 5_000_000L

@OptIn(ExperimentalCoroutinesApi::class)
private class ExpiryRig(
    private val scope: TestScope,
    online: Boolean = true,
) {
    val store = FakeKeptScanStore()
    val repository = ScriptedScanRepository()
    val connectivity = FakeScanConnectivity(online)
    val announcer = RecordingReadyAnnouncer()
    var nowMillis = KEPT_AT

    val sender =
        KeptScanSender(
            store,
            repository,
            connectivity,
            announcer,
            scope.backgroundScope,
            clock = ScanClock { nowMillis },
        )

    fun settle() = scope.testScheduler.runCurrent()

    fun goOnline() {
        connectivity.set(true)
        settle()
    }

    suspend fun ids(): List<String> = store.all().map { it.id }
}

class Story1KeptScanExpiryTest :
    FunSpec({
        test("testStory1_aWaitingScanOlderThanThirtyDaysIsNotSentAndIsDeleted") {
            runTest {
                val rig = ExpiryRig(this)
                rig.store.add(listOf(KEPT_PHOTO_A), KEPT_AT)
                rig.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS + 1

                val round = rig.sender.sendWaitingNow()

                rig.repository.calls.shouldBeEmpty()
                rig.store.all().shouldBeEmpty()
                rig.announcer.announced.shouldBeEmpty()
                round shouldBe KeptScanRound.Sent(emptyList())
            }
        }

        test("testStory1_aWaitingScanExactlyThirtyDaysOldIsSentOnceAndNotDeletedForItsAge") {
            runTest {
                val rig = ExpiryRig(this)
                val scan = rig.store.add(listOf(KEPT_PHOTO_A), KEPT_AT)
                rig.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS

                val round = async { rig.sender.sendWaitingNow() }
                rig.settle()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_A).byteLists()
                rig.ids() shouldBe listOf(scan.id)

                rig.repository.calls[0].answer(keptAnswer("scan-one"))
                rig.settle()

                round.await() shouldBe KeptScanRound.Sent(listOf(scan.id))
                rig.repository.calls.size shouldBe 1
                val kept = rig.store.all()
                kept.single().state shouldBe
                    KeptScanState.Ready(KeptScanOutcome.Answer(keptAnswer("scan-one")))
            }
        }

        test("testStory1_aScanKeptInTheFutureBecauseTheClockWasSetBackIsKeptAndSent") {
            runTest {
                val rig = ExpiryRig(this)
                val scan = rig.store.add(listOf(KEPT_PHOTO_B), KEPT_AT)
                rig.nowMillis = KEPT_AT - 40 * 24 * 60 * 60 * 1_000L

                val round = async { rig.sender.sendWaitingNow() }
                rig.settle()

                rig.repository.calls.size shouldBe 1
                rig.ids() shouldBe listOf(scan.id)

                rig.repository.calls[0].answer(keptAnswer("scan-one"))
                rig.settle()

                round.await() shouldBe KeptScanRound.Sent(listOf(scan.id))
            }
        }

        test("testStory1_theRunningSenderSendsOnlyTheUnexpiredScanWhenTheConnectionReturns") {
            runTest {
                val rig = ExpiryRig(this, online = false)
                val expired = rig.store.add(listOf(KEPT_PHOTO_A), KEPT_AT)
                val fresh = rig.store.add(listOf(KEPT_PHOTO_B), KEPT_AT + THIRTY_DAYS_MILLIS)
                rig.nowMillis = KEPT_AT + THIRTY_DAYS_MILLIS + 1
                rig.sender.start()
                rig.settle()

                rig.repository.calls.shouldBeEmpty()

                rig.goOnline()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_B).byteLists()

                rig.repository.calls[0].answer(keptAnswer("scan-one"))
                rig.settle()

                rig.repository.calls.size shouldBe 1
                rig.ids() shouldBe listOf(fresh.id)
                rig.ids().contains(expired.id) shouldBe false
                rig.announcer.announced shouldBe listOf(fresh.id)
            }
        }
    })
