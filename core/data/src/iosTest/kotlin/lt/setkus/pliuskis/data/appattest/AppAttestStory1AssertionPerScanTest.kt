package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.ChallengeBackend
import lt.setkus.pliuskis.data.integrity.FakeIntegrityProof
import lt.setkus.pliuskis.data.integrity.SCAN_URL
import lt.setkus.pliuskis.data.integrity.identifyOnce
import lt.setkus.pliuskis.data.integrity.repositoryOver
import lt.setkus.pliuskis.data.scan.JPEG_PHOTO

private const val PHOTO_BODY = """{"photos":[{"data":"/9j/4A=="}]}"""
private const val ATTEST_BODY = """{"keyId":"key-1","challenge":"ch-1","attestation":"AQID"}"""

class AppAttestStory1AssertionPerScanTest :
    FunSpec({
        test("testStory1_emptyKeyStoreAttestsOnceThenScansWithAssertionHeaders") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                val keyStore = InMemoryAppAttestKeyStore()

                val result = identifyPhoto(appAttestRepository(backend, service, keyStore))

                result.shouldBeInstanceOf<ScanResult.Identified>()
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, ATTEST_URL, CHALLENGE_URL, SCAN_URL)
                backend.calls.forEach { call ->
                    call.method shouldBe HttpMethod.Post
                    val authorization = call.header("Authorization").shouldNotBeNull()
                    authorization shouldStartWith "AWS4-HMAC-SHA256"
                    authorization.substringAfter("Credential=").substringBefore(",") shouldEndWith
                        "/execute-api/aws4_request"
                }
                backend.calls[0].body.decodeToString() shouldBe "{}"
                Json.parseToJsonElement(backend.calls[1].body.decodeToString()) shouldBe
                    Json.parseToJsonElement(ATTEST_BODY)
                backend.calls[2].body.decodeToString() shouldBe "{}"
                val scan = backend.calls[3]
                scan.body.decodeToString() shouldBe PHOTO_BODY
                scan.header("X-Integrity-Platform") shouldBe "ios"
                scan.header("X-Integrity-Challenge") shouldBe "ch-2"
                scan.header("X-Integrity-Key-Id") shouldBe "key-1"
                scan.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                keyStore.stored shouldBe AppAttestKey("key-1", attested = true)
            }
        }

        test("testStory1_attestationHashIsSha256OfChallengeAndAssertionHashCoversChallengeAndBody") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()

                identifyPhoto(appAttestRepository(backend, service, InMemoryAppAttestKeyStore()))

                val attestation = service.attestations.single()
                attestation.keyId shouldBe "key-1"
                attestation.clientDataHash.size shouldBe 32
                attestation.clientDataHash.toList() shouldBe sha256Of("ch-1").toList()
                val sentBody = backend.scanCalls.single().body
                val assertion = service.assertions.single()
                assertion.keyId shouldBe "key-1"
                assertion.clientDataHash.size shouldBe 32
                assertion.clientDataHash.toList() shouldBe sha256Of("ch-2", sentBody).toList()
            }
        }

        test("testStory1_assertionHashEqualsTheRequestHashTheAndroidProofGetsForTheSameChallengeAndBody") {
            runTest {
                val iosBackend = AppAttestBackend()
                val service = FakeAppAttestService()
                identifyPhoto(appAttestRepository(iosBackend, service, InMemoryAppAttestKeyStore()))
                val androidBackend = ChallengeBackend(challenges = mutableListOf("ch-2"))
                val androidProof = FakeIntegrityProof { "tok-1" }
                identifyOnce(repositoryOver(androidBackend, androidProof))

                iosBackend.scanCalls
                    .single()
                    .body
                    .toList() shouldBe
                    androidBackend.scanCalls
                        .single()
                        .body
                        .toList()
                val assertionHash = service.assertions.single().clientDataHash
                base64Url(assertionHash) shouldBe androidProof.hashes.single()
                base64Url(assertionHash).length shouldBe 43
                base64Url(assertionHash).contains('=') shouldBe false
            }
        }

        test("testStory1_attestedKeyIsReusedAndEveryScanGetsItsOwnChallengeAndAssertion") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))
                val repository = appAttestRepository(backend, service, keyStore)

                identifyPhoto(repository).shouldBeInstanceOf<ScanResult.Identified>()
                val secondPhoto = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01)
                identifyPhoto(repository, secondPhoto).shouldBeInstanceOf<ScanResult.Identified>()

                service.generatedKeyIds shouldBe emptyList()
                service.attestations.size shouldBe 0
                backend.attestCalls.size shouldBe 0
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, SCAN_URL, CHALLENGE_URL, SCAN_URL)
                backend.scanCalls.map { it.header("X-Integrity-Challenge") } shouldBe listOf("ch-1", "ch-2")
                backend.scanCalls.forEach { scan ->
                    scan.header("X-Integrity-Platform") shouldBe "ios"
                    scan.header("X-Integrity-Key-Id") shouldBe "key-1"
                    scan.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                }
                service.assertions.size shouldBe 2
                service.assertions[0].clientDataHash.toList() shouldNotBe service.assertions[1].clientDataHash.toList()
                service.assertions[0].clientDataHash.toList() shouldBe
                    sha256Of("ch-1", backend.scanCalls[0].body).toList()
                service.assertions[1].clientDataHash.toList() shouldBe
                    sha256Of("ch-2", backend.scanCalls[1].body).toList()
            }
        }

        test("testStory1_photoBodyIsUnchangedByTheIosProof") {
            runTest {
                val backend = AppAttestBackend()

                identifyPhoto(
                    appAttestRepository(backend, FakeAppAttestService(), InMemoryAppAttestKeyStore()),
                    JPEG_PHOTO,
                )

                backend.scanCalls
                    .single()
                    .body
                    .decodeToString() shouldBe PHOTO_BODY
            }
        }
    })
