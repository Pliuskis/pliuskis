package lt.setkus.pliuskis.data.scan.integrity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanFailure
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.data.scan.KeptScanEntries
import lt.setkus.pliuskis.data.scan.KeptScanFolder
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val KEPT_AT = 1_700_000_000_123L

private val PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 4, 5, 6)

private class MemoryFolder(
    val files: MutableMap<String, String> = mutableMapOf(),
) : KeptScanFolder {
    override fun names(): List<String> = files.keys.toList()

    override fun read(name: String): String? = files[name]

    override fun write(
        name: String,
        text: String,
    ) {
        files[name] = text
    }

    override fun remove(name: String) {
        files.remove(name)
    }
}

private fun KeptScan.comparable() = listOf(id, photos.map { it.toList() }, keptAtMillis, state)

@OptIn(ExperimentalEncodingApi::class)
private fun legacyEntry(
    id: String,
    failure: String,
): String {
    val photo = Base64.encode(PHOTO)
    return """{"id":"$id","keptAtMillis":$KEPT_AT,"photos":["$photo"],"outcome":{"failure":"$failure"}}"""
}

internal suspend fun KeptScanStore.checkUnavailableOnDeviceFailureSurvivesANewInstance(open: () -> KeptScanStore) {
    val scan = add(listOf(PHOTO), KEPT_AT)
    markReady(scan.id, KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE))

    open().all().map { it.comparable() } shouldBe
        listOf(
            listOf(
                scan.id,
                listOf(PHOTO.toList()),
                KEPT_AT,
                KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE)),
            ),
        )
}

class Story2UnavailableOnDeviceKeptScanStoreTest :
    FunSpec({
        test("testStory2_theStoreWritesAndReadsTheUnavailableOnDeviceFailureBackUnchanged") {
            runTest {
                val folder = MemoryFolder()
                KeptScanEntries(folder, Dispatchers.Default)
                    .checkUnavailableOnDeviceFailureSurvivesANewInstance {
                        KeptScanEntries(
                            folder,
                            Dispatchers.Default,
                        )
                    }
            }
        }

        test("testStory2_filesWrittenBeforeTheNewFailureStillRead") {
            runTest {
                val folder =
                    MemoryFolder(
                        mutableMapOf(
                            "old-1.kept.json" to legacyEntry("old-1", "PHOTO_TOO_LARGE"),
                            "old-2.kept.json" to legacyEntry("old-2", "UNSUPPORTED_PHOTO"),
                            "old-3.kept.json" to legacyEntry("old-3", "FAILED"),
                        ),
                    )

                val reread = KeptScanEntries(folder, Dispatchers.Default).all()

                reread.map { it.state } shouldBe
                    listOf(
                        KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.PHOTO_TOO_LARGE)),
                        KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNSUPPORTED_PHOTO)),
                        KeptScanState.Ready(KeptScanOutcome.Failure(KeptScanFailure.FAILED)),
                    )
                reread.map { it.photos.single().toList() } shouldBe List(3) { PHOTO.toList() }
            }
        }
    })
