package lt.setkus.pliuskis.core.plants

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.runningFold
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.auth.accountId

class ObservePlantsUseCase(
    private val repository: PlantRepository,
    private val tokenStore: TokenStore,
) : BaseUseCase<Unit, List<Plant>> {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun invoke(param: Unit): Flow<Either<Throwable, List<Plant>>> =
        tokenStore
            .observe()
            .map { tokens -> tokens?.accountId() }
            .distinctUntilChanged()
            .runningFold(AccountChange()) { last, accountId -> AccountChange(last.accountId, accountId) }
            .drop(1)
            .flatMapLatest { change -> plantsAfter(change) }
            .map<List<Plant>, Either<Throwable, List<Plant>>> { plants -> plants.right() }
            .catch { error -> emit(error.left()) }

    private fun plantsAfter(change: AccountChange): Flow<List<Plant>> {
        val plants = change.accountId?.let(repository::observe) ?: flowOf(emptyList())
        return if (change.previousId != null && change.accountId != null) {
            plants.onStart { emit(emptyList()) }
        } else {
            plants
        }
    }

    private data class AccountChange(
        val previousId: String? = null,
        val accountId: String? = null,
    )
}
