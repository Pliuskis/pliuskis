package lt.setkus.pliuskis.data.carecard

import kotlinx.coroutines.Dispatchers
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.data.scan.JavaFileFolder
import java.io.File

private const val CARE_CARD_ANSWER_FOLDER = "care-card-answers"

internal fun careCardAnswerDirectory(noBackupFilesDir: File): File =
    File(noBackupFilesDir, CARE_CARD_ANSWER_FOLDER).apply {
        mkdirs()
    }

internal fun fileCareCardAnswerStore(directory: File): CareCardAnswerStore =
    FolderCareCardAnswerStore(JavaFileFolder(directory), Dispatchers.IO)
