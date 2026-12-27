package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.SCAN_URL

class AppAttestStory2UnsupportedDeviceTest :
    FunSpec({
        test("testStory2_unsupportedDeviceSendsChallengeAndPlatformOnlyAndNeverTouchesAppAttest") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(isSupported = false)
                val keyStore = InMemoryAppAttestKeyStore()

                val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe emptyList()
                service.attestations.size shouldBe 0
                service.assertions.size shouldBe 0
                backend.attestCalls.size shouldBe 0
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, SCAN_URL)
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "ios"
                scan.header("X-Integrity-Challenge") shouldBe "ch-1"
                scan.header("X-Integrity-Key-Id").shouldBeNull()
                scan.header("X-Integrity-Token").shouldBeNull()
                keyStore.stored.shouldBeNull()
            }
        }

        test("testStory2_unsupportedDevicePreparationMakesNoRequest") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(isSupported = false)

                appAttestRepository(backend, service, InMemoryAppAttestKeyStore()).prepareIntegrity()

                backend.calls.size shouldBe 0
                service.generatedKeyIds shouldBe emptyList()
            }
        }
    })
