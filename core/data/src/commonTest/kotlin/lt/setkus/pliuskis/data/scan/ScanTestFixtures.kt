package lt.setkus.pliuskis.data.scan

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.FakeClock
import lt.setkus.pliuskis.data.aws.ONE_HOUR
import lt.setkus.pliuskis.data.aws.hmacSha256

const val SCAN_API_URL = "https://scan.example.invalid"
const val SCAN_REGION = "eu-north-1"
const val SCAN_IDENTITY_POOL_ID = "eu-north-1:00000000-0000-4000-8000-0000000scan1"
const val SCAN_USER_POOL_ID = "eu-north-1_POOL"
const val SCAN_ID_TOKEN = "IDTOKEN"

const val SIGNED_IN_LOGIN_PROVIDER = "cognito-idp.eu-north-1.amazonaws.com/eu-north-1_POOL"

const val GUEST_IDENTITY = "eu-north-1:9a9a9a9a-0000-4000-8000-00000000gst1"

const val SIGNED_IN_IDENTITY = "eu-north-1:5b5b5b5b-0000-4000-8000-00000000usr1"

const val GUEST_ACCESS_KEY_ID = "AKIDGUEST"
const val GUEST_SESSION_TOKEN = "GUESTSESSIONTOKEN"
const val SIGNED_IN_ACCESS_KEY_ID = "AKIDSIGNEDIN"
const val SIGNED_IN_SESSION_TOKEN = "SIGNEDINSESSIONTOKEN"
const val TEST_SCAN_SECRET_KEY = "wJalrXUtnFEMI/K7MDENG+bPxRfiCYEXAMPLEKEY"

const val DEC_05_10_00_UTC = 1_796_464_800L

val JPEG_PHOTO: ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

val IDENTIFIED_BODY =
    """
    {
      "scanId": "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
      "outcome": "identified",
      "provider": "plant_id",
      "reranked": true,
      "candidates": [
        {
          "speciesId": "monstera-deliciosa",
          "latinName": "Monstera deliciosa",
          "commonName": "Monstera",
          "otherCommonNames": ["Swiss cheese plant"],
          "score": 0.92,
          "gardenPlant": false,
          "referencePhotos": ["https://example.invalid/m1.jpg", "https://example.invalid/m2.jpg", "https://example.invalid/m3.jpg"]
        },
        {
          "speciesId": "rhaphidophora-tetrasperma",
          "latinName": "Rhaphidophora tetrasperma",
          "commonName": "Mini monstera",
          "otherCommonNames": [],
          "score": 0.04,
          "gardenPlant": false,
          "referencePhotos": ["https://example.invalid/r1.jpg"]
        },
        {
          "speciesId": "thaumatophyllum-bipinnatifidum",
          "latinName": "Thaumatophyllum bipinnatifidum",
          "commonName": "Split-leaf philodendron",
          "otherCommonNames": [],
          "score": 0.02,
          "gardenPlant": false,
          "referencePhotos": []
        }
      ]
    }
    """.trimIndent()

val NULL_COMMON_NAME_BODY =
    """
    {
      "scanId": "0b0b0b0b-1111-4222-8333-444455556666",
      "outcome": "identified",
      "provider": "plant_id",
      "reranked": false,
      "candidates": [
        {
          "speciesId": "thaumatophyllum-bipinnatifidum",
          "latinName": "Thaumatophyllum bipinnatifidum",
          "commonName": null,
          "otherCommonNames": [],
          "score": 0.81,
          "gardenPlant": false,
          "referencePhotos": []
        }
      ]
    }
    """.trimIndent()

val NO_PLANT_BODY =
    """
    {"scanId":"1c1c1c1c-2222-4333-8444-555566667777","outcome":"no_plant","provider":"plant_id","reranked":false,"candidates":[]}
    """.trimIndent()

class ScanAnswer(
    val status: Int,
    val body: String,
)

class IdentityPoolCall(
    val action: String,
    val body: JsonObject,
) {
    val logins: Map<String, String>?
        get() = body["Logins"]?.jsonObject?.mapValues { (_, value) -> value.jsonPrimitive.content }

    val identityId: String?
        get() = body["IdentityId"]?.jsonPrimitive?.content

    val identityPoolId: String?
        get() = body["IdentityPoolId"]?.jsonPrimitive?.content
}

class RecordedScanRequest(
    val method: HttpMethod,
    val url: Url,
    private val headers: Headers,
    private val contentTypeValue: String?,
    val body: ByteArray,
) {
    val contentType: ContentType? get() = contentTypeValue?.let(ContentType::parse)

    fun header(name: String): String? =
        when (name.lowercase()) {
            "content-type" -> contentTypeValue
            "content-length" -> headers[HttpHeaders.ContentLength] ?: body.size.toString()
            "host" -> headers[HttpHeaders.Host] ?: hostHeader()
            else -> headers.getAll(name)?.joinToString(",")
        }

    private fun hostHeader(): String = if (url.port == url.protocol.defaultPort) url.host else "${url.host}:${url.port}"
}

class FakeCredentials(
    val accessKeyId: String,
    val secretKey: String,
    val sessionToken: String,
)

