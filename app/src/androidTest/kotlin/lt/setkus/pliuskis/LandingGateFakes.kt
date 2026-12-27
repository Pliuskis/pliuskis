package lt.setkus.pliuskis

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore

internal class ScriptedAuthenticator : Authenticator {
    val outcomes = ArrayDeque<() -> AuthTokens>()
    val signInRequests = mutableListOf<AuthProvider>()

    override suspend fun signIn(provider: AuthProvider): AuthTokens {
        signInRequests += provider
        return outcomes.removeFirstOrNull()?.invoke() ?: APP_TEST_TOKENS
    }

    override suspend fun refresh(refreshToken: String): AuthTokens = APP_TEST_TOKENS

    override suspend fun revoke(refreshToken: String) = Unit

    override suspend fun deleteUser(accessToken: String) = Unit
}

internal class GatedTokenStore(
    initial: AuthTokens?,
) : TokenStore {
    private val tokens = MutableStateFlow(initial)
    private val open = MutableStateFlow(false)

    val stored: AuthTokens?
        get() = tokens.value

    fun release() {
        open.value = true
    }

    override fun observe(): Flow<AuthTokens?> =
        flow {
            open.first { it }
            emit(tokens.value)
            tokens.collect { emit(it) }
        }

    override suspend fun save(tokens: AuthTokens) {
        this.tokens.value = tokens
    }

    override suspend fun clear() {
        tokens.value = null
    }
}
