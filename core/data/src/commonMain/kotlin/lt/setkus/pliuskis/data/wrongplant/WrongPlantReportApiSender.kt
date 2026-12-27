package lt.setkus.pliuskis.data.wrongplant

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.isSuccess
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.auth.AuthNetworkException
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient
import lt.setkus.pliuskis.data.aws.SignableRequest
import lt.setkus.pliuskis.data.aws.epochSecondsNow
import lt.setkus.pliuskis.data.aws.sigV4Headers
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.ScanCredentials

private const val REPORT_PATH = "/wrong-plant-reports"
private const val EXECUTE_API_SERVICE = "execute-api"

internal class WrongPlantReportRejectedException(
    status: Int,
) : Exception("The wrong-plant report API answered HTTP $status")

internal class WrongPlantReportApiSender(
    private val settings: ScanApiSettings,
    private val http: HttpClient,
    tokenStore: TokenStore,
    private val now: () -> Long = ::epochSecondsNow,
    authenticator: Authenticator? = null,
) : WrongPlantReportSender {
    private val credentials =
        ScanCredentials(
            identity = CognitoIdentityClient(settings.identityPoolId, settings.region, settings.userPoolId, http),
            tokenStore = tokenStore,
            signedInAllowed = settings.userPoolId.isNotBlank(),
            now = now,
            authenticator = authenticator,
        )

    override suspend fun send(report: WrongPlantReport) {
        check(settings.isComplete) { "The scan API is not configured" }
        val response = reachingNetwork { post(report) }
        if (!response.status.isSuccess()) throw WrongPlantReportRejectedException(response.status.value)
    }

    private suspend fun post(report: WrongPlantReport): HttpResponse {
        val body = wrongPlantJson.encodeToString(report.toJson()).encodeToByteArray()
        val url = Url("${settings.apiUrl.trimEnd('/')}$REPORT_PATH")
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

    private suspend fun <T> reachingNetwork(request: suspend () -> T): T =
        try {
            request()
        } catch (unreachable: IOException) {
            throw ScanNetworkException(unreachable)
        } catch (unreachable: AuthNetworkException) {
            throw ScanNetworkException(unreachable)
        } catch (timeout: HttpRequestTimeoutException) {
            throw ScanNetworkException(timeout)
        }
}
