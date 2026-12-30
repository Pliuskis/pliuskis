package lt.setkus.pliuskis.data.carecard

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.data.scan.FoundationFileFolder
import lt.setkus.pliuskis.data.scan.noBackupDirectory

private const val CARE_CARD_ANSWER_FOLDER = "care-card-answers"

internal fun careCardAnswerDirectory(applicationSupportPath: String): String =
    noBackupDirectory(applicationSupportPath, CARE_CARD_ANSWER_FOLDER)

internal fun fileCareCardAnswerStore(directoryPath: String): CareCardAnswerStore =
    FolderCareCardAnswerStore(FoundationFileFolder(directoryPath), Dispatchers.IO)
