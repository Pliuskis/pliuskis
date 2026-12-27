package lt.setkus.pliuskis.data.scan

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import lt.setkus.pliuskis.core.scan.KeptScanStore
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

private const val KEPT_SCAN_FOLDER = "kept-scans"

fun keptScanDirectory(applicationSupportPath: String): String =
    noBackupDirectory(applicationSupportPath, KEPT_SCAN_FOLDER)

@OptIn(ExperimentalForeignApi::class)
internal fun noBackupDirectory(
    parentPath: String,
    name: String,
): String {
    val folder = "$parentPath/$name"
    NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
    NSURL.fileURLWithPath(folder).setResourceValue(NSNumber(bool = true), NSURLIsExcludedFromBackupKey, null)
    return folder
}

fun applicationSupportPath(): String =
    NSSearchPathForDirectoriesInDomains(
        NSApplicationSupportDirectory,
        NSUserDomainMask,
        true,
    ).filterIsInstance<String>().first()

class FileKeptScanStore(
    directoryPath: String,
) : KeptScanStore by KeptScanEntries(FoundationFileFolder(directoryPath), Dispatchers.IO)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class FoundationFileFolder(
    private val directory: String,
) : KeptScanFolder {
    private val files = NSFileManager.defaultManager

    override fun names(): List<String> =
        files.contentsOfDirectoryAtPath(directory, null).orEmpty().filterIsInstance<String>()

    override fun read(name: String): String? = NSString.stringWithContentsOfFile(path(name), NSUTF8StringEncoding, null)

    override fun write(
        name: String,
        text: String,
    ) {
        files.createDirectoryAtPath(directory, true, null, null)
        val written =
            NSString
                .create(string = text)
                .writeToFile(path(name), atomically = true, encoding = NSUTF8StringEncoding, error = null)
        check(written) { "The kept scan $name could not be written" }
    }

    override fun remove(name: String) {
        files.removeItemAtPath(path(name), null)
    }

    private fun path(name: String): String = "$directory/$name"
}
