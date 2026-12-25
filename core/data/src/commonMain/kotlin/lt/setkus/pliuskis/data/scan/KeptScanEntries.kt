package lt.setkus.pliuskis.data.scan

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val ENTRY_SUFFIX = ".kept.json"

private val keptScanJson = Json { ignoreUnknownKeys = true }

internal interface KeptScanFolder {
    fun names(): List<String>

    fun read(name: String): String?

    fun write(
        name: String,
        text: String,
    )

    fun remove(name: String)
}

internal class KeptScanEntries(
    private val folder: KeptScanFolder,
    private val io: CoroutineDispatcher,
) : KeptScanStore {
    private val lock = Mutex()

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan {
        val scan = KeptScan(Uuid.random().toString(), photos.toList(), keptAtMillis, KeptScanState.Waiting)
        locked { write(scan) }
        return scan
    }

    override suspend fun all(): List<KeptScan> = locked { readAll() }

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) {
        locked {
            readAll().firstOrNull { it.id == id }?.let { write(it.copy(state = KeptScanState.Ready(outcome))) }
        }
    }

    override suspend fun delete(id: String) {
        locked { folder.remove(entryName(id)) }
    }

    private suspend fun <T> locked(block: () -> T): T = lock.withLock { withContext(io) { block() } }

    private fun write(scan: KeptScan) {
        folder.write(entryName(scan.id), keptScanJson.encodeToString(KeptScanJson.serializer(), scan.toJson()))
    }

    private fun readAll(): List<KeptScan> =
        folder
            .names()
            .filter { it.endsWith(ENTRY_SUFFIX) }
            .mapNotNull { name -> folder.read(name)?.let(::decode) }
            .sortedWith(compareBy(KeptScan::keptAtMillis, KeptScan::id))

    private fun decode(text: String): KeptScan? =
        runCatching { keptScanJson.decodeFromString(KeptScanJson.serializer(), text).toKeptScan() }.getOrNull()

    private fun entryName(id: String): String = "$id$ENTRY_SUFFIX"
}
