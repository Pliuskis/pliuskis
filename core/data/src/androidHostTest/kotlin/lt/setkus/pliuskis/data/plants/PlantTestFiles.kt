package lt.setkus.pliuskis.data.plants

import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import java.io.File
import java.nio.file.Files

internal actual fun newPlantFolder(): String = Files.createTempDirectory("plants").toFile().absolutePath

internal actual fun deletePlantFolder(folder: String) {
    File(folder).deleteRecursively()
}

internal actual fun plantFiles(folder: String): List<String> =
    File(folder)
        .walkTopDown()
        .filter { it.isFile }
        .map { it.absolutePath }
        .toList()

internal actual fun readPlantFile(path: String): ByteArray? = runCatching { File(path).readBytes() }.getOrNull()

internal actual fun removePlantFile(path: String) {
    check(File(path).delete())
}

internal actual fun makePlantFileUnreadable(path: String) {
    removePlantFile(path)
    check(File(path).mkdir())
}

internal actual fun openKeptScanStore(folder: String): KeptScanStore =
    FileKeptScanStore(File(folder).apply { mkdirs() })
