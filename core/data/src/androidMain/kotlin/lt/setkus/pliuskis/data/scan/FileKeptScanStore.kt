package lt.setkus.pliuskis.data.scan

import kotlinx.coroutines.Dispatchers
import lt.setkus.pliuskis.core.scan.KeptScanStore
import java.io.File

private const val KEPT_SCAN_FOLDER = "kept-scans"
private const val PARTIAL_SUFFIX = ".partial"

fun keptScanDirectory(noBackupFilesDir: File): File = File(noBackupFilesDir, KEPT_SCAN_FOLDER).apply { mkdirs() }

class FileKeptScanStore(
    directory: File,
) : KeptScanStore by KeptScanEntries(JavaFileFolder(directory), Dispatchers.IO)

internal class JavaFileFolder(
    private val directory: File,
) : KeptScanFolder {
    override fun names(): List<String> = directory.list()?.toList().orEmpty()

    override fun read(name: String): String? = runCatching { File(directory, name).readText() }.getOrNull()

    override fun write(
        name: String,
        text: String,
    ) {
        directory.mkdirs()
        val partial = File(directory, name + PARTIAL_SUFFIX)
        partial.writeText(text)
        check(partial.renameTo(File(directory, name))) { "The kept scan $name could not be written" }
    }

    override fun remove(name: String) {
        File(directory, name).delete()
    }
}
