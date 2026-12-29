package lt.setkus.pliuskis.data.plants

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.data.carecard.CareCardCopies
import lt.setkus.pliuskis.data.carecard.CopyClearingTokenStore
import lt.setkus.pliuskis.data.scan.FoundationFileFolder

internal actual fun openPlantStorage(
    folder: String,
    tokens: TokenStore,
    clock: ScanClock,
    fault: PlantFault?,
): PlantStorage {
    val files = FaultyPlantFolder(FoundationPlantFolder("$folder/plants"), fault)
    val copies = CareCardCopies(FoundationFileFolder("$folder/care-cards"), Dispatchers.IO)
    val session = CopyClearingTokenStore(tokens, copies)
    return plantStorage(files.reads, FilePlantRepository(files, Dispatchers.IO), session, clock)
}

internal actual suspend fun leaveInterruptedSavePhoto(
    folder: String,
    accountId: String,
    photo: ByteArray,
) {
    FoundationPlantFolder("$folder/plants").write(plantPhotoPath(accountId, "interrupted-save"), photo)
}

internal actual fun writeVersion1Fixture(folder: String) {
    val files = FoundationPlantFolder("$folder/plants")
    VERSION_1_FIXTURE.forEach { (path, bytes) -> files.write(path, bytes) }
}
