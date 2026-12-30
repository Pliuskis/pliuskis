package lt.setkus.pliuskis.core.auth

import arrow.core.Either
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private val json = Json { ignoreUnknownKeys = true }

internal fun AuthTokens.signInProvider(): AuthProvider? =
    Either.catch { claimsOf(idToken).identities.firstNotNullOfOrNull { authProviderOf(it.providerName) } }.getOrNull()

internal fun AuthTokens.accountId(): String? =
    Either.catch { claimsOf(idToken).sub }.getOrNull()?.takeIf { it.isNotBlank() }

@OptIn(ExperimentalEncodingApi::class)
private fun claimsOf(idToken: String): IdTokenClaims {
    val payload = idToken.split('.')[1]
    val claims =
        Base64.UrlSafe
            .withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
            .decode(payload)
            .decodeToString()
    return json.decodeFromString<IdTokenClaims>(claims)
}

private fun authProviderOf(providerName: String?): AuthProvider? =
    when (providerName) {
        "SignInWithApple" -> AuthProvider.APPLE
        "Google" -> AuthProvider.GOOGLE
        else -> null
    }

@Serializable
private class IdTokenClaims(
    val identities: List<Identity> = emptyList(),
    val sub: String? = null,
)

@Serializable
private class Identity(
    val providerName: String? = null,
)
