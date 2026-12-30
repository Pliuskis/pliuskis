package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.SIGNED_IN_ACCESS_KEY_ID
import lt.setkus.pliuskis.data.scan.ScanAnswer

private const val RECEIVED = """{"status":"received"}"""

private val REASON_CODE_NAMES =
    mapOf(
        CareReasonCode.HARD_TO_UNDERSTAND to "hard_to_understand",
        CareReasonCode.DOESNT_FIT_MY_HOME to "doesnt_fit_my_home",
        CareReasonCode.SEEMS_WRONG to "seems_wrong",
        CareReasonCode.TOO_LONG to "too_long",
        CareReasonCode.SOMETHING_MISSING to "something_missing",
    )

private val SECTION_NAMES =
    mapOf(
        CareSection.WHAT_IT_IS to "what_it_is",
        CareSection.WATER to "water",
        CareSection.PLACEMENT to "placement",
        CareSection.EASE to "ease",
    )

class Story1CareCardAnswerRequestTest :
    FunSpec({
        test("testStory1_anAnswerIsASignedJsonPostToTheCareCardFeedbackRoute") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))

                val delivery =
                    testAnswerApi(backend).deliver(
                        waterAnswer(
                            reasonCode = CareReasonCode.DOESNT_FIT_MY_HOME,
                            reason = "My flat is cold in winter",
                        ),
                    )

                delivery shouldBe CareCardAnswerDelivery.SETTLED
                val request = backend.scanRequests.single()
                request.method shouldBe HttpMethod.Post
                request.url.toString() shouldBe "https://scan.example.invalid/care-card-feedback"
                request.contentType?.withoutParameters() shouldBe ContentType.Application.Json
                val authorization = request.header("Authorization").shouldNotBeNull()
                authorization shouldStartWith "AWS4-HMAC-SHA256 Credential=$SIGNED_IN_ACCESS_KEY_ID/"
                authorization.substringAfter("Credential=").substringBefore(",") shouldEndWith
                    "/execute-api/aws4_request"
                val body = Json.parseToJsonElement(request.body.decodeToString())
                body.jsonObject.keys shouldBe
                    setOf("answerId", "speciesId", "cardVersion", "section", "helped", "reasonCode", "reason")
                body shouldBe
                    Json.parseToJsonElement(
                        """
                        {"answerId":"3f0c9a52-7d0e-4a11-9a7e-2b1c4d5e6f70","speciesId":"monstera-deliciosa",
                         "cardVersion":"7","section":"water","helped":false,"reasonCode":"doesnt_fit_my_home",
                         "reason":"My flat is cold in winter"}
                        """.trimIndent(),
                    )
            }
        }

        SECTION_NAMES.forEach { (section, name) ->
            test("testStory1_section${section.name}IsSentAs_$name") {
                runTest {
                    val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))

                    testAnswerApi(backend).deliver(waterAnswer(section = section))

                    val body =
                        Json.parseToJsonElement(
                            backend.scanRequests
                                .single()
                                .body
                                .decodeToString(),
                        )
                    body.jsonObject["section"]?.toString() shouldBe "\"$name\""
                }
            }
        }

        test("testStory1_aYesAndASkippedReasonAreSentAsNullAndNoPhotoOrScanIdIsSent") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))
                val api = testAnswerApi(backend)

                api.deliver(waterAnswer(helped = true, reason = null))
                api.deliver(waterAnswer(section = CareSection.EASE, helped = false, reason = null))

                backend.scanRequests.size shouldBe 2
                backend.scanRequests.forEach { request ->
                    val text = request.body.decodeToString()
                    val body = Json.parseToJsonElement(text).jsonObject
                    body["reasonCode"] shouldBe JsonNull
                    body["reason"] shouldBe JsonNull
                    body.keys.intersect(setOf("photos", "photo", "image", "scanId")) shouldBe emptySet()
                    text shouldNotContain "photo"
                    text shouldNotContain "scanId"
                }
                Json
                    .parseToJsonElement(backend.scanRequests[0].body.decodeToString())
                    .jsonObject["helped"]
                    .toString() shouldBe "true"
            }
        }

        REASON_CODE_NAMES.forEach { (code, name) ->
            test("testStory1_reasonCode${code.name}IsSentAs_$name") {
                runTest {
                    val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))

                    testAnswerApi(backend).deliver(waterAnswer(reasonCode = code, reason = null))

                    val body =
                        Json
                            .parseToJsonElement(
                                backend.scanRequests
                                    .single()
                                    .body
                                    .decodeToString(),
                            ).jsonObject
                    body["reasonCode"]?.toString() shouldBe "\"$name\""
                    body["reason"] shouldBe JsonNull
                }
            }
        }

        test("testStory1_aReasonTextWithoutAReasonCodeIsSentWithANullReasonCode") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, RECEIVED))

                testAnswerApi(backend).deliver(waterAnswer(reasonCode = null, reason = "Too wordy"))

                val body =
                    Json
                        .parseToJsonElement(
                            backend.scanRequests
                                .single()
                                .body
                                .decodeToString(),
                        ).jsonObject
                body["reasonCode"] shouldBe JsonNull
                body["reason"]?.toString() shouldBe "\"Too wordy\""
            }
        }
    })
