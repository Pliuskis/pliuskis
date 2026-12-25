package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

private class StoredItem(
    val query: KeychainQuery,
    val data: ByteArray,
    val accessibility: KeychainAccessibility,
)

private class FakeKeychainGateway : KeychainGateway {
    val items = mutableListOf<StoredItem>()
    val deletes = mutableListOf<KeychainQuery>()

    override fun add(
        query: KeychainQuery,
        data: ByteArray,
        accessibility: KeychainAccessibility,
    ): Boolean {
        items.add(StoredItem(query, data, accessibility))
        return true
    }

    override fun delete(query: KeychainQuery) {
        deletes.add(query)
        items.removeAll { it.query == query }
    }

    override fun copyMatching(query: KeychainQuery): ByteArray? = items.firstOrNull { it.query == query }?.data
}

class AppAttestStory3KeychainKeyStoreTest :
    FunSpec({
        test("testStory3_attestedKeySavedIsReadFromANewInstanceAndGoneAfterDropping") {
            val gateway = FakeKeychainGateway()
            KeychainAppAttestKeyStore("service-1", gateway).read().shouldBeNull()

            KeychainAppAttestKeyStore("service-1", gateway).write(AppAttestKey("key-1", attested = true))

            KeychainAppAttestKeyStore("service-1", gateway).read() shouldBe AppAttestKey("key-1", attested = true)

            KeychainAppAttestKeyStore("service-1", gateway).write(AppAttestKey("key-2", attested = false))

            gateway.items.size shouldBe 1
            KeychainAppAttestKeyStore("service-1", gateway).read() shouldBe AppAttestKey("key-2", attested = false)

            KeychainAppAttestKeyStore("service-1", gateway).clear()

            KeychainAppAttestKeyStore("service-1", gateway).read().shouldBeNull()
            gateway.items.size shouldBe 0
        }

        test("testStory3_keychainItemIsReadableAfterFirstUnlockThisDeviceOnly") {
            val gateway = FakeKeychainGateway()

            KeychainAppAttestKeyStore("service-1", gateway).write(AppAttestKey("key-1", attested = true))

            val item = gateway.items.single()
            item.query shouldBe KeychainQuery(KeychainItemClass.GENERIC_PASSWORD, "service-1", "key")
            item.accessibility shouldBe KeychainAccessibility.AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY
        }

        test("testStory3_defaultServiceIsTheAppAttestService") {
            KeychainAppAttestKeyStore.DEFAULT_SERVICE shouldBe "lt.setkus.pliuskis.appattest"
        }
    })
