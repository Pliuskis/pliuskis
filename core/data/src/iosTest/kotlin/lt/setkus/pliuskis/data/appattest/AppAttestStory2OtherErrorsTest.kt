package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.IntegrityCall

private val OTHER_FAILURES: Map<String, () -> Throwable> =
    mapOf(
        "unknownSystemFailure" to { dcError(DC_UNKNOWN_SYSTEM_FAILURE) },
        "invalidInput" to { dcError(DC_INVALID_INPUT) },
        "featureUnsupported" to { dcError(DC_FEATURE_UNSUPPORTED) },
        "otherException" to { IllegalStateException("App Attest failed (test)") },
    )

class AppAttestStory2OtherErrorsTest :
    FunSpec({
        OTHER_FAILURES.forEach { (name, failure) ->
            test("testStory2_generateKeyFailing_${name}_sendsTheScanWithPlatformAndChallengeOnly") {
                runTest {
                    val backend = AppAttestBackend()
                    val service = FakeAppAttestService()
                    service.generateKeyFailure = { failure() }
                    val keyStore = InMemoryAppAttestKeyStore()

                    val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                    result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                    backend.attestCalls.size shouldBe 0
                    backend.scanCalls.single().assertPlatformAndChallengeOnly()
                    keyStore.stored.shouldBeNull()
                }
            }

            test("testStory2_attestKeyFailing_${name}_sendsTheScanWithoutProofDropsTheKeyAndNextScanGeneratesANewOne") {
                runTest {
                    val backend = AppAttestBackend()
                    val service = FakeAppAttestService()
                    service.attestFailure = { failure() }
                    val keyStore = InMemoryAppAttestKeyStore()
                    val repository = appAttestRepository(backend, service, keyStore)

                    val result = identifyOutcome(repository)

                    result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                    backend.attestCalls.size shouldBe 0
                    backend.scanCalls.single().assertPlatformAndChallengeOnly()
                    keyStore.stored.shouldBeNull()

                    service.attestFailure = null
                    val next = identifyOutcome(repository)

                    next.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                    service.generatedKeyIds shouldBe listOf("key-1", "key-2")
                    backend.scanCalls.last().header("X-Integrity-Key-Id") shouldBe "key-2"
                    backend.scanCalls.last().header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                }
            }

            test("testStory2_generateAssertionFailing_${name}_sendsTheScanWithPlatformAndChallengeOnly") {
                runTest {
                    val backend = AppAttestBackend()
                    val service = FakeAppAttestService(existingKeys = 1)
                    service.assertionFailure = { failure() }
                    val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))

                    val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                    result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                    backend.scanCalls.single().assertPlatformAndChallengeOnly()
                    service.generatedKeyIds shouldBe emptyList()
                }
            }
        }
    })

private fun IntegrityCall.assertPlatformAndChallengeOnly() {
    header("X-Integrity-Platform") shouldBe "ios"
    header("X-Integrity-Challenge").shouldNotBeNull()
    header("X-Integrity-Key-Id").shouldBeNull()
    header("X-Integrity-Token").shouldBeNull()
}
