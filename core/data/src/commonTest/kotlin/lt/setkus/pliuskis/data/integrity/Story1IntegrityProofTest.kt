package lt.setkus.pliuskis.data.integrity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.auth.sha256
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val PHOTO_BODY = """{"photos":[{"data":"/9j/4A=="}]}"""
private const val NOT_GENUINE_BODY = """{"error":"app_not_genuine"}"""

@OptIn(ExperimentalEncodingApi::class)
private fun expectedHash(
    challenge: String,
    body: ByteArray,
): String = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(sha256(challenge.encodeToByteArray() + body))

class Story1IntegrityProofTest :
    FunSpec({
        test("testStory1_challengeThenScanWithIntegrityHeaders") {
            runTest {
                val backend = ChallengeBackend()
                val port = FakeIntegrityProof { "tok-1" }

                val result = identifyOnce(repositoryOver(backend, port))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, SCAN_URL)
                val challenge = backend.calls[0]
                challenge.method shouldBe HttpMethod.Post
                challenge.body.decodeToString() shouldBe "{}"
                challenge.header("Authorization").shouldNotBeNull() shouldStartWith "AWS4-HMAC-SHA256"
                val credentialScope =
                    challenge
                        .header("Authorization")
                        .shouldNotBeNull()
                        .substringAfter("Credential=")
                        .substringBefore(",")
                credentialScope shouldEndWith "/execute-api/aws4_request"
                val scan = backend.calls[1]
                scan.method shouldBe HttpMethod.Post
                scan.body.decodeToString() shouldBe PHOTO_BODY
                scan.header("X-Integrity-Platform") shouldBe "android"
                scan.header("X-Integrity-Challenge") shouldBe "ch-1"
                scan.header("X-Integrity-Token") shouldBe "tok-1"
            }
        }

        test("testStory1_requestHashIsBase64UrlSha256OfChallengeAndSentBody") {
            runTest {
                val backend = ChallengeBackend()
                val port = FakeIntegrityProof { "tok-1" }

                identifyOnce(repositoryOver(backend, port))

                val sentBody = backend.scanCalls.single().body
                port.hashes.size shouldBe 1
                port.hashes.single() shouldBe expectedHash("ch-1", sentBody)
                port.hashes.single().length shouldBe 43
                port.hashes.single().contains('=') shouldBe false
            }
        }

        test("testStory1_noTokenStillSendsScanWithPlatformAndChallengeButNoToken") {
            runTest {
                val backend = ChallengeBackend()
                val port = FakeIntegrityProof { null }

                val result = identifyOnce(repositoryOver(backend, port))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "android"
                scan.header("X-Integrity-Challenge") shouldBe "ch-1"
                scan.header("X-Integrity-Token").shouldBeNull()
            }
        }

        test("testStory1_appNotGenuineAnswerIsTheNotGenuineError") {
            runTest {
                val backend = ChallengeBackend(scanStatus = 403, scanBody = NOT_GENUINE_BODY)

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<AppNotGenuineException>()
            }
        }

        test("testStory1_otherForbiddenAnswerStaysAnUnknownStatusFailure") {
            runTest {
                val backend = ChallengeBackend(scanStatus = 403, scanBody = """{"message":"Forbidden"}""")

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<IllegalStateException>()
                (error is AppNotGenuineException) shouldBe false
            }
        }

        test("testStory1_challengeConnectionFailureIsNetworkAndScanIsNotSent") {
            runTest {
                val backend = ChallengeBackend()
                backend.challengeFailure = { IOException("No network (test)") }

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory1_challengeTimeoutIsNetworkAndScanIsNotSent") {
            runTest {
                val backend = ChallengeBackend()
                backend.challengeFailure = { request -> HttpRequestTimeoutException(request) }

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory1_portNetworkFailureIsNetworkAndScanIsNotSent") {
            runTest {
                val backend = ChallengeBackend()
                val port = FakeIntegrityProof { throw ScanNetworkException() }

                val error = identifyOnce(repositoryOver(backend, port)).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory1_challenge503IsIdentificationUnavailable") {
            runTest {
                val backend = ChallengeBackend(challengeStatus = 503)

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<IdentificationUnavailableException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory1_challenge500FailsLikeAnUnknownStatus") {
            runTest {
                val backend = ChallengeBackend(challengeStatus = 500)

                val error = identifyOnce(repositoryOver(backend, FakeIntegrityProof())).leftOrNull()

                error.shouldBeInstanceOf<IllegalStateException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory1_everyScanFetchesItsOwnChallengeAndHash") {
            runTest {
                val backend = ChallengeBackend(challenges = mutableListOf("ch-1", "ch-2"))
                val port = FakeIntegrityProof()
                val repository = repositoryOver(backend, port)

                identifyOnce(repository)
                identifyOnce(repository)

                backend.challengeCalls.size shouldBe 2
                backend.scanCalls.map { it.header("X-Integrity-Challenge") } shouldBe listOf("ch-1", "ch-2")
                port.hashes.size shouldBe 2
                port.hashes[0] shouldNotBe port.hashes[1]
            }
        }

        test("testStory1_bindingWithoutIntegrityProofSendsOnlyTheScanAsToday") {
            runTest {
                val backend = ChallengeBackend()

                val result = identifyOnce(repositoryOver(backend, integrity = null))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                backend.calls.map { it.url } shouldBe listOf(SCAN_URL)
                val scan = backend.calls.single()
                scan.body.decodeToString() shouldBe PHOTO_BODY
                scan.header("X-Integrity-Platform").shouldBeNull()
                scan.header("X-Integrity-Challenge").shouldBeNull()
                scan.header("X-Integrity-Token").shouldBeNull()
                scan.header("Authorization").shouldNotBeNull() shouldStartWith "AWS4-HMAC-SHA256"
            }
        }
    })
