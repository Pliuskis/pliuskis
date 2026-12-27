package lt.setkus.pliuskis.debug

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanConnectivity

internal class DebugKeptScanStore : KeptScanStore {
    private val entries = mutableListOf<KeptScan>()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan =
        KeptScan("debug-${entries.size + 1}", photos, keptAtMillis, KeptScanState.Waiting).also {
            entries +=
                it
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

internal object DebugOnline : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(true)
}
