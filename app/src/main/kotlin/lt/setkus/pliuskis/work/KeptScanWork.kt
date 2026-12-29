package lt.setkus.pliuskis.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.coroutineScope
import lt.setkus.pliuskis.core.scan.KeptScanRound
import lt.setkus.pliuskis.core.scan.KeptScanSender
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.util.concurrent.TimeUnit

private const val ATTEMPT_KEY = "unavailableAttempt"
private const val MINUTE_MILLIS = 60_000L
private const val LONGEST_WAIT_MILLIS = 60 * MINUTE_MILLIS

internal fun unavailableWaitMillis(attempt: Int): Long {
    var wait = MINUTE_MILLIS
    repeat(attempt) { wait = (wait * 2).coerceAtMost(LONGEST_WAIT_MILLIS) }
    return wait
}

class KeptScanWork(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters),
    KoinComponent {
    override suspend fun doWork(): Result =
        coroutineScope {
            val sender =
                KeptScanSender(
                    store = get(),
                    repository = get(),
                    connectivity = get(),
                    announcer = get(),
                    scope = this,
                    clock = get(),
                )
            val round = sender.sendWaitingNow()
            if (round == KeptScanRound.Unavailable) {
                val attempt = inputData.getInt(ATTEMPT_KEY, 0)
                enqueue(
                    context = applicationContext,
                    policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
                    attempt = attempt + 1,
                    delayMillis = unavailableWaitMillis(attempt),
                )
            }
            if (round == KeptScanRound.Offline) Result.retry() else Result.success()
        }

    companion object {
        const val UNIQUE_NAME = "kept-scan-sending"

        fun schedule(context: Context) {
            enqueue(context, ExistingWorkPolicy.KEEP, attempt = 0, delayMillis = 0L)
        }

        private fun enqueue(
            context: Context,
            policy: ExistingWorkPolicy,
            attempt: Int,
            delayMillis: Long,
        ) {
            val request =
                OneTimeWorkRequestBuilder<KeptScanWork>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(ATTEMPT_KEY to attempt))
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, policy, request)
        }
    }
}
