package lt.setkus.pliuskis.data.aws

import lt.setkus.pliuskis.data.auth.sha256
import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

internal const val IOT_SIGNING_SERVICE = "iotdevicegateway"

private const val ALGORITHM = "AWS4-HMAC-SHA256"
private const val PATH = "/mqtt"
private const val SIGNED_HEADERS = "host"
private const val TERMINATOR = "aws4_request"
private const val SECONDS_PER_DAY = 86_400L
private const val SECONDS_PER_HOUR = 3_600L
private const val SECONDS_PER_MINUTE = 60L
private const val BYTE_MASK = 0xFF
private const val HEX_RADIX = 16
private const val HEX_DIGITS_PER_BYTE = 2
private const val YEAR_DIGITS = 4
private const val TWO_DIGITS = 2

@OptIn(ExperimentalObjCName::class)
@ObjCName("SecurityTokenPlacement", exact = true)
enum class SecurityTokenPlacement {
    SIGNED,

    APPENDED,
}

internal fun signAwsIotWebSocketUrl(
    credentials: AwsCredentials,
    endpoint: String,
    region: String,
    signingTimeEpochSeconds: Long,
    tokenPlacement: SecurityTokenPlacement,
): String {
    val host = endpoint.lowercase()
    val time = SigningTime(signingTimeEpochSeconds)
    val scope = "${time.date}/$region/$IOT_SIGNING_SERVICE/$TERMINATOR"
    val signedQuery =
        buildList {
            add("X-Amz-Algorithm" to ALGORITHM)
            add("X-Amz-Credential" to "${credentials.accessKeyId}/$scope")
            add("X-Amz-Date" to time.dateTime)
            add("X-Amz-SignedHeaders" to SIGNED_HEADERS)
            if (tokenPlacement == SecurityTokenPlacement.SIGNED) add("X-Amz-Security-Token" to credentials.sessionToken)
        }
    val canonicalQuery = canonicalQuery(signedQuery)
    val canonicalRequest =
        listOf(
            "GET",
            PATH,
            canonicalQuery,
            "host:$host\n",
            SIGNED_HEADERS,
            sha256(ByteArray(0)).toHex(),
        ).joinToString("\n")
    val stringToSign =
        listOf(
            ALGORITHM,
            time.dateTime,
            scope,
            sha256(canonicalRequest.encodeToByteArray()).toHex(),
        ).joinToString("\n")
    val signingKey = sigV4SigningKey(credentials.secretAccessKey, time.date, region, IOT_SIGNING_SERVICE)
    val signature = hmacSha256(signingKey, stringToSign.utf8()).toHex()
    val appendedToken =
        if (tokenPlacement == SecurityTokenPlacement.APPENDED) {
            "&X-Amz-Security-Token=${uriEncode(credentials.sessionToken)}"
        } else {
            ""
        }
    return "wss://$host$PATH?$canonicalQuery&X-Amz-Signature=$signature$appendedToken"
}

internal fun sigV4SigningKey(
    secretAccessKey: String,
    date: String,
    region: String,
    service: String,
): ByteArray =
    listOf(date, region, service, TERMINATOR)
        .fold("AWS4$secretAccessKey".utf8()) { key, part -> hmacSha256(key, part.utf8()) }

private fun canonicalQuery(parameters: List<Pair<String, String>>): String =
    parameters
        .map { (key, value) -> uriEncode(key) to uriEncode(value) }
        .sortedBy { it.first }
        .joinToString("&") { (key, value) -> "$key=$value" }

internal fun uriEncode(value: String): String =
    buildString {
        value.utf8().forEach { byte ->
            val char = (byte.toInt() and BYTE_MASK).toChar()
            if (char.isUnreserved()) append(char) else append('%').append(byte.toHexByte().uppercase())
        }
    }

private fun Char.isUnreserved(): Boolean =
    this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this == '-' || this == '_' || this == '.' || this == '~'

private fun String.utf8(): ByteArray = encodeToByteArray()

internal fun ByteArray.toHex(): String = joinToString("") { it.toHexByte() }

private fun Byte.toHexByte(): String = (toInt() and BYTE_MASK).toString(HEX_RADIX).padStart(HEX_DIGITS_PER_BYTE, '0')

internal class SigningTime(
    epochSeconds: Long,
) {
    val date: String
    val dateTime: String

    init {
        val days = epochSeconds.floorDiv(SECONDS_PER_DAY)
        val secondOfDay = epochSeconds.mod(SECONDS_PER_DAY)
        val (year, month, day) = civilFromDays(days)
        date = "${year.pad(YEAR_DIGITS)}${month.pad(TWO_DIGITS)}${day.pad(TWO_DIGITS)}"
        val hour = secondOfDay / SECONDS_PER_HOUR
        val minute = secondOfDay % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val second = secondOfDay % SECONDS_PER_MINUTE
        dateTime = "${date}T${hour.pad(TWO_DIGITS)}${minute.pad(TWO_DIGITS)}${second.pad(TWO_DIGITS)}Z"
    }

    private fun Long.pad(width: Int): String = toString().padStart(width, '0')

    @Suppress("MagicNumber")
    private fun civilFromDays(daysSinceEpoch: Long): Triple<Long, Long, Long> {
        val z = daysSinceEpoch + 719_468
        val era = (if (z >= 0) z else z - 146_096) / 146_097
        val dayOfEra = z - era * 146_097
        val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val monthIndex = (5 * dayOfYear + 2) / 153
        val day = dayOfYear - (153 * monthIndex + 2) / 5 + 1
        val month = if (monthIndex < 10) monthIndex + 3 else monthIndex - 9
        val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0
        return Triple(year, month, day)
    }
}
