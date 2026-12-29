package lt.setkus.pliuskis.core.scan

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal val KEPT_PHOTO_A = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1)
internal val KEPT_PHOTO_B = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2)
internal val KEPT_PHOTO_C = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 3)

internal val KEPT_MONSTERA =
    ScanCandidate(
        speciesId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        commonName = "Monstera",
        otherCommonNames = listOf("Swiss cheese plant"),
        score = 0.90,
        gardenPlant = false,
        referencePhotos = listOf("https://example.invalid/m1.jpg"),
    )

internal fun keptAnswer(scanId: String): ScanResult =
    ScanResult.Identified(
        scanId = scanId,
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates = listOf(KEPT_MONSTERA),
    )

internal fun List<ByteArray>.byteLists(): List<List<Byte>> = map(ByteArray::toList)

internal class FakeKeptScanStore : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    private var counter = 0

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan {
        counter += 1
        return KeptScan("kept-$counter", photos, keptAtMillis, KeptScanState.Waiting).also { entries += it }
    }

    override suspend fun all(): List<KeptScan> = entries.sortedBy { it.keptAtMillis }

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) {
        val index = entries.indexOfFirst { it.id == id }
        if (index >= 0) entries[index] = entries[index].copy(state = KeptScanState.Ready(outcome))
    }

    override suspend fun delete(id: String) {
        entries.removeAll { it.id == id }
    }
}

internal class FakeScanConnectivity(
    online: Boolean,
) : ScanConnectivity {
    private val state = MutableStateFlow(online)

    override val isOnline: Flow<Boolean> = state

    fun set(online: Boolean) {
        state.value = online
    }
}

internal class RecordingReadyAnnouncer : ScanReadyAnnouncer {
    val announced = mutableListOf<String>()

    override fun announce(scanId: String) {
        announced += scanId
    }
}

internal class ScriptedCall(
    val photos: List<ByteArray>,
) {
    private val answer = CompletableDeferred<ScanResult>()

    fun answer(result: ScanResult) {
        answer.complete(result)
    }

    fun fail(failure: Throwable) {
        answer.completeExceptionally(failure)
    }

    suspend fun await(): ScanResult = answer.await()
}

internal class ScriptedScanRepository : ScanRepository {
    val calls = mutableListOf<ScriptedCall>()

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        val call = ScriptedCall(photos)
        calls += call
        return call.await()
    }
}
