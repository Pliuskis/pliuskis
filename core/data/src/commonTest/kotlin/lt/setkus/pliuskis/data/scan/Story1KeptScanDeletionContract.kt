package lt.setkus.pliuskis.data.scan

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private const val FIRST_KEPT_AT = 1_700_000_000_123L
private const val SECOND_KEPT_AT = 1_700_000_900_456L
private const val ENTRY_SUFFIX = ".kept.json"

private val PHOTO_A = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 1, 2, 3)
private val PHOTO_B = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 8, 7)

private class AcceptingAuthenticator : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = error("Not used (test)")

    override suspend fun refresh(refreshToken: String): AuthTokens = error("Not used (test)")

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

private class NoAppleUser :
    AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = error("Not an Apple user (test)")

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}

internal suspend fun KeptScanStore.checkAccountDeletionLeavesNoKeptScanFile(entryFiles: () -> List<String>) {
    add(listOf(PHOTO_A), FIRST_KEPT_AT)
    add(listOf(PHOTO_B), SECOND_KEPT_AT)
    entryFiles().filter { it.endsWith(ENTRY_SUFFIX) }.size shouldBe 2
    val noApple = NoAppleUser()
    val tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN))

    val result =
        DeleteAccountUseCase(
            authenticator = AcceptingAuthenticator(),
            tokenStore = tokenStore,
            appleAuthorization = noApple,
            appleTokenRevoker = noApple,
            accountPlants = AccountPlantsRemover {},
            keptScans = this,
        )(Unit).first()

    result.isRight() shouldBe true
    entryFiles().filter { it.endsWith(ENTRY_SUFFIX) }.shouldBeEmpty()
    all().shouldBeEmpty()
}
