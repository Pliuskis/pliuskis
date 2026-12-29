package lt.setkus.pliuskis.core.scan

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val MINUTE_MILLIS = 60_000L
private const val LONGEST_WAIT_MILLIS = 60 * MINUTE_MILLIS

internal fun unavailableWaitMillis(attempt: Int): Long {
    var wait = MINUTE_MILLIS
    repeat(attempt) { wait = (wait * 2).coerceAtMost(LONGEST_WAIT_MILLIS) }
    return wait
}

private sealed interface SendResult {
    class Ready(
        val outcome: KeptScanOutcome,
    ) : SendResult

    data object Unreachable : SendResult

    data object Unavailable : SendResult
}

private class SentScan(
    val scanId: String,
    val result: SendResult,
)

sealed interface KeptScanRound {
    data class Sent(
        val readyScanIds: List<String>,
    ) : KeptScanRound

    data object Unavailable : KeptScanRound

    data object Offline : KeptScanRound
}

class KeptScanSender(
    private val store: KeptScanStore,
    private val repository: ScanRepository,
    private val connectivity: ScanConnectivity,
    private val announcer: ScanReadyAnnouncer,
    private val scope: CoroutineScope,
    private val clock: ScanClock,
) {
    private val running = MutableStateFlow<Job?>(null)

    private val sendLock = Mutex()

    fun start() {
        val job = scope.launch(start = CoroutineStart.LAZY) { run() }
        if (running.compareAndSet(null, job)) job.start() else job.cancel()
    }

    fun stop() {
        running.getAndUpdate { null }?.cancel()
    }

    suspend fun sendWaitingNow(): KeptScanRound {
        val readyScanIds = mutableListOf<String>()
        var round: KeptScanRound? = null
        while (round == null) {
            val sent = sendNext()
            sent?.takeIf { it.result is SendResult.Ready }?.let { readyScanIds += it.scanId }
            round = sent.roundEnd(readyScanIds)
        }
        return round
    }

    private suspend fun run() =
        coroutineScope {
            val wakeUps = Channel<Unit>(Channel.CONFLATED)
            val online = MutableStateFlow(false)
            launch {
                connectivity.isOnline.collect { now ->
                    if (now && !online.value) wakeUps.trySend(Unit)
                    online.value = now
                }
            }
            wakeUps.consumeEach { sendWaiting(wakeUps, online) }
        }

    private suspend fun sendWaiting(
        wakeUps: ReceiveChannel<Unit>,
        online: StateFlow<Boolean>,
    ) {
        var attempt = 0
        var sending = true
        while (sending) {
            sending =
                when (sendNext()?.result) {
                    is SendResult.Ready -> {
                        attempt = 0
                        true
                    }
                    SendResult.Unavailable -> {
                        val wait = unavailableWaitMillis(attempt)
                        attempt += 1
                        withTimeoutOrNull(wait) { wakeUps.receive() } != null || online.value
                    }
                    SendResult.Unreachable, null -> false
                }
        }
    }

    private suspend fun sendNext(): SentScan? =
        sendLock.withLock {
            store.deleteExpired(clock.nowMillis())
            store.all().firstOrNull { it.state == KeptScanState.Waiting }?.let { SentScan(it.id, send(it)) }
        }

    private suspend fun send(scan: KeptScan): SendResult {
        val result =
            Either
                .catch { repository.identify(scan.photos) {} }
                .fold(ifLeft = ::sendFailure, ifRight = { SendResult.Ready(KeptScanOutcome.Answer(it)) })
        if (result is SendResult.Ready) {
            store.markReady(scan.id, result.outcome)
            announcer.announce(scan.id)
        }
        return result
    }
}

private fun SentScan?.roundEnd(readyScanIds: List<String>): KeptScanRound? =
    when (this?.result) {
        null -> KeptScanRound.Sent(readyScanIds.toList())
        is SendResult.Ready -> null
        SendResult.Unavailable -> KeptScanRound.Unavailable
        SendResult.Unreachable -> KeptScanRound.Offline
    }

private fun sendFailure(failure: Throwable): SendResult =
    when (failure) {
        is ScanNetworkException -> SendResult.Unreachable
        is IdentificationUnavailableException -> SendResult.Unavailable
        is PhotoTooLargeException -> SendResult.Ready(KeptScanOutcome.Failure(KeptScanFailure.PHOTO_TOO_LARGE))
        is UnsupportedPhotoException -> SendResult.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNSUPPORTED_PHOTO))
        is AppNotGenuineException -> SendResult.Ready(KeptScanOutcome.Failure(KeptScanFailure.UNAVAILABLE_ON_DEVICE))
        else -> SendResult.Ready(KeptScanOutcome.Failure(KeptScanFailure.FAILED))
    }
