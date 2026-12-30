package lt.setkus.pliuskis.core.auth

import arrow.core.Either
import co.touchlab.kermit.Logger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.analytics.AnalyticsDataReset
import lt.setkus.pliuskis.core.analytics.NoOpAnalyticsDataReset
import lt.setkus.pliuskis.core.plants.AccountPlantsRemover
import lt.setkus.pliuskis.core.plants.plantWrites
import lt.setkus.pliuskis.core.scan.KeptScanStore

private const val TAG = "DeleteAccount"

@Suppress("LongParameterList")
class DeleteAccountUseCase(
    private val authenticator: Authenticator,
    private val tokenStore: TokenStore,
    private val appleAuthorization: AppleAuthorization,
    private val appleTokenRevoker: AppleTokenRevoker,
    private val accountPlants: AccountPlantsRemover,
    private val analyticsDataReset: AnalyticsDataReset = NoOpAnalyticsDataReset,
    private val keptScans: KeptScanStore? = null,
) : BaseUseCase<Unit, Unit> {
    override fun invoke(param: Unit): Flow<Either<Throwable, Unit>> =
        flow {
            emit(Either.catch { deleteAccount() })
        }

    private suspend fun deleteAccount() {
        val stored = checkNotNull(tokenStore.observe().first()) { "No signed-in user to delete" }
        if (stored.signInProvider() == AuthProvider.APPLE) {
            revokeAppleTokens(stored.accessToken)
        }
        authenticator.deleteUser(stored.accessToken)
        withContext(NonCancellable) { plantWrites.withLock { removeLocalData(stored.accountId()) } }
    }

    private suspend fun removeLocalData(accountId: String?) {
        accountId?.let { id ->
            Either
                .catch { accountPlants.deleteAll(id) }
                .onLeft { Logger.withTag(TAG).w { "The plants of the deleted account could not be deleted" } }
        }
        tokenStore.clear()
        analyticsDataReset.reset()
        Either.catch { keptScans?.let { store -> store.all().forEach { store.delete(it.id) } } }
    }

    private suspend fun revokeAppleTokens(accessToken: String) {
        val authorizationCode = appleAuthorization.authorizationCode()
        appleTokenRevoker.revoke(authorizationCode, accessToken)
    }
}
