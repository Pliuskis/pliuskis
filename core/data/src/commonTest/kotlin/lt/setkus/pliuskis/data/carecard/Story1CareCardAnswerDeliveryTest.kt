package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.ScanAnswer

private val FINAL_ANSWERS =
    listOf(
        ScanAnswer(200, """{"status":"received"}"""),
        ScanAnswer(204, ""),
        ScanAnswer(400, """{"error":"bad_request"}"""),
        ScanAnswer(403, """{"error":"forbidden"}"""),
        ScanAnswer(404, """{"error":"not_found"}"""),
        ScanAnswer(500, """{"error":"internal"}"""),
    )

class Story1CareCardAnswerDeliveryTest :
    FunSpec({
        FINAL_ANSWERS.forEach { answer ->
            test("testStory1_httpStatus${answer.status}SettlesTheAnswer") {
                runTest {
                    val backend = FakeScanBackend(scanAnswer = answer)

                    testAnswerApi(backend).deliver(waterAnswer()) shouldBe CareCardAnswerDelivery.SETTLED

                    backend.scanRequests.size shouldBe 1
                }
            }
        }

        test("testStory1_httpStatus503KeepsTheAnswerForLater") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(503, """{"error":"feedback_unavailable"}"""))

                testAnswerApi(backend).deliver(waterAnswer()) shouldBe CareCardAnswerDelivery.RETRY_LATER

                backend.scanRequests.size shouldBe 1
            }
        }

        test("testStory1_noConnectionKeepsTheAnswerForLater") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { IOException("No connection (test)") }

                testAnswerApi(backend).deliver(waterAnswer()) shouldBe CareCardAnswerDelivery.RETRY_LATER
            }
        }

        test("testStory1_aTimeoutKeepsTheAnswerForLater") {
            runTest {
                val backend = FakeScanBackend()
                backend.scanFailure = { request -> HttpRequestTimeoutException(request.url.toString(), 40_000L) }
                val http = HttpClient(backend.engine) { install(HttpTimeout) }

                testAnswerApi(backend, http = http).deliver(waterAnswer()) shouldBe CareCardAnswerDelivery.RETRY_LATER
            }
        }
    })
