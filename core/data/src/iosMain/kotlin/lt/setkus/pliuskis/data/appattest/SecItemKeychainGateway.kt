package lt.setkus.pliuskis.data.appattest

import co.touchlab.kermit.Logger
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class SecItemKeychainGateway : KeychainGateway {
    override fun add(
        query: KeychainQuery,
        data: ByteArray,
        accessibility: KeychainAccessibility,
    ): Boolean {
        val nsData =
            if (data.isEmpty()) {
                NSData()
            } else {
                data.usePinned { NSData.create(bytes = it.addressOf(0), length = data.size.toULong()) }
            }
        val dataRef = CFBridgingRetain(nsData)
        val status =
            withItemQuery(
                query,
                kSecValueData to dataRef,
                kSecAttrAccessible to accessibilityValue(accessibility),
            ) { SecItemAdd(it, null) }
        CFRelease(dataRef)
        if (status != errSecSuccess) {
            Logger.withTag(TAG).w { "Keychain write failed with status $status" }
        }
        return status == errSecSuccess
    }

    override fun delete(query: KeychainQuery) {
        withItemQuery(query) { SecItemDelete(it) }
    }

    override fun copyMatching(query: KeychainQuery): ByteArray? =
        withItemQuery(
            query,
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne,
        ) { dictionary ->
            memScoped {
                val result = alloc<CFTypeRefVar>()
                val status = SecItemCopyMatching(dictionary, result.ptr)
                if (status != errSecSuccess && status != errSecItemNotFound) {
                    Logger.withTag(TAG).w { "Keychain read failed with status $status" }
                }
                (CFBridgingRelease(result.value) as? NSData)
                    ?.takeIf { status == errSecSuccess }
                    ?.toByteArray()
            }
        }

    private fun accessibilityValue(accessibility: KeychainAccessibility): CFTypeRef? =
        when (accessibility) {
            KeychainAccessibility.AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY ->
                kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        }

    private fun classValue(itemClass: KeychainItemClass): CFTypeRef? =
        when (itemClass) {
            KeychainItemClass.GENERIC_PASSWORD -> kSecClassGenericPassword
        }

    private fun <T> withItemQuery(
        query: KeychainQuery,
        vararg extra: Pair<CFStringRef?, CFTypeRef?>,
        block: (CFDictionaryRef?) -> T,
    ): T {
        val serviceRef = CFBridgingRetain(query.service)
        val account = CFBridgingRetain(query.account)
        val attributes =
            listOf(
                kSecClass to classValue(query.itemClass),
                kSecAttrService to serviceRef,
                kSecAttrAccount to account,
            ) + extra
        val dictionary = CFDictionaryCreateMutable(null, attributes.size.convert(), null, null)
        attributes.forEach { (key, value) -> CFDictionaryAddValue(dictionary, key, value) }
        val result = block(dictionary)
        CFRelease(dictionary)
        CFRelease(serviceRef)
        CFRelease(account)
        return result
    }

    private fun NSData.toByteArray(): ByteArray {
        val result = ByteArray(length.toInt())
        if (result.isNotEmpty()) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
        return result
    }

    private companion object {
        const val TAG = "AppAttest"
    }
}
