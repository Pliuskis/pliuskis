package lt.setkus.pliuskis.data.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanAnswer

private val REFUSALS =
    listOf(
        ScanAnswer(400, """{"error":"bad_request"}"""),
        ScanAnswer(403, """{"error":"sign_in_required"}"""),
        ScanAnswer(413, """{"error":"photo_too_large"}"""),
        ScanAnswer(415, """{"error":"unsupported_photo"}"""),
        ScanAnswer(503, """{"error":"report_unavailable"}"""),
    )

class Story1WrongPlantFailureTest :
    FunSpec({
        REFUSALS.forEach { answer ->
            test("testStory1_httpStatus${answer.status}EmitsOneLeftAndDoesNotThrow") {
                runTest {
                    val backend = FakeScanBackend(scanAnswer = answer)
                    val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

                    val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                    outcomes.size shouldBe 1
                    outcomes.single().leftOrNull().shouldNotBeNull()
                    backend.scanRequests.size shouldBe 1
                }
            }
        }

        test("testStory1_connectionFailureEmitsOneLeftWithScanNetworkException") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { IOException("No connection (test)") }
                val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                outcomes.size shouldBe 1
                outcomes.single().leftOrNull().shouldBeInstanceOf<ScanNetworkException>()
            }
        }

        test("testStory1_timeoutEmitsOneLeftWithScanNetworkException") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { request -> HttpRequestTimeoutException(request.url.toString(), 40_000L) }
                val http = HttpClient(backend.engine) { install(HttpTimeout) }
                val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)), http = http)

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                outcomes.size shouldBe 1
                outcomes.single().leftOrNull().shouldBeInstanceOf<ScanNetworkException>()
            }
        }
    })
