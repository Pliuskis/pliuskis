package lt.setkus.pliuskis.core.presentation.signin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.SignInCancelledException
import lt.setkus.pliuskis.core.presentation.session.AccountDeletionState
import lt.setkus.pliuskis.core.presentation.session.SessionState

/**
 * STORY-5 (kmp_cognito_login, PLIUS-42): deleting an account signed in with Apple also revokes the user's Apple tokens,
 * in the shared `SessionViewModel` over fake auth, token-store, Apple and revoke ports.
 * Covers AC90 (deletion order), AC91 (revoke failures) and AC92 (Google users). The plain DeleteUser flow is STORY-1's
 * `Story1SessionViewModelTest` (AC22).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Story5AppleAccountDeletionTest :
    FunSpec({

        test("testStory5_appleDeletionRevokesFreshAppleCodeBeforeDeleteUserAndSignsOut") {
            runAccountDeletionTest(AuthProvider.APPLE) { harness ->
                val target = harness.sessionViewModel()
                record(target.state)
                record(target.accountDeletion)
                testScheduler.advanceUntilIdle()
                target.state.value shouldBe SessionState.SignedIn

                target.requestAccountDeletion()
                testScheduler.advanceUntilIdle()
                harness.calls shouldBe emptyList()

                target.confirmAccountDeletion()
                testScheduler.advanceUntilIdle()

                harness.calls shouldContainExactly
                    listOf(
                        DeletionCall.APPLE_AUTHORIZATION_CODE,
                        DeletionCall.APPLE_REVOKE,
                        DeletionCall.COGNITO_DELETE_USER,
                    )
                harness.appleTokenRevoker.requests shouldContainExactly
                    listOf(
                        AppleRevokeRequest(
                            APPLE_AUTHORIZATION_CODE,
                            sessionTokens(AuthProvider.APPLE, REFRESHED).accessToken,
                        ),
                    )
                harness.authenticator.deleteUserAccessTokens shouldContainExactly
                    listOf(sessionTokens(AuthProvider.APPLE, REFRESHED).accessToken)
                harness.tokenStore.stored shouldBe null
                target.state.value shouldBe SessionState.SignedOut
            }
        }

        test("testStory5_appleDeletionCallsDeleteUserOnlyAfterRevokeSucceeds") {
            val revokeGate = CompletableDeferred<Unit>()
            runAccountDeletionTest(AuthProvider.APPLE, onAppleRevoke = { revokeGate.await() }) { harness ->
                val target = harness.sessionViewModel()
                record(target.state)
                record(target.accountDeletion)
                testScheduler.advanceUntilIdle()

                target.requestAccountDeletion()
                target.confirmAccountDeletion()
                testScheduler.advanceUntilIdle()

                harness.appleTokenRevoker.requests.size shouldBe 1
                harness.authenticator.deleteUserAccessTokens shouldBe emptyList()
                harness.tokenStore.stored shouldBe sessionTokens(AuthProvider.APPLE, REFRESHED)
                target.state.value shouldBe SessionState.SignedIn

                revokeGate.complete(Unit)
                testScheduler.advanceUntilIdle()

                harness.authenticator.deleteUserAccessTokens shouldContainExactly
                    listOf(sessionTokens(AuthProvider.APPLE, REFRESHED).accessToken)
                harness.tokenStore.stored shouldBe null
                target.state.value shouldBe SessionState.SignedOut
            }
        }

        test("testStory5_cancelledAppleReconfirmationCallsNothingElseAndStaysSignedInWithoutError") {
            runAccountDeletionTest(
                AuthProvider.APPLE,
                onAuthorizationCode = { throw SignInCancelledException() },
            ) { harness ->
                val target = harness.sessionViewModel()
                val deletionStates = record(target.accountDeletion)
                record(target.state)
                testScheduler.advanceUntilIdle()

                target.requestAccountDeletion()
                target.confirmAccountDeletion()
                testScheduler.advanceUntilIdle()

                harness.calls shouldContainExactly listOf(DeletionCall.APPLE_AUTHORIZATION_CODE)
                harness.appleTokenRevoker.requests shouldBe emptyList()
                harness.authenticator.deleteUserAccessTokens shouldBe emptyList()
                harness.authenticator.revokedRefreshTokens shouldBe emptyList()
                harness.tokenStore.stored shouldBe sessionTokens(AuthProvider.APPLE, REFRESHED)
                target.state.value shouldBe SessionState.SignedIn
                target.accountDeletion.value shouldBe AccountDeletionState.Idle
                deletionStates.contains(AccountDeletionState.DeleteFailed) shouldBe false
            }
        }

        test("testStory5_failedAppleRevokeSkipsDeleteUserAndShowsDeleteFailed") {
            runAccountDeletionTest(
                AuthProvider.APPLE,
                onAppleRevoke = { throw IllegalStateException("revoke failed") },
            ) { harness ->
                val target = harness.sessionViewModel()
                record(target.state)
                record(target.accountDeletion)
                testScheduler.advanceUntilIdle()

                target.requestAccountDeletion()
                target.confirmAccountDeletion()
                testScheduler.advanceUntilIdle()

                harness.calls shouldContainExactly
                    listOf(DeletionCall.APPLE_AUTHORIZATION_CODE, DeletionCall.APPLE_REVOKE)
                harness.authenticator.deleteUserAccessTokens shouldBe emptyList()
                harness.tokenStore.stored shouldBe sessionTokens(AuthProvider.APPLE, REFRESHED)
                target.state.value shouldBe SessionState.SignedIn
                target.accountDeletion.value shouldBe AccountDeletionState.DeleteFailed
            }
        }

        test("testStory5_googleDeletionMakesNoAppleCallAndDeletesUserOnce") {
            runAccountDeletionTest(AuthProvider.GOOGLE) { harness ->
                val target = harness.sessionViewModel()
                record(target.state)
                record(target.accountDeletion)
                testScheduler.advanceUntilIdle()
                target.state.value shouldBe SessionState.SignedIn

                target.requestAccountDeletion()
                target.confirmAccountDeletion()
                testScheduler.advanceUntilIdle()

                harness.calls shouldContainExactly listOf(DeletionCall.COGNITO_DELETE_USER)
                harness.appleTokenRevoker.requests shouldBe emptyList()
                harness.authenticator.deleteUserAccessTokens shouldContainExactly
                    listOf(sessionTokens(AuthProvider.GOOGLE, REFRESHED).accessToken)
                harness.tokenStore.stored shouldBe null
                target.state.value shouldBe SessionState.SignedOut
            }
        }
    })
