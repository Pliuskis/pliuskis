package lt.setkus.pliuskis.core.auth

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.core.scan.FakeKeptScanStore
import lt.setkus.pliuskis.core.scan.KEPT_PHOTO_A
import lt.setkus.pliuskis.core.scan.KEPT_PHOTO_B
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.keptAnswer
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private class MemoryTokenStore(
    initial: AuthTokens?,
) : TokenStore {
    private val state = MutableStateFlow(initial)

    override fun observe(): Flow<AuthTokens?> = state

    override suspend fun save(tokens: AuthTokens) {
        state.value = tokens
    }

    override suspend fun clear() {
        state.value = null
    }
}

private class ScriptedAuthenticator(
    private val onDeleteUser: suspend () -> Unit = {},
) : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = error("Not used (test)")

    override suspend fun refresh(refreshToken: String): AuthTokens = error("Not used (test)")

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = onDeleteUser()
}

private class ScriptedApple(
    private val onCode: suspend () -> String = { "fresh-apple-code" },
    private val onRevoke: suspend () -> Unit = {},
) : AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = onCode()

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = onRevoke()
}

@OptIn(ExperimentalEncodingApi::class)
private fun sessionOf(provider: AuthProvider): AuthTokens {
    val name = if (provider == AuthProvider.APPLE) "SignInWithApple" else "Google"
    val header = """{"alg":"RS256","kid":"test-key"}"""
    val payload =
        """{"sub":"test-user","identities":[{"userId":"test-user","providerName":"$name",""" +
            """"providerType":"$name","primary":"true"}],"token_use":"id"}"""
    val base64Url = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val idToken = listOf(header, payload).joinToString(".") { base64Url.encode(it.encodeToByteArray()) } + ".sig"
    return AuthTokens(idToken = idToken, accessToken = "access", refreshToken = "refresh")
}

private class KeptSession(
    provider: AuthProvider = AuthProvider.GOOGLE,
) {
    val tokens = MemoryTokenStore(sessionOf(provider))
    val store = FakeKeptScanStore()

    suspend fun keepTwo() {
        store.add(listOf(KEPT_PHOTO_A), 1_000)
        val ready = store.add(listOf(KEPT_PHOTO_B), 2_000)
        store.markReady(ready.id, KeptScanOutcome.Answer(keptAnswer("scan-ready")))
    }

    suspend fun session() = tokens.observe().first()
}

class Story1AccountDeletionKeptScansTest :
    FunSpec({
        test("testStory1_aSuccessfulAccountDeletionEmptiesTheKeptScansAndRemovesTheSession") {
            runTest {
                val kept = KeptSession()
                kept.keepTwo()
                kept.store.all().size shouldBe 2

                val result =
                    DeleteAccountUseCase(
                        authenticator = ScriptedAuthenticator(),
                        tokenStore = kept.tokens,
                        appleAuthorization = ScriptedApple(),
                        appleTokenRevoker = ScriptedApple(),
                        accountPlants = AccountPlantsRemover {},
                        keptScans = kept.store,
                    )(Unit).first()

                result.isRight() shouldBe true
                kept.store.all().shouldBeEmpty()
                kept.session().shouldBeNull()
            }
        }

        test("testStory1_aSuccessfulAppleAccountDeletionEmptiesTheKeptScans") {
            runTest {
                val kept = KeptSession(AuthProvider.APPLE)
                kept.keepTwo()

                val result =
                    DeleteAccountUseCase(
                        authenticator = ScriptedAuthenticator(),
                        tokenStore = kept.tokens,
                        appleAuthorization = ScriptedApple(),
                        appleTokenRevoker = ScriptedApple(),
                        accountPlants = AccountPlantsRemover {},
                        keptScans = kept.store,
                    )(Unit).first()

                result.isRight() shouldBe true
                kept.store.all().shouldBeEmpty()
            }
        }

        test("testStory1_aFailedDeleteUserKeepsBothKeptScansAndTheSession") {
            runTest {
                val kept = KeptSession()
                kept.keepTwo()

                val result =
                    DeleteAccountUseCase(
                        authenticator = ScriptedAuthenticator(onDeleteUser = { error("DeleteUser failed (test)") }),
                        tokenStore = kept.tokens,
                        appleAuthorization = ScriptedApple(),
                        appleTokenRevoker = ScriptedApple(),
                        accountPlants = AccountPlantsRemover {},
                        keptScans = kept.store,
                    )(Unit).first()

                result.isLeft() shouldBe true
                kept.store.all().size shouldBe 2
                kept.session().shouldNotBeNull()
            }
        }

        test("testStory1_aFailedAppleRevokeKeepsBothKeptScans") {
            runTest {
                val kept = KeptSession(AuthProvider.APPLE)
                kept.keepTwo()

                val result =
                    DeleteAccountUseCase(
                        authenticator = ScriptedAuthenticator(),
                        tokenStore = kept.tokens,
                        appleAuthorization = ScriptedApple(),
                        appleTokenRevoker = ScriptedApple(onRevoke = { error("Apple revoke failed (test)") }),
                        accountPlants = AccountPlantsRemover {},
                        keptScans = kept.store,
                    )(Unit).first()

                result.isLeft() shouldBe true
                kept.store.all().size shouldBe 2
            }
        }

        test("testStory1_aCancelledAppleConfirmationKeepsBothKeptScans") {
            runTest {
                val kept = KeptSession(AuthProvider.APPLE)
                kept.keepTwo()

                val result =
                    DeleteAccountUseCase(
                        authenticator = ScriptedAuthenticator(),
                        tokenStore = kept.tokens,
                        appleAuthorization = ScriptedApple(onCode = { throw SignInCancelledException() }),
                        appleTokenRevoker = ScriptedApple(),
                        accountPlants = AccountPlantsRemover {},
                        keptScans = kept.store,
                    )(Unit).first()

                result.isLeft() shouldBe true
                kept.store.all().size shouldBe 2
            }
        }

        test("testStory1_signOutKeepsBothKeptScansAndRemovesTheSession") {
            runTest {
                val kept = KeptSession()
                kept.keepTwo()

                val result = SignOutUseCase(ScriptedAuthenticator(), kept.tokens)(Unit).first()

                result.isRight() shouldBe true
                kept.store.all().size shouldBe 2
                kept.session().shouldBeNull()
            }
        }
    })
