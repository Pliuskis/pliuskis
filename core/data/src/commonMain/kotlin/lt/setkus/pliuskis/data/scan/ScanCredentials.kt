package lt.setkus.pliuskis.data.scan

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.SessionRejectedException
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.data.aws.AwsCredentials
import lt.setkus.pliuskis.data.aws.CREDENTIALS_REFRESH_MARGIN_SECONDS
import lt.setkus.pliuskis.data.aws.CognitoIdentityClient

internal class ScanCredentials(
    private val identity: CognitoIdentityClient,
    private val tokenStore: TokenStore,
    private val guestIdentityStore: GuestIdentityStore,
    private val signedInAllowed: Boolean,
    private val now: () -> Long,
    private val authenticator: Authenticator?,
) {
    private class Snapshot(val idToken: String?, val identityId: String, val credentials: AwsCredentials)

    private val lock = Mutex()
    private var snapshot: Snapshot? = null

    suspend fun current(): AwsCredentials = lock.withLock {
        val idToken = if (signedInAllowed) tokenStore.observe().first()?.idToken else null
        val sameIdentity = snapshot?.takeIf { it.idToken == idToken }
        val fresh = sameIdentity?.takeIf { it.credentials.validFor(CREDENTIALS_REFRESH_MARGIN_SECONDS) }
        val next = fresh ?: if (idToken == null) {
            fetchGuest(sameIdentity?.identityId)
        } else {
            fetchSignedIn(idToken, sameIdentity?.identityId)
        }
        snapshot = next
        next.credentials
    }

    private suspend fun fetchSignedIn(idToken: String, knownIdentityId: String?): Snapshot =
        try {
            signedIn(idToken, knownIdentityId)
        } catch (rejected: SessionRejectedException) {
            val tokens = tokenStore.observe().first()
            val refresher = authenticator
            if (tokens == null || refresher == null) throw rejected
            val refreshed = refresher.refresh(tokens.refreshToken)
            tokenStore.save(refreshed)
            signedIn(refreshed.idToken, knownIdentityId = null)
        }

    private suspend fun signedIn(idToken: String, knownIdentityId: String?): Snapshot {
        val identityId = knownIdentityId ?: identity.identityId(idToken)
        return Snapshot(idToken, identityId, identity.credentials(identityId, idToken))
    }

    private suspend fun fetchGuest(knownIdentityId: String?): Snapshot {
        val storedIdentityId = knownIdentityId ?: guestIdentityStore.read()
        val storedCredentials = storedIdentityId?.let { guestCredentialsOrNull(it) }
        return if (storedIdentityId != null && storedCredentials != null) {
            Snapshot(null, storedIdentityId, storedCredentials)
        } else {
            newGuest()
        }
    }

    private suspend fun newGuest(): Snapshot {
        val identityId = identity.identityId(idToken = null)
        guestIdentityStore.write(identityId)
        return Snapshot(null, identityId, identity.credentials(identityId, idToken = null))
    }

    @Suppress("SwallowedException")
    private suspend fun guestCredentialsOrNull(identityId: String): AwsCredentials? =
        try {
            identity.credentials(identityId, idToken = null)
        } catch (refused: SessionRejectedException) {
            null
        } catch (unknown: IllegalStateException) {
            null
        }

    private fun AwsCredentials.validFor(seconds: Long): Boolean = expiresAtEpochSeconds - now() > seconds
}
