@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.data.plants

import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

private val files = NSFileManager.defaultManager

private fun isFile(path: String): Boolean =
    memScoped {
        val directory = alloc<BooleanVar>()
        files.fileExistsAtPath(path, directory.ptr) && !directory.value
    }

internal actual fun newPlantFolder(): String {
    val folder = NSTemporaryDirectory() + "plants-" + NSUUID().UUIDString
    files.createDirectoryAtPath(folder, true, null, null)
    return folder
}

internal actual fun deletePlantFolder(folder: String) {
    files.removeItemAtPath(folder, null)
}

internal actual fun plantFiles(folder: String): List<String> =
    files
        .subpathsAtPath(folder)
        .orEmpty()
        .filterIsInstance<String>()
        .map { "$folder/$it" }
        .filter(::isFile)

internal actual fun readPlantFile(path: String): ByteArray? =
    NSData.dataWithContentsOfFile(path)?.takeIf { isFile(path) }?.let { data ->
        val bytes = ByteArray(data.length.toInt())
        if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        bytes
    }

internal actual fun removePlantFile(path: String) {
    check(files.removeItemAtPath(path, null))
}

internal actual fun makePlantFileUnreadable(path: String) {
    removePlantFile(path)
    check(files.createDirectoryAtPath(path, true, null, null))
}

internal actual fun openKeptScanStore(folder: String): KeptScanStore {
    files.createDirectoryAtPath(folder, true, null, null)
    return FileKeptScanStore(folder)
}
