package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.SCAN_URL

class AppAttestStory2InvalidKeyTest :
    FunSpec({
        test("testStory2_invalidKeyOnAssertionDropsTheKeyAttestsANewOneAndScansWithIt") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(existingKeys = 1)
                service.assertionFailure = { keyId -> if (keyId == "key-1") dcError(DC_INVALID_KEY) else null }
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))

                val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-2")
                service.assertions.map { it.keyId } shouldBe listOf("key-1", "key-2")
                val attest = backend.attestCalls.single()
                attest.method shouldBe HttpMethod.Post
                val attestJson = Json.parseToJsonElement(attest.body.decodeToString()).jsonObject
                attestJson["keyId"]?.jsonPrimitive?.content shouldBe "key-2"
                val attestChallenge = attestJson["challenge"]?.jsonPrimitive?.content.shouldNotBeNull()
                service.attestations.single().keyId shouldBe "key-2"
                service.attestations
                    .single()
                    .clientDataHash
                    .toList() shouldBe sha256Of(attestChallenge).toList()
                backend.calls.last().url shouldBe SCAN_URL
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "ios"
                scan.header("X-Integrity-Key-Id") shouldBe "key-2"
                scan.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                val scanChallenge = scan.header("X-Integrity-Challenge").shouldNotBeNull()
                scanChallenge shouldNotBe attestChallenge
                service.assertions
                    .last()
                    .clientDataHash
                    .toList() shouldBe sha256Of(scanChallenge, scan.body).toList()
                keyStore.stored shouldBe AppAttestKey("key-2", attested = true)
            }
        }

        test("testStory2_invalidKeyAgainForTheNewKeySendsTheScanWithoutProofAndMakesOnlyOneNewKey") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(existingKeys = 1)
                service.assertionFailure = { dcError(DC_INVALID_KEY) }
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))

                val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-2")
                backend.attestCalls.size shouldBe 1
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "ios"
                scan.header("X-Integrity-Challenge").shouldNotBeNull()
                scan.header("X-Integrity-Key-Id").shouldBeNull()
                scan.header("X-Integrity-Token").shouldBeNull()
            }
        }

        test("testStory2_invalidKeyOnAttestationReplacesTheKeyOnceWithinTheScan") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                service.attestFailure = { keyId -> if (keyId == "key-1") dcError(DC_INVALID_KEY) else null }
                val keyStore = InMemoryAppAttestKeyStore()

                val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-1", "key-2")
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Key-Id") shouldBe "key-2"
                scan.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                keyStore.stored shouldBe AppAttestKey("key-2", attested = true)
            }
        }
    })