class FakeScanBackend(
    val clock: FakeClock = FakeClock(DEC_05_10_00_UTC),
    var scanAnswer: ScanAnswer = ScanAnswer(200, IDENTIFIED_BODY),
    var fixedCredentials: FakeCredentials? = null,
    var credentialsLifetimeSeconds: Long = ONE_HOUR,
) {
    var scanFailure: ((HttpRequestData) -> Throwable)? = null
    var poolFailure: ((HttpRequestData) -> Throwable)? = null

    val poolCalls = mutableListOf<IdentityPoolCall>()
    val scanRequests = mutableListOf<RecordedScanRequest>()

    val getIdCalls: List<IdentityPoolCall> get() = poolCalls.filter { it.action == "GetId" }
    val getCredentialsCalls: List<IdentityPoolCall>
        get() = poolCalls.filter { it.action == "GetCredentialsForIdentity" }

    private val handler: MockRequestHandler = { request ->
        if (request.url.host.startsWith("cognito-identity.")) {
            poolFailure?.let { throw it(request) }
            val action = request.headers["X-Amz-Target"].orEmpty().substringAfterLast('.')
            val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
            val call = IdentityPoolCall(action, body)
            poolCalls += call
            respond(content = poolAnswer(call), status = HttpStatusCode.OK, headers = amzJson)
        } else {
            scanRequests +=
                RecordedScanRequest(
                    method = request.method,
                    url = request.url,
                    headers = request.headers,
                    contentTypeValue = request.headers[HttpHeaders.ContentType] ?: request.body.contentType?.toString(),
                    body = request.body.toByteArray(),
                )
            scanFailure?.let { throw it(request) }
            respond(
                content = scanAnswer.body,
                status = HttpStatusCode.fromValue(scanAnswer.status),
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
    }

    val engine = MockEngine(handler)

    private fun poolAnswer(call: IdentityPoolCall): String {
        val signedIn = call.logins != null
        return if (call.action == "GetId") {
            """{"IdentityId":"${if (signedIn) SIGNED_IN_IDENTITY else GUEST_IDENTITY}"}"""
        } else {
            val credentials =
                fixedCredentials ?: if (signedIn) {
                    FakeCredentials(SIGNED_IN_ACCESS_KEY_ID, TEST_SCAN_SECRET_KEY, SIGNED_IN_SESSION_TOKEN)
                } else {
                    FakeCredentials(GUEST_ACCESS_KEY_ID, TEST_SCAN_SECRET_KEY, GUEST_SESSION_TOKEN)
                }
            val expiration = clock.now() + credentialsLifetimeSeconds
            """{"IdentityId":"${call.identityId}","Credentials":{"AccessKeyId":"${credentials.accessKeyId}",""" +
                """"SecretKey":"${credentials.secretKey}","SessionToken":"${credentials.sessionToken}",""" +
                """"Expiration":$expiration}}"""
        }
    }

    private companion object {
        val amzJson = headersOf(HttpHeaders.ContentType, "application/x-amz-json-1.1")
    }
}

fun testScanApiSettings(): ScanApiSettings =
    ScanApiSettings(
        apiUrl = SCAN_API_URL,
        region = SCAN_REGION,
        identityPoolId = SCAN_IDENTITY_POOL_ID,
        userPoolId = SCAN_USER_POOL_ID,
    )

fun testScanRepository(
    backend: FakeScanBackend,
    tokenStore: TokenStore,
    settings: ScanApiSettings = testScanApiSettings(),
): ScanRepository =
    ScanApiRepository(
        settings = settings,
        http = HttpClient(backend.engine),
        tokenStore = tokenStore,
        now = backend.clock::now,
    )

class SigV4Authorization(
    val credential: String,
    val signedHeaders: List<String>,
    val signature: String,
)

private val authorizationPattern =
    Regex("""^AWS4-HMAC-SHA256 Credential=([^,\s]+), SignedHeaders=([^,\s]+), Signature=([0-9a-f]{64})$""")

fun parseSigV4Authorization(value: String?): SigV4Authorization? =
    value?.let(authorizationPattern::find)?.destructured?.let { (credential, signedHeaders, signature) ->
        SigV4Authorization(credential, signedHeaders.split(';'), signature)
    }

@Suppress("LongParameterList")
fun referenceSigV4Signature(
    request: RecordedScanRequest,
    signedHeaders: List<String>,
    secretKey: String,
    region: String,
    service: String,
    amzDate: String,
): String {
    val canonicalHeaders =
        signedHeaders.joinToString("") { name ->
            val value = checkNotNull(request.header(name)) { "The request has no '$name' header, but it is signed" }
            "$name:${value.trim().replace(Regex("\\s+"), " ")}\n"
        }
    val canonicalQuery =
        request.url.encodedQuery
            .split('&')
            .filter(String::isNotEmpty)
            .sorted()
            .joinToString("&")
    val canonicalRequest =
        listOf(
            request.method.value,
            request.url.encodedPath.ifEmpty { "/" },
            canonicalQuery,
            canonicalHeaders,
            signedHeaders.joinToString(";"),
            sha256(request.body).hex(),
        ).joinToString("\n")
    val date = amzDate.take(8)
    val scope = "$date/$region/$service/aws4_request"
    val stringToSign =
        listOf(
            "AWS4-HMAC-SHA256",
            amzDate,
            scope,
            sha256(canonicalRequest.encodeToByteArray()).hex(),
        ).joinToString("\n")
    val signingKey =
        listOf(date, region, service, "aws4_request")
            .fold("AWS4$secretKey".encodeToByteArray()) { key, part -> hmacSha256(key, part.encodeToByteArray()) }
    return hmacSha256(signingKey, stringToSign.encodeToByteArray()).hex()
}

private fun ByteArray.hex(): String = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
