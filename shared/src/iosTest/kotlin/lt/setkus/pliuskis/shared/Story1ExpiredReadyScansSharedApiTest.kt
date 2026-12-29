package lt.setkus.pliuskis.shared

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KEPT_SCAN_LIFETIME_MILLIS
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanResult

private const val KEPT_AT = 1_000L

private val EXPIRED_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 7)

private suspend fun expiredReadyScans(): Pair<InMemoryKeptScans, String> {
    val store = InMemoryKeptScans()
    val kept = store.add(listOf(EXPIRED_PHOTO), KEPT_AT)
    store.markReady(kept.id, KeptScanOutcome.Answer(ScanResult.NoPlant("expired", IdentificationProvider.PLANT_ID)))
    return store to kept.id
}

private fun readyScansAt(
    store: InMemoryKeptScans,
    nowMillis: Long,
): ReadyScans = ReadyScans(store, ScanClock { nowMillis }) { error("An expired scan must not open a ViewModel") }

class Story1ExpiredReadyScansSharedApiTest :
    FunSpec({
        test("testStory1_readyScansOpenOfTheOldestExpiredScanReturnsNullAndDeletesIt") {
            val (store, _) = expiredReadyScans()

            val opened = readyScansAt(store, KEPT_AT + KEPT_SCAN_LIFETIME_MILLIS + 1).open(null)

            opened shouldBe null
            store.all().shouldBeEmpty()
        }

        test("testStory1_readyScansOpenOfAnExpiredScanByIdReturnsNullAndDeletesIt") {
            val (store, scanId) = expiredReadyScans()

            val opened = readyScansAt(store, KEPT_AT + KEPT_SCAN_LIFETIME_MILLIS + 1).open(scanId)

            opened shouldBe null
            store.all().shouldBeEmpty()
        }
    })
