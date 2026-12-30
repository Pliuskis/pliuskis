package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.RestoreSessionUseCase
import lt.setkus.pliuskis.core.auth.SessionRejectedException
import lt.setkus.pliuskis.core.auth.SignOutUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.privacy.PhotoTrainingResettingTokenStore

private class PhotoTrainingAuthenticator(
    private val rejected: Boolean = false,
) : Authenticator {
    override suspend fun signIn(provider: AuthProvider): AuthTokens = tokensOf(SCAN_ID_TOKEN)

    override suspend fun refresh(refreshToken: String): AuthTokens =
        if (rejected) throw SessionRejectedException() else tokensOf("REFRESHED")

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

private class NotAppleUser :
    AppleAuthorization,
    AppleTokenRevoker {
    override suspend fun authorizationCode(): String = error("Not an Apple user (test)")

    override suspend fun revoke(
        authorizationCode: String,
        accessToken: String,
    ) = Unit
}

private class Session {
    val choice = InMemoryPhotoTrainingChoice(true)
    val store: TokenStore = PhotoTrainingResettingTokenStore(InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)), choice)
}

class Story2PhotoTrainingSessionEndTest :
    FunSpec({
        test("testStory2_signOutResetsTheChoiceToOff") {
            runTest {
                val session = Session()

                SignOutUseCase(PhotoTrainingAuthenticator(), session.store)(Unit).first()

                session.choice.allowed.value shouldBe false
            }
        }

        test("testStory2_accountDeletionResetsTheChoiceToOff") {
            runTest {
                val session = Session()

                DeleteAccountUseCase(
                    PhotoTrainingAuthenticator(),
                    session.store,
                    NotAppleUser(),
                    NotAppleUser(),
                    AccountPlantsRemover {},
                )(Unit).first()

                session.choice.allowed.value shouldBe false
            }
        }

        test("testStory2_aRefusedRefreshTokenResetsTheChoiceAndARefreshedOneKeepsIt") {
            runTest {
                val session = Session()

                RestoreSessionUseCase(PhotoTrainingAuthenticator(), session.store)(Unit).first()
                session.choice.allowed.value shouldBe true
                RestoreSessionUseCase(PhotoTrainingAuthenticator(rejected = true), session.store)(Unit).first()

                session.choice.allowed.value shouldBe false
            }
        }
    })
