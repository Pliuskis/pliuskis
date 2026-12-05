package lt.setkus.pliuskis.data.scan

import android.content.Context

private const val PREFERENCES_NAME = "scan"
private const val GUEST_IDENTITY_KEY = "guest_identity_id"

class SharedPreferencesGuestIdentityStore(context: Context) : GuestIdentityStore {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString(GUEST_IDENTITY_KEY, null)

    override fun write(identityId: String) {
        preferences.edit().putString(GUEST_IDENTITY_KEY, identityId).apply()
    }
}
