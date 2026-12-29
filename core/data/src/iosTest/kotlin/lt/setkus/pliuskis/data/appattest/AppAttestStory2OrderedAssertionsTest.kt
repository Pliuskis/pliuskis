package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.scan.ScanResult

class AppAttestStory2OrderedAssertionsTest :
    FunSpec({
        test("testStory2_secondAssertionIsMadeOnlyAfterTheEngineReceivedTheFirstScanAndBothScansIdentify") {
            runTest {
                val log = EventLog()
                val backend = AppAttestBackend(log)
                backend.firstScanGate = CompletableDeferred()
                val service = FakeAppAttestService(existingKeys = 1, log = log)
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))
                val repository = appAttestRepository(backend, service, keyStore)

                val live = async(Dispatchers.Default) { identifyOutcome(repository) }
                val keptPhoto = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
                val kept = async(Dispatchers.Default) { identifyOutcome(repository, keptPhoto) }
                backend.firstScanReceived.await()
                withContext(Dispatchers.Default) { delay(300) }
                backend.firstScanGate?.complete(Unit)

                live.await().getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                kept.await().getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                val events = log.events
                events.count { it == "assertion" } shouldBe 2
                val secondAssertion = events.indexOfLast { it == "assertion" }
                (events.indexOf("scan-received") < secondAssertion) shouldBe true
                backend.scanCalls shouldHaveSize 2
                val challenges = backend.scanCalls.map { it.header("X-Integrity-Challenge").shouldNotBeNull() }
                challenges.toSet().size shouldBe 2
                backend.scanCalls.forEach { scan ->
                    val challenge = scan.header("X-Integrity-Challenge").shouldNotBeNull()
                    val expected = sha256Of(challenge, scan.body).toList()
                    service.assertions.any { it.clientDataHash.toList() == expected } shouldBe true
                }
            }
        }

        test("testStory2_scanCancelledWhileAttestIsInFlightMakesNoAssertionAndTheNextScanCompletesTheAttestation") {
            runTest {
                val backend = AppAttestBackend()
                backend.attestGate = CompletableDeferred()
                val service = FakeAppAttestService()
                val keyStore = InMemoryAppAttestKeyStore()
                val repository = appAttestRepository(backend, service, keyStore)

                val cancelled = async(Dispatchers.Default) { identifyOutcome(repository) }
                backend.attestReceived.await()
                cancelled.cancelAndJoin()

                service.assertions.size shouldBe 0
                backend.scanCalls.size shouldBe 0

                backend.attestGate = null
                val next = identifyOutcome(repository)

                next.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                val scan = backend.scanCalls.single()
                val keyId = scan.header("X-Integrity-Key-Id").shouldNotBeNull()
                scan.header("X-Integrity-Token") shouldBe ASSERTION_BASE64
                service.assertions.single().keyId shouldBe keyId
                val lastAttest = backend.attestCalls.last()
                (backend.calls.indexOf(lastAttest) < backend.calls.indexOf(scan)) shouldBe true
                lastAttest.body.decodeToString().contains("\"keyId\":\"$keyId\"") shouldBe true
                keyStore.stored shouldBe AppAttestKey(keyId, attested = true)
            }
        }
    })
