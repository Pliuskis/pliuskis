package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldNotBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private suspend fun scanOutcome(repository: ScanRepository) =
    IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()

class Story1ScanWithoutSessionTest :
    FunSpec({
        test("testStory1_scanWithoutStoredSessionFailsAndRequestsNoGuestIdentity") {
            runTest {
                val backend = FakeScanBackend()
                val repository = testScanRepository(backend, InMemoryTokenStore(initial = null))

                val outcome = scanOutcome(repository)

                val failure = outcome.leftOrNull().shouldNotBeNull()
                failure.shouldNotBeInstanceOf<ScanNetworkException>()
                failure.shouldNotBeInstanceOf<IdentificationUnavailableException>()
                backend.getIdCalls.shouldBeEmpty()
                backend.getCredentialsCalls.shouldBeEmpty()
                backend.scanRequests.shouldBeEmpty()
            }
        }

        test("testStory1_scanAfterSignOutFailsAndRequestsNoGuestIdentity") {
            runTest {
                val backend = FakeScanBackend()
                val tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN))
                val repository = testScanRepository(backend, tokenStore)
                scanOutcome(repository).getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                val poolCallsWhileSignedIn = backend.poolCalls.size

                tokenStore.clear()
                val outcome = scanOutcome(repository)

                outcome.isLeft() shouldBe true
                backend.poolCalls.size shouldBe poolCallsWhileSignedIn
                backend.poolCalls.forEach { call -> call.logins.shouldNotBeNull() }
                backend.scanRequests.size shouldBe 1
            }
        }

        test("testStory1_scanWithStoredSessionStillUsesTheSignedInIdentity") {
            runTest {
                val backend = FakeScanBackend()
                val repository = testScanRepository(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

                scanOutcome(repository).getOrNull().shouldBeInstanceOf<ScanResult.Identified>()

                backend.poolCalls.forEach { call -> call.logins.shouldNotBeNull() }
                backend.getCredentialsCalls.single().identityId shouldBe SIGNED_IN_IDENTITY
            }
        }
    })
