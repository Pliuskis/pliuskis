package lt.setkus.pliuskis.data.carecard

import arrow.core.Either
import co.touchlab.kermit.Logger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore

private const val TAG = "CareCardCopies"

internal class CopyClearingTokenStore(
    private val delegate: TokenStore,
    private val copies: CareCardCopies,
    private val answers: CareCardAnswerStore? = null,
) : TokenStore {
    override fun observe(): Flow<AuthTokens?> = delegate.observe()

    override suspend fun save(tokens: AuthTokens) = delegate.save(tokens)

    override suspend fun clear() {
        try {
            delegate.clear()
        } finally {
            withContext(NonCancellable) {
                Either
                    .catch { copies.clear() }
                    .onLeft { Logger.withTag(TAG).w { "The care card copies could not be deleted" } }
                Either
                    .catch { answers?.clear() }
                    .onLeft { Logger.withTag(TAG).w { "The care card answers could not be deleted" } }
            }
        }
    }
}
