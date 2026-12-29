package lt.setkus.pliuskis.data.carecard

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.auth.AuthNetworkException
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.aws.SignableRequest
import lt.setkus.pliuskis.data.aws.epochSecondsNow
import lt.setkus.pliuskis.data.aws.sigV4Headers
import lt.setkus.pliuskis.data.aws.uriEncode
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.ScanCredentials

private const val CARE_CARDS_PATH = "/care-cards/"
private const val EXECUTE_API_SERVICE = "execute-api"
private const val HTTP_OK = 200
private const val HTTP_NOT_MODIFIED = 304

internal const val CARE_CARD_TIMEOUT_MILLIS = 10_000L

internal sealed interface CareCardAnswer {
    class Changed(
        val card: CareCard,
        val body: String,
    ) : CareCardAnswer

    data object Unchanged : CareCardAnswer
}

internal class CareCardApi(
    private val settings: ScanApiSettings,
    private val http: HttpClient,
    tokenStore: TokenStore,
    private val now: () -> Long = ::epochSecondsNow,
    authenticator: Authenticator? = null,
) {
    private val credentials =
        ScanCredentials(
            identity = CognitoIdentityClient(settings.identityPoolId, settings.region, settings.userPoolId, http),
            tokenStore = tokenStore,
            signedInAllowed = settings.userPoolId.isNotBlank(),
            now = now,
            authenticator = authenticator,
        )

    suspend fun ask(
        speciesId: String,
        version: String? = null,
    ): CareCardAnswer {
        check(settings.isComplete) { "The care card API is not configured" }
        val (status, body) =
            reachingNetwork {
                val response = send(speciesId, version)
                response.status.value to response.bodyAsText()
            }
        return when {
            status == HTTP_OK -> CareCardAnswer.Changed(readCard(speciesId, body), body)
            status == HTTP_NOT_MODIFIED && version != null -> CareCardAnswer.Unchanged
            else -> throw CareCardUnavailableException(status)
        }
    }

    private fun readCard(
        speciesId: String,
        body: String,
    ): CareCard {
        val card = decodeCareCard(body)
        check(card.speciesId == speciesId) { "The care card API answered for another plant" }
        return card
    }

    private suspend fun send(
        speciesId: String,
        version: String?,
    ): HttpResponse {
        val url = Url("${settings.apiUrl.trimEnd('/')}$CARE_CARDS_PATH${uriEncode(speciesId)}")
        val host = if (url.port == url.protocol.defaultPort) url.host else "${url.host}:${url.port}"
        val headers =
            sigV4Headers(
                request = SignableRequest(method = "GET", host = host, path = url.encodedPath, body = ByteArray(0)),
                credentials = credentials.current(),
                region = settings.region,
                service = EXECUTE_API_SERVICE,
                signingTimeEpochSeconds = now(),
            )
        return http.get(url) {
            headers.forEach { (name, value) -> header(name, value) }
            if (version != null) header(HttpHeaders.IfNoneMatch, "\"$version\"")
        }
    }

    private suspend fun <T> reachingNetwork(request: suspend () -> T): T =
        try {
            request()
        } catch (unreachable: IOException) {
            throw CareCardNetworkException(unreachable)
        } catch (unreachable: AuthNetworkException) {
            throw CareCardNetworkException(unreachable)
        }
}
