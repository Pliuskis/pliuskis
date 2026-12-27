package lt.setkus.pliuskis.data.integrity

import arrow.core.Either
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.aws.FakeClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.DEC_05_10_00_UTC
import lt.setkus.pliuskis.data.scan.IDENTIFIED_BODY
import lt.setkus.pliuskis.data.scan.JPEG_PHOTO
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanApiRepository
import lt.setkus.pliuskis.data.scan.testScanApiSettings

const val CHALLENGE_URL = "https://scan.example.invalid/scan/challenge"
const val SCAN_URL = "https://scan.example.invalid/scan"

class FakeIntegrityProof(
    private val answer: suspend (String) -> String? = { "tok-1" },
) : IntegrityProof {
    val hashes = mutableListOf<String>()

    override suspend fun tokenFor(requestHash: String): String? {
        hashes += requestHash
        return answer(requestHash)
    }
}

class IntegrityCall(
    val method: HttpMethod,
    val url: String,
    val body: ByteArray,
    private val headers: Map<String, String>,
) {
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}

class ChallengeBackend(
    var challenges: MutableList<String> = mutableListOf("ch-1", "ch-2"),
    var challengeStatus: Int = 200,
    var scanStatus: Int = 200,
    var scanBody: String = IDENTIFIED_BODY,
) {
    var challengeFailure: ((HttpRequestData) -> Throwable)? = null

    val clock = FakeClock(DEC_05_10_00_UTC)
    val calls = mutableListOf<IntegrityCall>()

    val challengeCalls: List<IntegrityCall> get() = calls.filter { it.url == CHALLENGE_URL }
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
                if (request.url.toString() == CHALLENGE_URL) {
                    challengeFailure?.let { throw it(request) }
                    val challenge = if (challenges.isEmpty()) "ch-x" else challenges.removeAt(0)
                    respond(
                        content = if (challengeStatus == 200) """{"challenge":"$challenge"}""" else "{}",
                        status = HttpStatusCode.fromValue(challengeStatus),
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                } else {
                    respond(
                        content = scanBody,
                        status = HttpStatusCode.fromValue(scanStatus),
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            }
        }
}

internal fun repositoryOver(
    backend: ChallengeBackend,
    integrity: IntegrityProof?,
): ScanApiRepository =
    ScanApiRepository(
        settings = testScanApiSettings(),
        http = HttpClient(backend.engine),
        tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
        now = backend.clock::now,
        integrity = integrity,
    )

internal suspend fun identifyOnce(repository: ScanApiRepository): Either<Throwable, ScanResult> =
    IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()
