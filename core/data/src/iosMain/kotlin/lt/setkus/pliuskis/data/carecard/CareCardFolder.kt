package lt.setkus.pliuskis.data.carecard

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import lt.setkus.pliuskis.data.scan.FoundationFileFolder
import lt.setkus.pliuskis.data.scan.noBackupDirectory

private const val CARE_CARD_FOLDER = "care-cards"

internal fun careCardDirectory(applicationSupportPath: String): String =
    noBackupDirectory(applicationSupportPath, CARE_CARD_FOLDER)

internal fun fileCareCardCopies(directoryPath: String): CareCardCopies =
    CareCardCopies(FoundationFileFolder(directoryPath), Dispatchers.IO)
