package lt.setkus.pliuskis.data.carecard

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.data.aws.FakeClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.ONE_HOUR
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanApiSettings
import lt.setkus.pliuskis.data.scan.testScanApiSettings

const val MONSTERA_ID = "monstera-deliciosa"
const val CARD_ACCESS_KEY_ID = "AKIDEXAMPLE"
const val CARD_SECRET = "EXAMPLESECRET"
const val CARD_SESSION_TOKEN = "EXAMPLETOKEN"
const val DEC_19_12_00_UTC = 1_797_681_600L

private const val GENERAL_FIELD = """{"status":"general"}"""

fun sourced(text: String): String = """{"status":"sourced","text":"$text"}"""

fun monsteraBody(
    version: String = "3-aaaaaaaaaaaa",
    cats: String = "toxic",
    whatItIs: String = sourced("A climbing plant with split leaves."),
    water: String = WATER_WITH_BOTH,
    ease: String = """{"status":"sourced","level":"easy","text":"Forgives a missed watering."}""",
): String =
    """
    {
      "speciesId": "monstera-deliciosa", "version": "$version", "advice": "species", "cardId": "monstera-deliciosa",
      "latinName": "Monstera deliciosa", "draftedBy": "ai", "language": "en",
      "toxicity": {"cats": "$cats", "dogs": "toxic", "children": "unknown", "appliesTo": "species",
        "source": {"title": "Monstera", "publisher": "NC State Extension", "url": "https://example.invalid/tox",
          "importedOn": "2026-12-18"}},
      "names": {"status": "sourced", "commonNames": ["Monstera", "Swiss cheese plant"]},
      "glance": {"whatItIs": $whatItIs, "water": $water,
        "placement": ${sourced("Bright light, no midday sun.")}, "ease": $ease},
      "detail": {"humidity": ${sourced("Likes humid air.")}, "temperature": ${sourced("Keep above 15 °C.")},
        "feeding": ${sourced("Feed once a month.")}, "repotting": ${sourced("Repot every 2 years.")},
        "soil": ${sourced("Airy mix.")}},
      "deep": {"seasons": ${sourced("Water less in winter.")},
        "symptoms": {"status": "sourced", "items": [{"symptom": "Yellow leaves", "fix": "Water less."},
          {"symptom": "Brown tips", "fix": "Mist the air."}]},
        "propagation": ${sourced("Root a stem cutting.")}, "size": ${sourced("Up to 2 m.")}},
      "sources": [{"title": "Monstera deliciosa", "publisher": "Example Garden", "url": "https://example.invalid/a"},
        {"title": "Split leaves", "publisher": "Example Extension", "url": "https://example.invalid/b"}]
    }
    """.trimIndent()

const val WATER_WITH_BOTH = """{"status":"sourced","text":"Water when the top 3 cm are dry.","checkDepthCm":3,
    "days":{"summer":{"min":7,"max":10},"winter":{"min":14,"max":21}}}"""

fun generalBody(
    speciesId: String,
    version: String = "0-bbbbbbbbbbbb",
): String =
    """
    {
      "speciesId": "$speciesId", "version": "$version", "advice": "general", "cardId": null, "latinName": null,
      "draftedBy": null, "language": "en",
      "toxicity": {"cats": "unknown", "dogs": "unknown", "children": "unknown", "appliesTo": "none", "source": null},
      "names": $GENERAL_FIELD,
      "glance": {"whatItIs": $GENERAL_FIELD, "water": $GENERAL_FIELD, "placement": $GENERAL_FIELD,
        "ease": $GENERAL_FIELD},
      "detail": {"humidity": $GENERAL_FIELD, "temperature": $GENERAL_FIELD, "feeding": $GENERAL_FIELD,
        "repotting": $GENERAL_FIELD, "soil": $GENERAL_FIELD},
      "deep": {"seasons": $GENERAL_FIELD, "symptoms": $GENERAL_FIELD, "propagation": $GENERAL_FIELD,
        "size": $GENERAL_FIELD},
      "sources": []
    }
    """.trimIndent()

class CardAnswer(
    val status: Int,
    val body: String = "",
)

class FakeCareCardBackend(
    var answer: suspend (HttpRequestData) -> CardAnswer = { CardAnswer(200, monsteraBody()) },
) {
    val clock = FakeClock(DEC_19_12_00_UTC)
    val requests = mutableListOf<HttpRequestData>()
    val bodySizes = mutableListOf<Int>()
    var poolCalls = 0
        private set
    var poolFailure: Throwable? = null

    val engine =
        MockEngine { request ->
            if (request.url.host.startsWith("cognito-identity.")) {
                poolCalls += 1
                poolFailure?.let { throw it }
                val getId = request.headers["X-Amz-Target"].orEmpty().endsWith("GetId")
                respond(if (getId) IDENTITY else credentials(), HttpStatusCode.OK, headersOf())
            } else {
                requests += request
                bodySizes += request.body.toByteArray().size
                val reply = answer(request)
                respond(
                    content = reply.body,
                    status = HttpStatusCode.fromValue(reply.status),
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }

    private fun credentials() =
        """{"IdentityId":"id","Credentials":{"AccessKeyId":"$CARD_ACCESS_KEY_ID",""" +
            """"SecretKey":"$CARD_SECRET","SessionToken":"$CARD_SESSION_TOKEN",""" +
            """"Expiration":${clock.now() + ONE_HOUR}}}"""

    private companion object {
        const val IDENTITY = """{"IdentityId":"id"}"""
    }
}

internal fun careCardApi(
    backend: FakeCareCardBackend,
    tokenStore: TokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
    settings: ScanApiSettings = testScanApiSettings(),
    http: HttpClient = HttpClient(backend.engine),
    authenticator: Authenticator? = null,
): CareCardApi = CareCardApi(settings, http, tokenStore, backend.clock::now, authenticator)
