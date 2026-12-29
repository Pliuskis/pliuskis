@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package lt.setkus.pliuskis.data.plants

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.data.scan.noBackupDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

private const val PLANT_FOLDER = "plants"

internal fun plantDirectory(applicationSupportPath: String): String =
    noBackupDirectory(applicationSupportPath, PLANT_FOLDER)

internal fun filePlantRepository(directoryPath: String): PlantRepository =
    FilePlantRepository(FoundationPlantFolder(directoryPath), Dispatchers.IO)

internal class FoundationPlantFolder(
    private val root: String,
) : PlantFolder {
    private val files = NSFileManager.defaultManager

    override fun names(directory: String): List<String> {
        val folder = path(directory)
        return if (files.fileExistsAtPath(folder)) {
            checkNotNull(files.contentsOfDirectoryAtPath(folder, null)) { "The plant folder can't be listed" }
                .filterIsInstance<String>()
        } else {
            emptyList()
        }
    }

    override fun read(path: String): ByteArray? =
        path(path).takeIf(::isFile)?.let { NSData.dataWithContentsOfFile(it) }?.toByteArray()

    override fun write(
        path: String,
        bytes: ByteArray,
    ) {
        val target = path(path)
        files.createDirectoryAtPath(target.substringBeforeLast('/'), true, null, null)
        check(bytes.toNSData().writeToFile(target, atomically = true)) { "A plant file could not be written" }
    }

    override fun delete(path: String) {
        val target = path(path)
        files.removeItemAtPath(target, null)
        check(!files.fileExistsAtPath(target)) { "A plant file could not be deleted" }
    }

    private fun isFile(path: String): Boolean =
        memScoped {
            val directory = alloc<BooleanVar>()
            files.fileExistsAtPath(path, directory.ptr) && !directory.value
        }

    private fun path(name: String): String = "$root/$name"
}

private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

private fun NSData.toByteArray(): ByteArray {
    val bytes = ByteArray(length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}
