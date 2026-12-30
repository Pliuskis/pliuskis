package lt.setkus.pliuskis.data.scan

import io.ktor.client.HttpClient
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.isSuccess
import kotlinx.io.IOException
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.auth.AuthNetworkException
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.BadScanRequestException
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.aws.SignableRequest
import lt.setkus.pliuskis.data.aws.epochSecondsNow
import lt.setkus.pliuskis.data.aws.sigV4Headers
import lt.setkus.pliuskis.data.integrity.IntegrityBackend
import lt.setkus.pliuskis.data.integrity.IntegrityKeyInvalidException
import lt.setkus.pliuskis.data.integrity.IntegrityProof
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val SCAN_PATH = "/scan"
private const val CHALLENGE_PATH = "/scan/challenge"
private const val CHALLENGE_BODY = "{}"
private const val ATTEST_PATH = "/scan/attest"
private const val HEADER_PLATFORM = "X-Integrity-Platform"
private const val HEADER_CHALLENGE = "X-Integrity-Challenge"
private const val HEADER_KEY_ID = "X-Integrity-Key-Id"
private const val HEADER_TOKEN = "X-Integrity-Token"
private const val HEADER_PHOTO_TRAINING = "X-Photo-Training"
private const val PHOTO_TRAINING_ALLOWED = "allowed"
private const val NOT_GENUINE_ERROR = "app_not_genuine"
private const val HTTP_FORBIDDEN = 403
private const val EXECUTE_API_SERVICE = "execute-api"
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_PAYLOAD_TOO_LARGE = 413
private const val HTTP_UNSUPPORTED_MEDIA_TYPE = 415
private const val HTTP_SERVICE_UNAVAILABLE = 503

