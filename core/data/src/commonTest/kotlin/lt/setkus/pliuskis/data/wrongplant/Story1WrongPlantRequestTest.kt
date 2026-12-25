package lt.setkus.pliuskis.data.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanAnswer
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val RECEIVED = """{"status":"received"}"""

@OptIn(ExperimentalEncodingApi::class)
class Story1WrongPlantRequestTest :
    FunSpec({
        test("testStory1_reportWithoutCorrectionIsASignedJsonPostToTheReportRoute") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))
                val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                outcomes.size shouldBe 1
                outcomes.single().isRight() shouldBe true
                val request = backend.scanRequests.single()
                request.method shouldBe HttpMethod.Post
                request.url.toString() shouldBe "https://scan.example.invalid/wrong-plant-reports"
                request.contentType?.withoutParameters() shouldBe ContentType.Application.Json
                val authorization = request.header("Authorization").shouldNotBeNull()
                authorization shouldStartWith "AWS4-HMAC-SHA256"
                authorization.substringAfter("Credential=").substringBefore(",") shouldEndWith
                    "/execute-api/aws4_request"
                Json.parseToJsonElement(request.body.decodeToString()) shouldBe
                    Json.parseToJsonElement(
                        """
                        {"scanId":"scan-1","provider":"plant_id",
                         "suggestions":[{"speciesId":"monstera-deliciosa","latinName":"Monstera deliciosa"}],
                         "correction":null,"keepPhotos":false,"photos":[]}
                        """.trimIndent(),
                    )
            }
        }

        test("testStory1_reportWithCorrectionAndPhotosCarriesThemInOrder") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))
                val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))
                val report =
                    WrongPlantReport(
                        scanId = "scan-1",
                        provider = IdentificationProvider.PLANTNET,
                        suggestions = listOf(MONSTERA, RHAPHIDOPHORA, THAUMATOPHYLLUM),
                        correction = EPIPREMNUM,
                        keepPhotos = true,
                        photos = listOf(PHOTO_1, PHOTO_2),
                    )

                val outcomes = useCase(report).toList()

                outcomes.single().isRight() shouldBe true
                val body =
                    backend.scanRequests
                        .single()
                        .body
                        .decodeToString()
                Json.parseToJsonElement(body) shouldBe
                    Json.parseToJsonElement(
                        """
                        {"scanId":"scan-1","provider":"plantnet",
                         "suggestions":[
                           {"speciesId":"monstera-deliciosa","latinName":"Monstera deliciosa"},
                           {"speciesId":"rhaphidophora-tetrasperma","latinName":"Rhaphidophora tetrasperma"},
                           {"speciesId":"thaumatophyllum-bipinnatifidum","latinName":"Thaumatophyllum bipinnatifidum"}],
                         "correction":{"speciesId":"epipremnum-aureum","latinName":"Epipremnum aureum"},
                         "keepPhotos":true,
                         "photos":[{"data":"${Base64.encode(PHOTO_1)}"},{"data":"${Base64.encode(PHOTO_2)}"}]}
                        """.trimIndent(),
                    )
            }
        }
    })
