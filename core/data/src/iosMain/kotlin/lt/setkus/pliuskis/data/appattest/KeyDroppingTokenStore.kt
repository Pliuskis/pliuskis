package lt.setkus.pliuskis.data.appattest

import kotlinx.coroutines.flow.Flow
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore

internal class KeyDroppingTokenStore(
    private val delegate: TokenStore,
    private val keyStore: AppAttestKeyStore,
) : TokenStore {
    override fun observe(): Flow<AuthTokens?> = delegate.observe()

    override suspend fun save(tokens: AuthTokens) = delegate.save(tokens)

    override suspend fun clear() {
        keyStore.clear()
        delegate.clear()
    }
}
