package lt.setkus.pliuskis.data.aws

import lt.setkus.pliuskis.data.auth.sha256

private const val ALGORITHM = "AWS4-HMAC-SHA256"
private const val TERMINATOR = "aws4_request"
private const val SIGNED_HEADERS = "host;x-amz-date;x-amz-security-token"

internal const val AMZ_DATE_HEADER = "X-Amz-Date"

internal const val AMZ_SECURITY_TOKEN_HEADER = "X-Amz-Security-Token"

internal const val AUTHORIZATION_HEADER = "Authorization"

internal class SignableRequest(
    val method: String,
    val host: String,
    val path: String,
    val body: ByteArray,
)

internal fun sigV4Headers(
    request: SignableRequest,
    credentials: AwsCredentials,
    region: String,
    service: String,
    signingTimeEpochSeconds: Long,
): Map<String, String> {
    val time = SigningTime(signingTimeEpochSeconds)
    val scope = "${time.date}/$region/$service/$TERMINATOR"
    val canonicalHeaders =
        "host:${request.host}\n" +
            "x-amz-date:${time.dateTime}\n" +
            "x-amz-security-token:${credentials.sessionToken}\n"
    val canonicalRequest =
        listOf(
            request.method,
            request.path.ifEmpty { "/" }.replace("%", "%25"),
            "",
            canonicalHeaders,
            SIGNED_HEADERS,
            sha256(request.body).toHex(),
        ).joinToString("\n")
    val stringToSign =
        listOf(
            ALGORITHM,
            time.dateTime,
            scope,
            sha256(canonicalRequest.encodeToByteArray()).toHex(),
        ).joinToString("\n")
    val signingKey = sigV4SigningKey(credentials.secretAccessKey, time.date, region, service)
    val signature = hmacSha256(signingKey, stringToSign.encodeToByteArray()).toHex()
    val authorization =
        "$ALGORITHM Credential=${credentials.accessKeyId}/$scope, SignedHeaders=$SIGNED_HEADERS, Signature=$signature"
    return mapOf(
        AMZ_DATE_HEADER to time.dateTime,
        AMZ_SECURITY_TOKEN_HEADER to credentials.sessionToken,
        AUTHORIZATION_HEADER to authorization,
    )
}
