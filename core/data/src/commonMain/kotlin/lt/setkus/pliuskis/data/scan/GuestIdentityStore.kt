package lt.setkus.pliuskis.data.scan

interface GuestIdentityStore {
    fun read(): String?

    fun write(identityId: String)
}
