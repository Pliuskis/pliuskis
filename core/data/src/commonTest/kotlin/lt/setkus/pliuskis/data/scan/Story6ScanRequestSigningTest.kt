package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.data.aws.FakeClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private const val AC40_ACCESS_KEY_ID = "AKIDEXAMPLE"
private const val AC40_SESSION_TOKEN = "SESSIONTOKEN"

private suspend fun sendAc40Scan(): RecordedScanRequest {
    val backend =
        FakeScanBackend(
            clock = FakeClock(DEC_05_10_00_UTC),
            fixedCredentials = FakeCredentials(AC40_ACCESS_KEY_ID, TEST_SCAN_SECRET_KEY, AC40_SESSION_TOKEN),
        )
    val repository = testScanRepository(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))
    IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()
    backend.scanRequests.size shouldBe 1
    return backend.scanRequests.single()
}

class Story6ScanRequestSigningTest :
    FunSpec({
        test("testStory6_scanRequestIsPostOfBase64PhotosAsJson") {
            runTest {
                val request = sendAc40Scan()

                request.method shouldBe HttpMethod.Post
                request.url.toString() shouldBe "https://scan.example.invalid/scan"
                request.contentType?.withoutParameters() shouldBe ContentType.Application.Json
                Json.parseToJsonElement(request.body.decodeToString()) shouldBe
                    Json.parseToJsonElement("""{"photos":[{"data":"/9j/4A=="}]}""")
            }
        }

        test("testStory6_scanRequestCarriesSigV4HeadersForExecuteApi") {
            runTest {
                val request = sendAc40Scan()

                request.header("X-Amz-Date") shouldBe "20261205T100000Z"
                request.header("X-Amz-Security-Token") shouldBe AC40_SESSION_TOKEN
                val authorization = parseSigV4Authorization(request.header("Authorization")).shouldNotBeNull()
                authorization.credential shouldBe "AKIDEXAMPLE/20261205/eu-north-1/execute-api/aws4_request"
                authorization.signedHeaders shouldContain "host"
                authorization.signedHeaders shouldBe authorization.signedHeaders.sorted()
            }
        }

        test("testStory6_signatureEqualsTheIndependentReferenceSigner") {
            runTest {
                val request = sendAc40Scan()
                val authorization = parseSigV4Authorization(request.header("Authorization")).shouldNotBeNull()

                val reference =
                    referenceSigV4Signature(
                        request = request,
                        signedHeaders = authorization.signedHeaders,
                        secretKey = TEST_SCAN_SECRET_KEY,
                        region = SCAN_REGION,
                        service = "execute-api",
                        amzDate = "20261205T100000Z",
                    )

                authorization.signature shouldBe reference
            }
        }
    })
