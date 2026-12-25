package lt.setkus.pliuskis.data.appattest

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.DeviceCheck.DCAppAttestService
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val UNKNOWN_DOMAIN = "DeviceCheck"
private const val UNKNOWN_CODE = -1L

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class DeviceCheckAppAttestService(
    private val service: DCAppAttestService = DCAppAttestService.sharedService,
) : AppAttestService {
    override val isSupported: Boolean get() = service.isSupported()

    override suspend fun generateKey(): String =
        suspendCancellableCoroutine { continuation ->
            service.generateKeyWithCompletionHandler { keyId, error ->
                when {
                    keyId != null -> continuation.resume(keyId)
                    else -> continuation.resumeWithException(error.toException())
                }
            }
        }

    override suspend fun attestKey(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray =
        suspendCancellableCoroutine { continuation ->
            service.attestKey(keyId, clientDataHash.toNSData()) { attestation, error ->
                when {
                    attestation != null -> continuation.resume(attestation.toByteArray())
                    else -> continuation.resumeWithException(error.toException())
                }
            }
        }

    override suspend fun generateAssertion(
        keyId: String,
        clientDataHash: ByteArray,
    ): ByteArray =
        suspendCancellableCoroutine { continuation ->
            service.generateAssertion(keyId, clientDataHash.toNSData()) { assertion, error ->
                when {
                    assertion != null -> continuation.resume(assertion.toByteArray())
                    else -> continuation.resumeWithException(error.toException())
                }
            }
        }
}

private fun NSError?.toException(): DeviceCheckException =
    DeviceCheckException(this?.domain ?: UNKNOWN_DOMAIN, this?.code?.toLong() ?: UNKNOWN_CODE)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val result = ByteArray(length.toInt())
    if (result.isNotEmpty()) {
        result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    }
    return result
}
