package lt.setkus.pliuskis.data.appattest

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.data.scan.ScanApiRepository

internal class AppAttestWarmUp(
    private val tokenStore: TokenStore,
    private val repository: () -> ScanApiRepository,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun start() {
        job =
            scope.launch {
                var signedIn = false
                tokenStore.observe().collect { tokens ->
                    val nowSignedIn = tokens != null
                    if (nowSignedIn && !signedIn) {
                        scope.launch { runCatching { repository().prepareIntegrity() } }
                    }
                    signedIn = nowSignedIn
                }
            }
    }

    fun stop() {
        job?.cancel()
    }
}
