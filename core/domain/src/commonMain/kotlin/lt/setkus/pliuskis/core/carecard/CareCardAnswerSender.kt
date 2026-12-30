package lt.setkus.pliuskis.core.carecard

import arrow.core.Either
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val MAX_REASON_LENGTH = 200

@OptIn(ExperimentalUuidApi::class)
class CareCardAnswerSender(
    private val store: CareCardAnswerStore,
    private val api: CareCardAnswerApi,
    private val connectivity: ScanConnectivity,
    private val clock: ScanClock,
    private val scope: CoroutineScope,
    private val newId: () -> String = { Uuid.random().toString() },
) {
    private val running = MutableStateFlow<Job?>(null)
    private val wakeUps = Channel<Unit>(Channel.CONFLATED)
    private val online = MutableStateFlow(false)
    private val connectionChanged = MutableStateFlow(false)
    private val deferred = mutableSetOf<String>()

    fun start() {
        val job = scope.launch(start = CoroutineStart.LAZY) { run() }
        if (running.compareAndSet(null, job)) job.start() else job.cancel()
    }

    fun stop() {
        running.getAndUpdate { null }?.cancel()
    }

    @Suppress("LongParameterList")
    suspend fun record(
        speciesId: String,
        cardVersion: String,
        section: CareSection,
        helped: Boolean,
        reasonCode: CareReasonCode?,
        reason: String?,
    ): Boolean {
        val answer =
            CareCardAnswer(
                id = newId(),
                speciesId = speciesId,
                cardVersion = cardVersion,
                section = section,
                helped = helped,
                reason = reason?.trim()?.take(MAX_REASON_LENGTH)?.takeIf { it.isNotEmpty() },
                recordedAtMillis = clock.nowMillis(),
                reasonCode = reasonCode,
            )
        val added = store.add(answer)
        if (added) wakeUps.trySend(Unit)
        return added
    }

    private suspend fun run() =
        coroutineScope {
            launch {
                connectivity.isOnline.collect { now ->
                    online.value = now
                    if (now) {
                        connectionChanged.value = true
                        wakeUps.trySend(Unit)
                    }
                }
            }
            for (wakeUp in wakeUps) {
                if (online.value) Either.catch { sendKept() }
            }
        }

    private suspend fun sendKept() {
        if (connectionChanged.getAndUpdate { false }) deferred.clear()
        val tried = deferred.toMutableSet()
        var next = store.pending().firstOrNull { it.id !in tried }
        while (next != null) {
            tried += next.id
            if (deliver(next) == CareCardAnswerDelivery.SETTLED) {
                store.remove(next.id)
                next = store.pending().firstOrNull { it.id !in tried }
            } else {
                deferred += next.id
                next = null
            }
        }
    }

    private suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery =
        Either
            .catch { api.deliver(answer) }
            .fold(ifLeft = { CareCardAnswerDelivery.RETRY_LATER }, ifRight = { it })
}
