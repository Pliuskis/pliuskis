package lt.setkus.pliuskis.data.scan

import platform.Foundation.NSUserDefaults

private const val GUEST_IDENTITY_KEY = "lt.setkus.pliuskis.scan.guestIdentityId"

class UserDefaultsGuestIdentityStore(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults,
) : GuestIdentityStore {
    override fun read(): String? = defaults.stringForKey(GUEST_IDENTITY_KEY)

    override fun write(identityId: String) {
        defaults.setObject(identityId, forKey = GUEST_IDENTITY_KEY)
    }
}
