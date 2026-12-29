package lt.setkus.pliuskis.core.scan.integrity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.FakeKeptScanStore
import lt.setkus.pliuskis.core.scan.FakeScanConnectivity
import lt.setkus.pliuskis.core.scan.KEPT_PHOTO_A
import lt.setkus.pliuskis.core.scan.KEPT_PHOTO_B
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanSender
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.RecordingReadyAnnouncer
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScriptedScanRepository
import lt.setkus.pliuskis.core.scan.byteLists
import lt.setkus.pliuskis.core.scan.keptAnswer

@OptIn(ExperimentalCoroutinesApi::class)
private class Rig(
    private val scope: TestScope,
) {
    val store = FakeKeptScanStore()
    val repository = ScriptedScanRepository()
    val announcer = RecordingReadyAnnouncer()
    val sender =
        KeptScanSender(
            store,
            repository,
            FakeScanConnectivity(true),
            announcer,
            scope.backgroundScope,
            ScanClock { 2_000L },
        )

    fun settle() = scope.testScheduler.runCurrent()

    suspend fun stateOf(scan: KeptScan): KeptScanState? = store.all().firstOrNull { it.id == scan.id }?.state
}

class Story2UnavailableOnDeviceKeptScanSendingTest :
    FunSpec({
        test("testStory2_aNotGenuineAnswerMakesTheKeptScanReadyAnnouncedOnceAndTheNextScanIsSent") {
            runTest {
                val rig = Rig(this)
                val first = rig.store.add(listOf(KEPT_PHOTO_A), 1_000)
                val second = rig.store.add(listOf(KEPT_PHOTO_B), 2_000)
                rig.sender.start()
                rig.settle()

                rig.repository.calls.size shouldBe 1
                rig.repository.calls[0].fail(AppNotGenuineException())
                rig.settle()

                rig.announcer.announced shouldBe listOf(first.id)
                rig.stateOf(first) shouldBe
                    KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE))
                rig.repository.calls.size shouldBe 2
                rig.repository.calls[1]
                    .photos
                    .byteLists() shouldBe listOf(KEPT_PHOTO_B).byteLists()

                rig.repository.calls[1].answer(keptAnswer("scan-two"))
                rig.settle()

                rig.announcer.announced shouldBe listOf(first.id, second.id)
                rig.repository.calls.size shouldBe 2
            }
        }

        test("testStory2_sendWaitingNowMakesANotGenuineKeptScanReadyAnnouncesItOnceAndSendsTheNext") {
            runTest {
                val rig = Rig(this)
                val first = rig.store.add(listOf(KEPT_PHOTO_A), 1_000)
                val second = rig.store.add(listOf(KEPT_PHOTO_B), 2_000)

                val round = async { rig.sender.sendWaitingNow() }
                rig.settle()
                rig.repository.calls[0].fail(AppNotGenuineException())
                rig.settle()
                rig.repository.calls[1].answer(keptAnswer("scan-two"))
                rig.settle()
                round.await()

                rig.announcer.announced shouldBe listOf(first.id, second.id)
                rig.stateOf(first) shouldBe
                    KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE))
            }
        }
    })
