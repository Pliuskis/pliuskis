package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.SignOutUseCase
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private class FakeAuthenticator : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensOf()

    override suspend fun refresh(refreshToken: String): AuthTokens = tokensOf()

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

private class FakeAppleAuthorization : AppleAuthorization {
    override suspend fun authorizationCode(): String = "apple-code"
}

private class FakeAppleTokenRevoker : AppleTokenRevoker {
    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}

private fun sessionStore(keyStore: AppAttestKeyStore) = KeyDroppingTokenStore(InMemoryTokenStore(tokensOf()), keyStore)

class AppAttestStory2SessionEndTest :
    FunSpec({
        test("testStory2_signOutEmptiesTheKeyStoreAndTheNextSignInAttestsANewKey") {
            runTest {
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))
                val tokenStore = sessionStore(keyStore)

                SignOutUseCase(FakeAuthenticator(), tokenStore)(Unit).first().isRight() shouldBe true

                keyStore.stored.shouldBeNull()
                tokenStore.observe().first().shouldBeNull()
                tokenStore.save(tokensOf())
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(existingKeys = 1)

                val result = identifyOutcome(appAttestRepository(backend, service, keyStore))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                service.generatedKeyIds shouldBe listOf("key-2")
                backend.attestCalls.size shouldBe 1
                backend.scanCalls.single().header("X-Integrity-Key-Id") shouldBe "key-2"
                keyStore.stored shouldBe AppAttestKey("key-2", attested = true)
            }
        }

        test("testStory2_deletingTheAccountEmptiesTheKeyStoreAndNextPreparationAttestsANewKey") {
            runTest {
                val keyStore = InMemoryAppAttestKeyStore(AppAttestKey("key-1", attested = true))
                val tokenStore = sessionStore(keyStore)
                val deleteAccount =
                    DeleteAccountUseCase(
                        FakeAuthenticator(),
                        tokenStore,
                        FakeAppleAuthorization(),
                        FakeAppleTokenRevoker(),
                        AccountPlantsRemover {},
                    )

                deleteAccount(Unit).first().isRight() shouldBe true

                keyStore.stored.shouldBeNull()
                tokenStore.save(tokensOf())
                val backend = AppAttestBackend()
                val service = FakeAppAttestService(existingKeys = 1)

                appAttestRepository(backend, service, keyStore).prepareIntegrity()

                service.generatedKeyIds shouldBe listOf("key-2")
                backend.attestCalls.size shouldBe 1
                keyStore.stored shouldBe AppAttestKey("key-2", attested = true)
            }
        }
    })
