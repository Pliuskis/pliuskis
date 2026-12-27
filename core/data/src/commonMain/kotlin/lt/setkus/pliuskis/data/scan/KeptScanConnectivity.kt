package lt.setkus.pliuskis.data.scan

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class NetworkScanConnectivity(
    network: NetworkConnectivity,
) : ScanConnectivity {
    override val isOnline: Flow<Boolean> = network.isOnline.distinctUntilChanged()
}

object SystemScanClock : ScanClock {
    @OptIn(ExperimentalTime::class)
    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
