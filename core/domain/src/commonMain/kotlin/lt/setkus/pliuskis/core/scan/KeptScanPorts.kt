package lt.setkus.pliuskis.core.scan

import kotlinx.coroutines.flow.Flow

interface KeptScanStore {
    suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan

    suspend fun all(): List<KeptScan>

    suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    )

    suspend fun delete(id: String)
}

interface ScanConnectivity {
    val isOnline: Flow<Boolean>
}

fun interface ScanClock {
    fun nowMillis(): Long
}

fun interface ScanReadyAnnouncer {
    fun announce(scanId: String)
}
