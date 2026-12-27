package lt.setkus.pliuskis.data.scan

import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanResult

private const val FIRST_KEPT_AT = 1_700_000_000_123L
private const val SECOND_KEPT_AT = 1_700_000_900_456L

private val PHOTO_A = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 1, 2, 3)
private val PHOTO_B = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 8, 7)
private val PHOTO_C = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 5, 5)

private fun candidate(
    name: String,
    score: Double,
) = ScanCandidate(
    speciesId = name.lowercase(),
    latinName = "$name latinus",
    commonName = name,
    otherCommonNames = listOf("$name one", "$name two"),
    score = score,
    gardenPlant = score < 0.5,
    referencePhotos = listOf("https://example.invalid/$name/1.jpg", "https://example.invalid/$name/2.jpg"),
)

private val THREE_CANDIDATES =
    ScanResult.Identified(
        scanId = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
        provider = IdentificationProvider.PLANTNET,
        reranked = true,
        candidates = listOf(candidate("Monstera", 0.91), candidate("Pothos", 0.31), candidate("Ficus", 0.12)),
    )

private fun KeptScan.comparable() = listOf(id, photos.map { it.toList() }, keptAtMillis, state)

internal suspend fun KeptScanStore.checkWaitingAndReadyScansSurviveANewInstance(open: () -> KeptScanStore) {
    val waiting = add(listOf(PHOTO_A, PHOTO_B), FIRST_KEPT_AT)
    val ready = add(listOf(PHOTO_C), SECOND_KEPT_AT)
    markReady(ready.id, KeptScanOutcome.Answer(THREE_CANDIDATES))

    val reread = open().all()

    reread.map { it.comparable() } shouldBe
        listOf(
            listOf(waiting.id, listOf(PHOTO_A.toList(), PHOTO_B.toList()), FIRST_KEPT_AT, KeptScanState.Waiting),
            listOf(
                ready.id,
                listOf(PHOTO_C.toList()),
                SECOND_KEPT_AT,
                KeptScanState.Ready(KeptScanOutcome.Answer(THREE_CANDIDATES)),
            ),
        )
}

internal suspend fun KeptScanStore.checkAnUnreadableEntryIsSkipped(
    open: () -> KeptScanStore,
    corrupt: (String) -> Unit,
) {
    val survivor = add(listOf(PHOTO_A), FIRST_KEPT_AT)
    val damaged = add(listOf(PHOTO_B), SECOND_KEPT_AT)
    corrupt(damaged.id)

    val reread = open().all()

    reread.map { it.comparable() } shouldBe
        listOf(listOf(survivor.id, listOf(PHOTO_A.toList()), FIRST_KEPT_AT, KeptScanState.Waiting))
}

internal suspend fun KeptScanStore.checkDeletedScansStayDeleted(open: () -> KeptScanStore) {
    val first = add(listOf(PHOTO_A), FIRST_KEPT_AT)
    val second = add(listOf(PHOTO_B), SECOND_KEPT_AT)
    delete(first.id)

    open().all().map { it.id } shouldBe listOf(second.id)
}
