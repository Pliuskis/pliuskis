package lt.setkus.pliuskis.data.carecard

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.testScanApiSettings

internal const val ANSWER_TIME_LIMIT_MILLIS = 10_000L
internal const val ANSWER_QUIET_MILLIS = 300L
private const val ANSWER_POLL_MILLIS = 10L

internal const val MONSTERA_SPECIES = "monstera-deliciosa"

@Suppress("LongParameterList")
internal fun waterAnswer(
    id: String = "3f0c9a52-7d0e-4a11-9a7e-2b1c4d5e6f70",
    section: CareSection = CareSection.WATER,
    helped: Boolean = false,
    reasonCode: CareReasonCode? = null,
    reason: String? = "Leaves went yellow",
    recordedAtMillis: Long = 1_000L,
    speciesId: String = MONSTERA_SPECIES,
    cardVersion: String = "7",
) = CareCardAnswer(
    id = id,
    speciesId = speciesId,
    cardVersion = cardVersion,
    section = section,
    helped = helped,
    reasonCode = reasonCode,
    reason = reason,
    recordedAtMillis = recordedAtMillis,
)

internal fun testAnswerApi(
    backend: FakeScanBackend,
    tokenStore: TokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
    authenticator: Authenticator? = null,
    http: HttpClient = HttpClient(backend.engine),
): CareCardAnswerApi =
    CareCardAnswerApiSender(
        settings = testScanApiSettings(),
        http = http,
        tokenStore = tokenStore,
        now = backend.clock::now,
        authenticator = authenticator,
    )

internal class SwitchableConnectivity(
    online: Boolean,
) : ScanConnectivity {
    private val state = MutableStateFlow(online)

    override val isOnline: Flow<Boolean> = state

    fun set(online: Boolean) {
        state.value = online
    }
}

internal class AnswerFlowRig(
    online: Boolean,
    val backend: FakeScanBackend = FakeScanBackend(),
    val folder: MemoryCopyFolder = MemoryCopyFolder(),
    tokens: TokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
) {
    val connectivity = SwitchableConnectivity(online)
    val store: CareCardAnswerStore = FolderCareCardAnswerStore(folder, Dispatchers.Default)
    var nowMillis = 1_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var counter = 0
    val sender =
        CareCardAnswerSender(
            store = store,
            api = testAnswerApi(backend, tokens),
            connectivity = connectivity,
            clock = ScanClock { nowMillis },
            scope = scope,
            newId = { "00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}" },
        )

    fun reopenedStore(): CareCardAnswerStore = FolderCareCardAnswerStore(folder, Dispatchers.Default)

    fun close() {
        sender.stop()
        scope.cancel()
    }
}

internal suspend fun AnswerFlowRig.use(block: suspend (AnswerFlowRig) -> Unit) {
    try {
        block(this)
    } finally {
        close()
    }
}

internal suspend fun awaitUntil(condition: suspend () -> Boolean) {
    withContext(Dispatchers.Default) {
        withTimeout(ANSWER_TIME_LIMIT_MILLIS) {
            while (!condition()) delay(ANSWER_POLL_MILLIS)
        }
    }
}

internal suspend fun stayQuiet() {
    withContext(Dispatchers.Default) { delay(ANSWER_QUIET_MILLIS) }
}
