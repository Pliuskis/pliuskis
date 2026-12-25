package lt.setkus.pliuskis.data.appattest

import arrow.core.Either
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.FakeClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.IntegrityCall
import lt.setkus.pliuskis.data.integrity.SCAN_URL
import lt.setkus.pliuskis.data.scan.DEC_05_10_00_UTC
import lt.setkus.pliuskis.data.scan.IDENTIFIED_BODY
import lt.setkus.pliuskis.data.scan.JPEG_PHOTO
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanApiRepository
import lt.setkus.pliuskis.data.scan.testScanApiSettings
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

const val ATTEST_URL = "https://scan.example.invalid/scan/attest"

val ATTESTATION_BYTES: ByteArray = byteArrayOf(1, 2, 3)
val ASSERTION_BYTES: ByteArray = byteArrayOf(9, 8, 7)

const val ATTESTATION_BASE64 = "AQID"
const val ASSERTION_BASE64 = "CQgH"

class HashedAppAttestCall(
    val keyId: String,
    val clientDataHash: ByteArray,
)

class EventLog {
    private val recorded = MutableStateFlow(emptyList<String>())

    val events: List<String> get() = recorded.value

    fun record(event: String) {
        recorded.update { it + event }
    }
}

internal class FakeAppAttestService(
    override val isSupported: Boolean = true,
    private val existingKeys: Int = 0,
    private val log: EventLog? = null,
) : AppAttestService {
    val generatedKeyIds = mutableListOf<String>()
    val attestations = mutableListOf<HashedAppAttestCall>()
    val assertions = mutableListOf<HashedAppAttestCall>()

    var generateKeyFailure: (() -> Throwable?)? = null
    var attestFailure: ((String) -> Throwable?)? = null
    var assertionFailure: ((String) -> Throwable?)? = null

    override suspend fun generateKey(): String {
        generateKeyFailure?.invoke()?.let { throw it }
        val keyId = "key-${existingKeys + generatedKeyIds.size + 1}"
        generatedKeyIds += keyId
        return keyId
    }

    override suspend fun attestKey(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray {
        attestations += HashedAppAttestCall(keyId, clientDataHash)
        attestFailure?.invoke(keyId)?.let { throw it }
        return ATTESTATION_BYTES
    }

    override suspend fun generateAssertion(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray {
        log?.record("assertion")
        assertions += HashedAppAttestCall(keyId, clientDataHash)
        assertionFailure?.invoke(keyId)?.let { throw it }
        return ASSERTION_BYTES
    }
}

internal fun dcError(code: Long): DeviceCheckException = DeviceCheckException(DC_ERROR_DOMAIN, code)

const val DC_ERROR_DOMAIN = "DCErrorDomain"
const val DC_UNKNOWN_SYSTEM_FAILURE = 0L
const val DC_FEATURE_UNSUPPORTED = 1L
const val DC_INVALID_INPUT = 2L
const val DC_INVALID_KEY = 3L
const val DC_SERVER_UNAVAILABLE = 4L

internal class InMemoryAppAttestKeyStore(
    initial: AppAttestKey? = null,
) : AppAttestKeyStore {
    var stored: AppAttestKey? = initial

    override fun read(): AppAttestKey? = stored

    override fun write(key: AppAttestKey) {
        stored = key
    }

    override fun clear() {
        stored = null
    }
}

const val NOT_GENUINE_BODY = """{"error":"app_not_genuine"}"""

class AppAttestBackend(
    val log: EventLog = EventLog(),
) {
    val clock = FakeClock(DEC_05_10_00_UTC)
    val calls = mutableListOf<IntegrityCall>()
    val attestReceived = CompletableDeferred<Unit>()
    var attestGate: CompletableDeferred<Unit>? = null
    var attestStatus: Int = HttpStatusCode.NoContent.value
    var attestBody: String = ""
    var attestFailure: ((HttpRequestData) -> Throwable)? = null
    var scanStatus: Int = HttpStatusCode.OK.value
    var scanBody: String = IDENTIFIED_BODY
    var firstScanGate: CompletableDeferred<Unit>? = null
    val firstScanReceived = CompletableDeferred<Unit>()

    private var scansReceived = 0

    private var issuedChallenges = 0

    val challengeCalls: List<IntegrityCall> get() = calls.filter { it.url == CHALLENGE_URL }
    val attestCalls: List<IntegrityCall> get() = calls.filter { it.url == ATTEST_URL }
    val scanCalls: List<IntegrityCall> get() = calls.filter { it.url == SCAN_URL }

    val engine =
        MockEngine { request ->
            if (request.url.host.startsWith("cognito-identity.")) {
                val action = request.headers["X-Amz-Target"].orEmpty().substringAfterLast('.')
                val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                val identity = "eu-north-1:5b5b5b5b-0000-4000-8000-00000000usr1"
                val content =
                    if (action == "GetId") {
                        """{"IdentityId":"$identity"}"""
                    } else {
                        """{"IdentityId":"${body["IdentityId"]?.jsonPrimitive?.content}","Credentials":""" +
                            """{"AccessKeyId":"AKIDSIGNEDIN",""" +
                            """"SecretKey":"wJalrXUtnFEMI/K7MDENG+bPxRfiCYEXAMPLEKEY",""" +
                            """"SessionToken":"SIGNEDINSESSIONTOKEN","Expiration":${clock.now() + 3600}}}"""
                    }
                respond(content, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/x-amz-json-1.1"))
            } else {
                calls +=
                    IntegrityCall(
                        method = request.method,
                        url = request.url.toString(),
                        body = request.body.toByteArray(),
                        headers =
                            request.headers.entries().associate { (name, values) ->
                                name to
                                    values.joinToString(",")
                            },
                    )
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when (request.url.toString()) {
                    CHALLENGE_URL -> {
                        issuedChallenges += 1
                        respond("""{"challenge":"ch-$issuedChallenges"}""", HttpStatusCode.OK, json)
                    }

                    ATTEST_URL -> {
                        attestReceived.complete(Unit)
                        attestFailure?.let { throw it(request) }
                        attestGate?.await()
                        respond(attestBody, HttpStatusCode.fromValue(attestStatus), json)
                    }

                    else -> {
                        log.record("scan-received")
                        scansReceived += 1
                        if (scansReceived == 1) {
                            firstScanReceived.complete(Unit)
                            firstScanGate?.await()
                        }
                        respond(scanBody, HttpStatusCode.fromValue(scanStatus), json)
                    }
                }
            }
        }
}

internal fun appAttestRepository(
    backend: AppAttestBackend,
    service: AppAttestService,
    keyStore: AppAttestKeyStore,
): ScanApiRepository =
    ScanApiRepository(
        settings = testScanApiSettings(),
        http = HttpClient(backend.engine),
        tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
        now = backend.clock::now,
        integrity = IosAppAttestProof(service, keyStore),
    )

internal suspend fun identifyOutcome(
    repository: ScanApiRepository,
    photo: ByteArray = JPEG_PHOTO,
): Either<Throwable, ScanResult> = IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(photo))).first()

internal suspend fun identifyPhoto(
    repository: ScanApiRepository,
    photo: ByteArray = JPEG_PHOTO,
): ScanResult? = IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(photo))).first().getOrNull()

@OptIn(ExperimentalEncodingApi::class)
fun base64Url(bytes: ByteArray): String = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

fun sha256Of(
    challenge: String,
    body: ByteArray = ByteArray(0),
): ByteArray = sha256(challenge.encodeToByteArray() + body)
