package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.ONE_HOUR
import lt.setkus.pliuskis.data.aws.ONE_MINUTE
import lt.setkus.pliuskis.data.aws.tokensOf

private suspend fun scanWith(repository: ScanRepository): ScanResult? =
    IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first().getOrNull()

private fun accessKeyIdOf(request: RecordedScanRequest): String? =
    parseSigV4Authorization(request.header("Authorization"))?.credential?.substringBefore('/')

private fun signedInRepository(backend: FakeScanBackend): ScanRepository =
    testScanRepository(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

class Story6ScanIdentityTest :
    FunSpec({
        test("testStory6_secondSignedInScanReusesTheIdentityAndCredentials") {
            runTest {
                val backend = FakeScanBackend()
                val repository = signedInRepository(backend)
                scanWith(repository)

                backend.clock.epochSeconds += 10 * ONE_MINUTE
                scanWith(repository).shouldBeInstanceOf<ScanResult.Identified>()

                backend.getIdCalls.size shouldBe 1
                backend.getCredentialsCalls.size shouldBe 1
                backend.scanRequests.size shouldBe 2
                accessKeyIdOf(backend.scanRequests[1]) shouldBe SIGNED_IN_ACCESS_KEY_ID
            }
        }

        test("testStory6_expiredSignedInCredentialsAreRenewedWithoutGetId") {
            runTest {
                val backend = FakeScanBackend()
                val repository = signedInRepository(backend)
                scanWith(repository)

                backend.clock.epochSeconds += ONE_HOUR + ONE_MINUTE
                scanWith(repository).shouldBeInstanceOf<ScanResult.Identified>()

                backend.getIdCalls.size shouldBe 1
                backend.getCredentialsCalls.size shouldBe 2
                backend.getCredentialsCalls[1].identityId shouldBe SIGNED_IN_IDENTITY
                backend.getCredentialsCalls[1].logins.shouldNotBeNull()
            }
        }

        test("testStory6_signedInScanUsesTheSignedInIdentityWithUserPoolLogins") {
            runTest {
                val backend = FakeScanBackend()

                scanWith(signedInRepository(backend)).shouldBeInstanceOf<ScanResult.Identified>()

                val expectedLogins = mapOf(SIGNED_IN_LOGIN_PROVIDER to SCAN_ID_TOKEN)
                backend.getIdCalls.size shouldBe 1
                backend.getIdCalls.single().logins shouldBe expectedLogins
                backend.getIdCalls.single().identityPoolId shouldBe SCAN_IDENTITY_POOL_ID
                backend.getCredentialsCalls.size shouldBe 1
                backend.getCredentialsCalls.single().logins shouldBe expectedLogins
                backend.getCredentialsCalls.single().identityId shouldBe SIGNED_IN_IDENTITY
                accessKeyIdOf(backend.scanRequests.single()) shouldBe SIGNED_IN_ACCESS_KEY_ID
                backend.scanRequests.single().header("X-Amz-Security-Token") shouldBe SIGNED_IN_SESSION_TOKEN
            }
        }

        test("testStory6_signedInScanCreatesNoGuestIdentity") {
            runTest {
                val backend = FakeScanBackend()

                scanWith(signedInRepository(backend)).shouldBeInstanceOf<ScanResult.Identified>()

                backend.poolCalls.forEach { call -> call.logins.shouldNotBeNull() }
                backend.scanRequests
                    .single()
                    .header("Authorization")
                    .shouldNotBeNull() shouldStartWith
                    "AWS4-HMAC-SHA256 Credential=$SIGNED_IN_ACCESS_KEY_ID/"
            }
        }
    })
