package lt.setkus.pliuskis.data.plants

import kotlinx.coroutines.Dispatchers
import lt.setkus.pliuskis.core.plants.PlantRepository
import java.io.File
import java.io.FileOutputStream

private const val PLANT_FOLDER = "plants"
private const val PARTIAL_SUFFIX = ".partial"

internal fun plantDirectory(noBackupFilesDir: File): File = File(noBackupFilesDir, PLANT_FOLDER)

internal fun filePlantRepository(directory: File): PlantRepository =
    FilePlantRepository(JavaPlantFolder(directory), Dispatchers.IO)

internal class JavaPlantFolder(
    private val root: File,
) : PlantFolder {
    override fun names(directory: String): List<String> {
        val folder = File(root, directory)
        return if (folder.exists()) {
            checkNotNull(folder.list()) { "The plant folder can't be listed" }.toList()
        } else {
            emptyList()
        }
    }

    override fun read(path: String): ByteArray? = runCatching { File(root, path).readBytes() }.getOrNull()

    override fun write(
        path: String,
        bytes: ByteArray,
    ) {
        val target = File(root, path)
        target.parentFile?.mkdirs()
        val partial = File(root, path + PARTIAL_SUFFIX)
        try {
            FileOutputStream(partial).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            check(partial.renameTo(target)) { "A plant file could not be written" }
        } finally {
            partial.delete()
        }
    }

    override fun delete(path: String) {
        val target = File(root, path)
        target.deleteRecursively()
        check(!target.exists()) { "A plant file could not be deleted" }
    }
}