@Suppress("LongParameterList")
internal class ScanApiRepository(
    private val settings: ScanApiSettings,
    private val http: HttpClient,
    tokenStore: TokenStore,
    private val now: () -> Long = ::epochSecondsNow,
    authenticator: Authenticator? = null,
    private val integrity: IntegrityProof? = null,
    private val photoTraining: PhotoTrainingChoice? = null,
) : ScanRepository {
    private val credentials =
        ScanCredentials(
            identity = CognitoIdentityClient(settings.identityPoolId, settings.region, settings.userPoolId, http),
            tokenStore = tokenStore,
            signedInAllowed = settings.userPoolId.isNotBlank(),
            now = now,
            authenticator = authenticator,
        )

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        check(settings.isComplete) { "The scan API is not configured" }
        val photosSent = OnceCallback(onPhotosSent)
        val answer =
            reachingNetwork {
                val response = post(photos, photosSent)
                Answer(response.status.isSuccess(), response.status.value, response.bodyAsText())
            }
        photosSent()
        return try {
            answer.toScanResult()
        } catch (notGenuine: AppNotGenuineException) {
            integrity?.onNotGenuine()
            throw notGenuine
        }
    }

    internal suspend fun prepareIntegrity() {
        val proof = integrity
        if (proof != null) reachingNetwork { proof.prepare(integrityBackend) }
    }

    private val integrityBackend =
        object : IntegrityBackend {
            override suspend fun fetchChallenge(): String = this@ScanApiRepository.fetchChallenge()

            override suspend fun submitAttestation(
                keyId: String,
                challenge: String,
                attestation: String,
            ) {
                this@ScanApiRepository.submitAttestation(keyId, challenge, attestation)
            }
        }

    private suspend fun post(
        photos: List<ByteArray>,
        photosSent: OnceCallback,
    ): HttpResponse {
        val body = encodeBody(photos)
        val proof = integrity
        val send: suspend () -> HttpResponse = {
            val integrityHeaders = if (proof == null) emptyMap() else integrityHeaders(proof, body)
            signedPost(SCAN_PATH, body, integrityHeaders + photoTrainingHeaders()) {
                onUpload { sent, length -> if (length == null || sent >= length) photosSent() }
            }
        }
        return if (proof == null) send() else proof.sequenced(send)
    }

    private fun photoTrainingHeaders(): Map<String, String> =
        if (photoTraining?.allowed?.value == true) {
            mapOf(HEADER_PHOTO_TRAINING to PHOTO_TRAINING_ALLOWED)
        } else {
            emptyMap()
        }

    private suspend fun integrityHeaders(
        proof: IntegrityProof,
        body: ByteArray,
    ): Map<String, String> {
        proof.prepare(integrityBackend)
        var signed = sign(proof, body)
        if (signed.keyInvalid) {
            proof.prepare(integrityBackend)
            signed = sign(proof, body)
        }
        val headers = mutableMapOf(HEADER_PLATFORM to proof.platform, HEADER_CHALLENGE to signed.challenge)
        val keyId = proof.keyId
        if (signed.token != null) {
            headers[HEADER_TOKEN] = signed.token
            if (keyId != null) headers[HEADER_KEY_ID] = keyId
        }
        return headers
    }

    private suspend fun sign(
        proof: IntegrityProof,
        body: ByteArray,
    ): SignedChallenge {
        val challenge = fetchChallenge()
        return try {
            SignedChallenge(challenge, proof.tokenFor(requestHash(challenge, body)), keyInvalid = false)
        } catch (expectedInvalidKey: IntegrityKeyInvalidException) {
            SignedChallenge(challenge, null, keyInvalid = true)
        }
    }

    private class SignedChallenge(
        val challenge: String,
        val token: String?,
        val keyInvalid: Boolean,
    )

    private suspend fun submitAttestation(
        keyId: String,
        challenge: String,
        attestation: String,
    ) {
        val body = scanJson.encodeToString(AttestRequestJson(keyId, challenge, attestation)).encodeToByteArray()
        val response = signedPost(ATTEST_PATH, body, emptyMap()) {}
        val status = response.status.value
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw Answer(false, status, text).failure()
    }

    private suspend fun fetchChallenge(): String {
        val response = signedPost(CHALLENGE_PATH, CHALLENGE_BODY.encodeToByteArray(), emptyMap()) {}
        val status = response.status.value
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw Answer(false, status, text).failure()
        return scanJson.decodeFromString<ChallengeJson>(text).challenge
    }

    private suspend fun signedPost(
        path: String,
        body: ByteArray,
        extraHeaders: Map<String, String>,
        configure: HttpRequestBuilder.() -> Unit,
    ): HttpResponse {
        val url = Url("${settings.apiUrl.trimEnd('/')}$path")
        val host = if (url.port == url.protocol.defaultPort) url.host else "${url.host}:${url.port}"
        val headers =
            sigV4Headers(
                request = SignableRequest(method = "POST", host = host, path = url.encodedPath, body = body),
                credentials = credentials.current(),
                region = settings.region,
                service = EXECUTE_API_SERVICE,
                signingTimeEpochSeconds = now(),
            )
        return http.post(url) {
            headers.forEach { (name, value) -> header(name, value) }
            extraHeaders.forEach { (name, value) -> header(name, value) }
            setBody(ByteArrayContent(body, ContentType.Application.Json))
            configure()
        }
    }

    private suspend fun <T> reachingNetwork(request: suspend () -> T): T =
        try {
            request()
        } catch (unreachable: IOException) {
            throw ScanNetworkException(unreachable)
        } catch (unreachable: AuthNetworkException) {
            throw ScanNetworkException(unreachable)
        }

    private class Answer(
        val success: Boolean,
        val status: Int,
        val body: String,
    ) {
        fun toScanResult(): ScanResult =
            if (success) scanJson.decodeFromString<ScanResponseJson>(body).toScanResult() else throw failure()

        private fun isNotGenuine(): Boolean =
            runCatching {
                scanJson
                    .parseToJsonElement(body)
                    .jsonObject["error"]
                    ?.jsonPrimitive
                    ?.content
            }.getOrNull() == NOT_GENUINE_ERROR

        fun failure(): Exception =
            when (status) {
                HTTP_FORBIDDEN -> if (isNotGenuine()) AppNotGenuineException() else unknownStatus()
                HTTP_PAYLOAD_TOO_LARGE -> PhotoTooLargeException()
                HTTP_UNSUPPORTED_MEDIA_TYPE -> UnsupportedPhotoException()
                HTTP_SERVICE_UNAVAILABLE -> IdentificationUnavailableException()
                HTTP_BAD_REQUEST -> BadScanRequestException()
                else -> unknownStatus()
            }

        private fun unknownStatus() = IllegalStateException("The scan API answered HTTP $status")
    }

    private class OnceCallback(
        private val action: () -> Unit,
    ) : () -> Unit {
        @Volatile
        private var done = false

        override fun invoke() {
            if (!done) {
                done = true
                action()
            }
        }
    }
}

@OptIn(ExperimentalEncodingApi::class)
private fun requestHash(
    challenge: String,
    body: ByteArray,
): String = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(sha256(challenge.encodeToByteArray() + body))

@OptIn(ExperimentalEncodingApi::class)
private fun encodeBody(photos: List<ByteArray>): ByteArray =
    scanJson.encodeToString(ScanRequestJson(photos.map { PhotoJson(Base64.encode(it)) })).encodeToByteArray()
