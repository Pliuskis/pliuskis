package lt.setkus.pliuskis.shared

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import lt.setkus.pliuskis.core.presentation.camera.CameraViewModel
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData
import platform.posix.memcpy

internal val sharedCameraModule = module {
    single { ScanAttempts() }
}

fun scanAttempts(): ScanAttempts = KoinPlatform.getKoin().get()

fun createCameraViewModel(): CameraViewModel = CameraViewModel(scanAttempts = scanAttempts())

fun createCameraViewModel(startingPhoto: ByteArray): CameraViewModel =
    CameraViewModel(scanAttempts = scanAttempts(), startingPhoto = startingPhoto)

@OptIn(ExperimentalForeignApi::class)
fun toByteArray(data: NSData): ByteArray {
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) {
        bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    }
    return bytes
}
