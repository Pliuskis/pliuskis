package lt.setkus.pliuskis.data.carecard

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import kotlinx.io.IOException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.auth.AuthNetworkException
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.aws.SignableRequest
import lt.setkus.pliuskis.data.aws.epochSecondsNow
import lt.setkus.pliuskis.data.aws.sigV4Headers
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.ScanCredentials

private const val FEEDBACK_PATH = "/care-card-feedback"
private const val EXECUTE_API_SERVICE = "execute-api"
private const val HTTP_UNAVAILABLE = 503
private const val TAG = "CareCardAnswers"

@OptIn(ExperimentalSerializationApi::class)
private val careCardAnswerBodyJson =
    Json {
        explicitNulls = true
        encodeDefaults = true
    }

@Serializable
@Suppress("LongParameterList")
private class CareCardAnswerBody(
    val answerId: String,
    val speciesId: String,
    val cardVersion: String,
    val section: String,
    val helped: Boolean,
    val reasonCode: String?,
    val reason: String?,
)

private fun CareReasonCode.wireName(): String =
    when (this) {
        CareReasonCode.HARD_TO_UNDERSTAND -> "hard_to_understand"
        CareReasonCode.DOESNT_FIT_MY_HOME -> "doesnt_fit_my_home"
        CareReasonCode.SEEMS_WRONG -> "seems_wrong"
        CareReasonCode.TOO_LONG -> "too_long"
        CareReasonCode.SOMETHING_MISSING -> "something_missing"
    }

private fun CareSection.wireName(): String =
    when (this) {
        CareSection.WHAT_IT_IS -> "what_it_is"
        CareSection.WATER -> "water"
        CareSection.PLACEMENT -> "placement"
        CareSection.EASE -> "ease"
    }

private fun CareCardAnswer.toBody(): ByteArray =
    careCardAnswerBodyJson
        .encodeToString(
            CareCardAnswerBody.serializer(),
            CareCardAnswerBody(id, speciesId, cardVersion, section.wireName(), helped, reasonCode?.wireName(), reason),
        ).encodeToByteArray()

internal class CareCardAnswerApiSender(
    private val settings: ScanApiSettings,
    private val http: HttpClient,
    tokenStore: TokenStore,
    private val now: () -> Long = ::epochSecondsNow,
    authenticator: Authenticator? = null,
) : CareCardAnswerApi {
    private val credentials =
        ScanCredentials(
            identity = CognitoIdentityClient(settings.identityPoolId, settings.region, settings.userPoolId, http),
            tokenStore = tokenStore,
            signedInAllowed = settings.userPoolId.isNotBlank(),
            now = now,
            authenticator = authenticator,
        )

    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery {
        check(settings.isComplete) { "The scan API is not configured" }
        val status = statusOrNull(answer)
        return if (status == null || status == HTTP_UNAVAILABLE) {
            CareCardAnswerDelivery.RETRY_LATER
        } else {
            CareCardAnswerDelivery.SETTLED
        }
    }

    private suspend fun statusOrNull(answer: CareCardAnswer): Int? =
        try {
            post(answer).status.value
        } catch (unreachable: IOException) {
            unreachable.unreachable()
        } catch (unreachable: AuthNetworkException) {
            unreachable.unreachable()
        } catch (timeout: HttpRequestTimeoutException) {
            timeout.unreachable()
        }

    private fun Throwable.unreachable(): Int? {
        Logger.withTag(TAG).w(this) { "A care card answer could not be sent now" }
        return null
    }

    private suspend fun post(answer: CareCardAnswer): HttpResponse {
        val body = answer.toBody()
        val url = Url("${settings.apiUrl.trimEnd('/')}$FEEDBACK_PATH")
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
            setBody(ByteArrayContent(body, ContentType.Application.Json))
        }
    }
}
