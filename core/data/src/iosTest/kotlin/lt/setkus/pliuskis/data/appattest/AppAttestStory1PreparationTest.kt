package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL

class AppAttestStory1PreparationTest :
    FunSpec({
        test("testStory1_preparationFetchesChallengeAndAttestsWithoutScanning") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                val keyStore = InMemoryAppAttestKeyStore()

                appAttestRepository(backend, service, keyStore).prepareIntegrity()

                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, ATTEST_URL)
                backend.scanCalls.size shouldBe 0
                service.generatedKeyIds shouldBe listOf("key-1")
                keyStore.stored shouldBe AppAttestKey("key-1", attested = true)
            }
        }

        test("testStory1_secondPreparationWithAttestedKeyMakesNoRequest") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                val repository = appAttestRepository(backend, service, InMemoryAppAttestKeyStore())
                repository.prepareIntegrity()
                val callsAfterFirst = backend.calls.size

                repository.prepareIntegrity()

                backend.calls.size shouldBe callsAfterFirst
                service.generatedKeyIds shouldBe listOf("key-1")
            }
        }

        test("testStory1_preparationWithKeyAlreadyAttestedInStoreMakesNoRequest") {
            runTest {
                val backend = AppAttestBackend()
                val service = FakeAppAttestService()
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))

                appAttestRepository(backend, service, keyStore).prepareIntegrity()

                backend.calls.size shouldBe 0
                service.generatedKeyIds shouldBe emptyList()
            }
        }

        test("testStory1_scanDuringPreparationWaitsForItAndAttestsOnlyOnce") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestGate = CompletableDeferred()
                val service = FakeAppAttestService()
                val repository = appAttestRepository(backend, service, InMemoryAppAttestKeyStore())

                val preparation = async(Dispatchers.Default) { repository.prepareIntegrity() }
                backend.attestReceived.await()
                val scan = async(Dispatchers.Default) { identifyPhoto(repository) }
                withContext(Dispatchers.Default) { delay(200) }

                backend.attestCalls.size shouldBe 1
                backend.scanCalls.size shouldBe 0
                service.generatedKeyIds shouldBe listOf("key-1")

                backend.attestGate?.complete(Unit)
                preparation.await()
                scan.await()

                service.generatedKeyIds shouldBe listOf("key-1")
                service.attestations.size shouldBe 1
                backend.attestCalls.size shouldBe 1
                val scanCall = backend.scanCalls.single()
                scanCall.header("X-Integrity-Key-Id") shouldBe "key-1"
                scanCall.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
            }
        }
    })
