package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.SCAN_URL
import lt.setkus.pliuskis.data.scan.IDENTIFIED_BODY

class AppAttestStory2NotGenuineTest :
    FunSpec({
        test("testStory2_attestRefusedAsNotGenuineDropsTheKeyAndSendsTheScanWithoutProof") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestStatus = 403
                backend.attestBody = NOT_GENUINE_BODY
                val keyStore = InMemoryAppAttestKeyStore()

                val result = identifyOutcome(appAttestRepository(backend, FakeAppAttestService(), keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                keyStore.stored.shouldBeNull()
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, ATTEST_URL, CHALLENGE_URL, SCAN_URL)
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "ios"
                scan.header("X-Integrity-Challenge") shouldBe "ch-2"
                scan.header("X-Integrity-Key-Id").shouldBeNull()
                scan.header("X-Integrity-Token").shouldBeNull()
            }
        }

        test("testStory2_attestRefusedAndScanRefusedAsNotGenuineFailsWithAppNotGenuine") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestStatus = 403
                backend.attestBody = NOT_GENUINE_BODY
                backend.scanStatus = 403
                backend.scanBody = NOT_GENUINE_BODY

                val repository = appAttestRepository(backend, FakeAppAttestService(), InMemoryAppAttestKeyStore())

                val error = identifyOutcome(repository).leftOrNull()

                error.shouldBeInstanceOf<AppNotGenuineException>()
            }
        }

        test("testStory2_scanRefusedAsNotGenuineDropsTheKeyAndSendsNoSecondScan") {
            runTest {
                val backend = AppAttestBackend()
                backend.scanStatus = 403
                backend.scanBody = NOT_GENUINE_BODY
                val service = FakeAppAttestService(existingKeys = 1)
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))

                val error = identifyOutcome(appAttestRepository(backend, service, keyStore)).leftOrNull()

                error.shouldBeInstanceOf<AppNotGenuineException>()
                keyStore.stored.shouldBeNull()
                backend.scanCalls.size shouldBe 1
                backend.attestCalls.size shouldBe 0
            }
        }

        test("testStory2_retryAfterNotGenuineAttestsANewKeyAndIdentifies") {
            runTest {
                val backend = AppAttestBackend()
                backend.scanStatus = 403
                backend.scanBody = NOT_GENUINE_BODY
                val service = FakeAppAttestService(existingKeys = 1)
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))
                val repository = appAttestRepository(backend, service, keyStore)
                identifyOutcome(repository).leftOrNull().shouldBeInstanceOf<AppNotGenuineException>()

                backend.scanStatus = 200
                backend.scanBody = IDENTIFIED_BODY
                val retried = identifyOutcome(repository)

                retried.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-2")
                backend.attestCalls.size shouldBe 1
                backend.scanCalls.size shouldBe 2
                backend.scanCalls.last().header("X-Integrity-Key-Id") shouldBe "key-2"
                backend.scanCalls.last().header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                keyStore.stored shouldBe AppAttestKey("key-2", attested = true)
            }
        }
    })
