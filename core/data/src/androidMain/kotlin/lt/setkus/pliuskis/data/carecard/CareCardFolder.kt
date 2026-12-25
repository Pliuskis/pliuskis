package lt.setkus.pliuskis.data.carecard

import kotlinx.coroutines.Dispatchers
import lt.setkus.pliuskis.data.scan.JavaFileFolder
import java.io.File

private const val CARE_CARD_FOLDER = "care-cards"

internal fun careCardDirectory(noBackupFilesDir: File): File =
    File(noBackupFilesDir, CARE_CARD_FOLDER).apply {
        mkdirs()
    }

internal fun fileCareCardCopies(directory: File): CareCardCopies =
    CareCardCopies(JavaFileFolder(directory), Dispatchers.IO)
