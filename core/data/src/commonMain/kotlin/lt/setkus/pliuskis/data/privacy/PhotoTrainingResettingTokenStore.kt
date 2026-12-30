package lt.setkus.pliuskis.data.privacy

import kotlinx.coroutines.flow.Flow
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

class PhotoTrainingResettingTokenStore(
    private val delegate: TokenStore,
    private val choice: PhotoTrainingChoice,
) : TokenStore {
    override fun observe(): Flow<AuthTokens?> = delegate.observe()

    override suspend fun save(tokens: AuthTokens) = delegate.save(tokens)

    override suspend fun clear() {
        try {
            delegate.clear()
        } finally {
            choice.set(false)
        }
    }
}
