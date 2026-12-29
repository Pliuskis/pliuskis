package lt.setkus.pliuskis.core.scan

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private const val READY_BUFFER = 16

class ReadyScanAnnouncements : ScanReadyAnnouncer {
    private val announced =
        MutableSharedFlow<String>(
            replay = READY_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    val ready: SharedFlow<String> = announced.asSharedFlow()

    override fun announce(scanId: String) {
        announced.tryEmit(scanId)
    }
}
