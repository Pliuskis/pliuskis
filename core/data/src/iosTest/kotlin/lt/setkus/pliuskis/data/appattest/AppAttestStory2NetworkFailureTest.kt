package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanResult

class AppAttestStory2NetworkFailureTest :
    FunSpec({
        test("testStory2_serverUnavailableFromAppleIsNetworkKeepsTheKeyUnattestedAndAttestsItAgainNextTime") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                service.attestFailure = { dcError(DC_SERVER_UNAVAILABLE) }
                val keyStore = InMemoryAppAttestKeyStore()
                val repository = appAttestRepository(backend, service, keyStore)

                val error = identifyOutcome(repository).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
                backend.attestCalls.size shouldBe 0
                keyStore.stored shouldBe AppAttestKey("key-1", attested = false)

                service.attestFailure = null
                val next = identifyOutcome(repository)

                next.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-1")
                service.attestations.map { it.keyId } shouldBe listOf("key-1", "key-1")
                backend.attestCalls.size shouldBe 1
                backend.scanCalls.single().header("X-Integrity-Key-Id") shouldBe "key-1"
                keyStore.stored shouldBe AppAttestKey("key-1", attested = true)
            }
        }

        test("testStory2_attestConnectionFailureIsNetworkAndScanIsNotSent") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestFailure = { IOException("No network (test)") }

                val repository = appAttestRepository(backend, FakeAppAttestService(), InMemoryAppAttestKeyStore())

                val error = identifyOutcome(repository).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory2_attestTimeoutIsNetworkAndScanIsNotSent") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestFailure = { request -> HttpRequestTimeoutException(request) }

                val repository = appAttestRepository(backend, FakeAppAttestService(), InMemoryAppAttestKeyStore())

                val error = identifyOutcome(repository).leftOrNull()

                error.shouldBeInstanceOf<ScanNetworkException>()
                backend.scanCalls.size shouldBe 0
            }
        }

        test("testStory2_attestServiceUnavailableAnswerIsIdentificationUnavailableAndScanIsNotSent") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestStatus = 503
                backend.attestBody = "{}"

                val repository = appAttestRepository(backend, FakeAppAttestService(), InMemoryAppAttestKeyStore())

                val error = identifyOutcome(repository).leftOrNull()

                error.shouldBeInstanceOf<IdentificationUnavailableException>()
                backend.scanCalls.size shouldBe 0
            }
        }
    })
